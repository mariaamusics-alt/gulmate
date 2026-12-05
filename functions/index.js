const functions = require("firebase-functions");
const admin = require("firebase-admin");

if (!admin.apps.length) {
  admin.initializeApp();
}

const db = admin.firestore();

/**
 * Builds deterministic match ID for two user UIDs:
 * min(uidA, uidB) + "_" + max(uidA, uidB)
 */
function buildMatchId(uidA, uidB) {
  return uidA < uidB ? `${uidA}_${uidB}` : `${uidB}_${uidA}`;
}

/**
 * Firestore background trigger on `requests/{requestId}` updates.
 * When a request transitions to 'ACCEPTED', automatically creates
 * a server-authoritative match document in `matches/{matchId}`.
 */
exports.onAcceptRequestTrigger = functions.firestore
  .document("requests/{requestId}")
  .onUpdate(async (change, context) => {
    const beforeData = change.before.data();
    const afterData = change.after.data();

    // Only proceed on transition PENDING -> ACCEPTED for interest/chat requests (never photo access requests)
    if (beforeData.status === "ACCEPTED" || afterData.status !== "ACCEPTED") {
      return null;
    }

    const requestIdParam = context.params.requestId || "";
    const isPhotoAccess =
      afterData.type === "PHOTO_ACCESS_REQUEST" ||
      afterData.type === "PHOTO_ACCESS" ||
      requestIdParam.startsWith("photo_");
    if (isPhotoAccess) {
      return null;
    }

    const { senderUid, receiverUid, requestId } = afterData;

    if (!senderUid || !receiverUid || senderUid === receiverUid) {
      console.error(`Invalid participants for request ${requestId}`);
      return null;
    }

    const matchId = buildMatchId(senderUid, receiverUid);
    const matchRef = db.collection("matches").doc(matchId);

    return db.runTransaction(async (transaction) => {
      const matchDoc = await transaction.get(matchRef);
      if (matchDoc.exists) {
        console.log(`Match ${matchId} already exists. Idempotent skip.`);
        return null;
      }

      // Check block status: neither user must have blocked the other
      const block1Ref = db.collection("blocks").doc(`${senderUid}_${receiverUid}`);
      const block2Ref = db.collection("blocks").doc(`${receiverUid}_${senderUid}`);
      const [block1Doc, block2Doc] = await Promise.all([
        transaction.get(block1Ref),
        transaction.get(block2Ref)
      ]);

      if (block1Doc.exists || block2Doc.exists) {
        console.warn(`Block exists between ${senderUid} and ${receiverUid}. Rejecting match creation.`);
        return null;
      }

      // Check user accounts are active
      const user1Ref = db.collection("users").doc(senderUid);
      const user2Ref = db.collection("users").doc(receiverUid);
      const [user1Doc, user2Doc] = await Promise.all([
        transaction.get(user1Ref),
        transaction.get(user2Ref)
      ]);

      if (user1Doc.exists && user1Doc.data().accountStatus === "SUSPENDED") {
        console.warn(`User ${senderUid} is suspended.`);
        return null;
      }
      if (user2Doc.exists && user2Doc.data().accountStatus === "SUSPENDED") {
        console.warn(`User ${receiverUid} is suspended.`);
        return null;
      }

      const uidA = senderUid < receiverUid ? senderUid : receiverUid;
      const uidB = senderUid < receiverUid ? receiverUid : senderUid;
      const now = Date.now();

      const newMatchData = {
        matchId: matchId,
        participantUids: [senderUid, receiverUid],
        participantUidA: uidA,
        participantUidB: uidB,
        user1Uid: uidA,
        user2Uid: uidB,
        matchScore: 0,
        kundaliGunas: 0,
        status: "ACTIVE",
        isActive: true,
        createdAt: now
      };

      transaction.set(matchRef, newMatchData);
      console.log(`Successfully created server-authoritative match ${matchId}`);
      return matchId;
    });
  });

/**
 * HTTPS Callable function: acceptAndCreateMatch
 * Server-authoritative endpoint callable by authenticated Android client.
 */
exports.acceptAndCreateMatch = functions.https.onCall(async (data, context) => {
  if (!context.auth || !context.auth.uid) {
    throw new functions.https.HttpsError(
      "unauthenticated",
      "Authentication is required to accept an interest request."
    );
  }

  const callerUid = context.auth.uid;
  const requestId = data?.requestId;

  if (!requestId || typeof requestId !== "string") {
    throw new functions.https.HttpsError(
      "invalid-argument",
      "A valid requestId is required."
    );
  }

  const requestRef = db.collection("requests").doc(requestId);

  return db.runTransaction(async (transaction) => {
    const requestDoc = await transaction.get(requestRef);
    if (!requestDoc.exists) {
      throw new functions.https.HttpsError(
        "not-found",
        "The requested interest does not exist."
      );
    }

    const reqData = requestDoc.data();

    // Verification: caller MUST be receiverUid
    if (reqData.receiverUid !== callerUid) {
      throw new functions.https.HttpsError(
        "permission-denied",
        "Only the recipient may accept an interest request."
      );
    }

    // Status MUST be PENDING
    if (reqData.status !== "PENDING") {
      throw new functions.https.HttpsError(
        "failed-precondition",
        `Cannot accept request in status ${reqData.status}.`
      );
    }

    const senderUid = reqData.senderUid;
    const receiverUid = reqData.receiverUid;

    if (senderUid === receiverUid) {
      throw new functions.https.HttpsError(
        "invalid-argument",
        "Self-interest requests cannot form a match."
      );
    }

    // Check blocks
    const block1Ref = db.collection("blocks").doc(`${senderUid}_${receiverUid}`);
    const block2Ref = db.collection("blocks").doc(`${receiverUid}_${senderUid}`);
    const [block1Doc, block2Doc] = await Promise.all([
      transaction.get(block1Ref),
      transaction.get(block2Ref)
    ]);

    if (block1Doc.exists || block2Doc.exists) {
      throw new functions.https.HttpsError(
        "permission-denied",
        "Cannot create match due to account block."
      );
    }

    const now = Date.now();

    // Transition request: PENDING -> ACCEPTED
    transaction.update(requestRef, {
      status: "ACCEPTED",
      resolvedAt: now,
      updatedAt: now
    });

    // Create match atomically
    const matchId = buildMatchId(senderUid, receiverUid);
    const matchRef = db.collection("matches").doc(matchId);
    const matchDoc = await transaction.get(matchRef);

    if (!matchDoc.exists) {
      const uidA = senderUid < receiverUid ? senderUid : receiverUid;
      const uidB = senderUid < receiverUid ? receiverUid : senderUid;

      transaction.set(matchRef, {
        matchId: matchId,
        participantUids: [senderUid, receiverUid],
        participantUidA: uidA,
        participantUidB: uidB,
        user1Uid: uidA,
        user2Uid: uidB,
        matchScore: 0,
        kundaliGunas: 0,
        status: "ACTIVE",
        isActive: true,
        createdAt: now
      });
    }

    // Return only safe minimal payload
    return {
      success: true,
      matchId: matchId,
      status: "ACTIVE"
    };
  });
});

/**
 * Helper to delete all documents matching a query in bounded batches (max 400 per commit).
 * Avoids unbounded Firestore batch limits and excessive memory consumption.
 */
async function deleteByQuery(query, batchSize = 400, currentDb = db) {
  while (true) {
    const snapshot = await query.limit(batchSize).get();
    if (snapshot.empty) break;

    const batch = (currentDb || db).batch();
    snapshot.docs.forEach((doc) => batch.delete(doc.ref));
    await batch.commit();

    if (snapshot.size < batchSize) break;
  }
}

/**
 * Helper to delete all documents in a collection or subcollection in bounded batches.
 */
async function deleteCollection(collectionRef, batchSize = 400, currentDb = db) {
  while (true) {
    const snapshot = await collectionRef.limit(batchSize).get();
    if (snapshot.empty) break;

    const batch = (currentDb || db).batch();
    snapshot.docs.forEach((doc) => batch.delete(doc.ref));
    await batch.commit();

    if (snapshot.size < batchSize) break;
  }
}

/**
 * Core server-authoritative account deletion pipeline logic.
 * Purges all user data across Firestore, Storage, and Auth for the given UID.
 * Idempotent: Tolerates missing documents, missing storage files, or already-deleted Auth users.
 */
async function executeAccountDeletionPipeline(uid, dependencies = { db, admin }) {
  const currentDb = dependencies.db || db;
  const currentAdmin = dependencies.admin || admin;

  console.log(`[Account Deletion] Initiating deletion pipeline for authenticated UID: ${uid}`);

  // Stage 1: Partitioned Profile Documents (users, public_profiles, detailed_profiles, private_details)
  const profileRefs = [
    currentDb.collection("users").doc(uid),
    currentDb.collection("public_profiles").doc(uid),
    currentDb.collection("detailed_profiles").doc(uid),
    currentDb.collection("private_details").doc(uid)
  ];

  const profileBatch = currentDb.batch();
  profileRefs.forEach((ref) => profileBatch.delete(ref));
  await profileBatch.commit();
  console.log(`[Account Deletion] Stage 1/8 complete: Profile documents deleted for UID ${uid}`);

  // Stage 2: Requests (where senderUid == uid OR receiverUid == uid)
  await deleteByQuery(currentDb.collection("requests").where("senderUid", "==", uid), 400, currentDb);
  await deleteByQuery(currentDb.collection("requests").where("receiverUid", "==", uid), 400, currentDb);
  console.log(`[Account Deletion] Stage 2/8 complete: Requests deleted for UID ${uid}`);

  // Stage 3: Matches (where participantUids contains uid, or user1Uid/user2Uid == uid)
  await deleteByQuery(currentDb.collection("matches").where("participantUids", "array-contains", uid), 400, currentDb);
  await deleteByQuery(currentDb.collection("matches").where("user1Uid", "==", uid), 400, currentDb);
  await deleteByQuery(currentDb.collection("matches").where("user2Uid", "==", uid), 400, currentDb);
  console.log(`[Account Deletion] Stage 3/8 complete: Matches deleted for UID ${uid}`);

  // Stage 4: Conversations and Messages (conversations where participantUids contains uid)
  const convSnapshot = await currentDb
    .collection("conversations")
    .where("participantUids", "array-contains", uid)
    .get();

  for (const convDoc of convSnapshot.docs) {
    // Delete all message documents in subcollection in bounded batches
    const messagesRef = convDoc.ref.collection("messages");
    await deleteCollection(messagesRef, 400, currentDb);
    // Delete conversation document itself
    await convDoc.ref.delete();
  }
  console.log(`[Account Deletion] Stage 4/8 complete: Conversations and messages deleted for UID ${uid}`);

  // Stage 5: Notifications (recipientUid == uid OR actorUid == uid)
  await deleteByQuery(currentDb.collection("notifications").where("recipientUid", "==", uid), 400, currentDb);
  await deleteByQuery(currentDb.collection("notifications").where("actorUid", "==", uid), 400, currentDb);
  console.log(`[Account Deletion] Stage 5/8 complete: Notifications deleted for UID ${uid}`);

  // Stage 6: Blocks (blockerUid == uid OR blockedUid == uid)
  await deleteByQuery(currentDb.collection("blocks").where("blockerUid", "==", uid), 400, currentDb);
  await deleteByQuery(currentDb.collection("blocks").where("blockedUid", "==", uid), 400, currentDb);
  console.log(`[Account Deletion] Stage 6/8 complete: Blocks deleted for UID ${uid}`);

  // Stage 7: Firebase Cloud Storage Media (under users/{uid}/)
  try {
    const bucket = currentAdmin.storage().bucket();
    await bucket.deleteFiles({
      prefix: `users/${uid}/`,
      force: true
    });
    console.log(`[Account Deletion] Stage 7/8 complete: Storage files purged for UID ${uid}`);
  } catch (storageErr) {
    // Tolerates missing bucket or no files found gracefully
    console.warn(`[Account Deletion] Storage cleanup notice for UID ${uid}: ${storageErr.message}`);
  }

  // Stage 8: Firebase Authentication Account Deletion
  try {
    await currentAdmin.auth().deleteUser(uid);
    console.log(`[Account Deletion] Stage 8/8 complete: Firebase Auth user deleted for UID ${uid}`);
  } catch (authErr) {
    if (authErr.code === "auth/user-not-found") {
      console.log(`[Account Deletion] Firebase Auth user ${uid} was already deleted. Idempotent skip.`);
    } else {
      throw authErr;
    }
  }

  console.log(`[Account Deletion] Account deletion pipeline successfully finished for UID: ${uid}`);
  return {
    success: true,
    uid: uid,
    timestamp: Date.now()
  };
}

/**
 * HTTPS Callable function: deleteAccount
 * Server-authoritative, idempotent account deletion pipeline.
 *
 * CRITICAL SECURITY & DATA SAFETY RULES:
 * 1. Authority: Caller MUST be authenticated via context.auth.
 * 2. Identity: Deletion target is STRICTLY derived from context.auth.uid.
 *    Client-supplied UID parameters are NEVER accepted or trusted.
 * 3. Scope: Only data belonging to context.auth.uid is removed. Unrelated data is untouched.
 * 4. Idempotency: Tolerates missing documents, missing storage files, or already-deleted Auth users.
 * 5. Bounded Batching: Uses bounded 400-doc batches to prevent Firestore batch size overflow.
 */
exports.deleteAccount = functions
  .runWith({ timeoutSeconds: 300, memory: "512MB" })
  .https.onCall(async (data, context) => {
    // 1. Authorization verification
    if (!context.auth || !context.auth.uid) {
      throw new functions.https.HttpsError(
        "unauthenticated",
        "Authentication is required to delete an account."
      );
    }

    // 2. Strict identity derivation: caller UID is canonical target.
    // Client-supplied UIDs in `data` are strictly ignored.
    const uid = context.auth.uid;

    try {
      return await executeAccountDeletionPipeline(uid, { db, admin });
    } catch (error) {
      console.error(`[Account Deletion] Pipeline failed for UID ${uid}:`, error);
      throw new functions.https.HttpsError(
        "internal",
        `Account deletion failed: ${error.message}`
      );
    }
  });

exports.executeAccountDeletionPipeline = executeAccountDeletionPipeline;

/**
 * Helper to fetch a user's display name and unshielded avatar URL from public_profiles or users collection.
 */
async function getUserActorInfo(uid) {
  let name = "Bandhan Member";
  let photoUrl = "";
  try {
    const userDoc = await db.collection("public_profiles").doc(uid).get();
    if (userDoc.exists) {
      const data = userDoc.data() || {};
      if (data.name) name = data.name;
      if (!data.isPhotoLocked && typeof data.profilePhotoUrl === "string" && data.profilePhotoUrl.startsWith("http")) {
        photoUrl = data.profilePhotoUrl;
      }
    }
    if (name === "Bandhan Member") {
      const accountDoc = await db.collection("users").doc(uid).get();
      if (accountDoc.exists && accountDoc.data().fullName) {
        name = accountDoc.data().fullName;
      }
    }
  } catch (err) {
    console.warn(`Could not fetch actor info for UID ${uid}: ${err.message}`);
  }
  return { name, photoUrl };
}

/**
 * Helper to dispatch a mobile push notification via FCM to a recipient's registered device token.
 */
async function sendPushNotificationToUser(recipientUid, { title, body, data = {} }) {
  try {
    const userDoc = await db.collection("users").doc(recipientUid).get();
    const fcmToken = userDoc.exists ? (userDoc.data().fcmToken || "").trim() : "";
    if (!fcmToken) return;

    const stringData = {};
    for (const [k, v] of Object.entries(data)) {
      if (v !== undefined && v !== null) {
        stringData[k] = String(v);
      }
    }

    await admin.messaging().send({
      token: fcmToken,
      notification: { title, body },
      data: stringData,
      android: {
        priority: "high",
        notification: {
          channelId: "bandhan_matrimony_channel",
          priority: "high",
          sound: "default"
        }
      }
    });
  } catch (err) {
    const code = err && err.code ? String(err.code) : "";
    if (code.includes("registration-token-not-registered") || code.includes("invalid-registration-token")) {
      await db.collection("users").doc(recipientUid).set({ fcmToken: "" }, { merge: true }).catch(() => {});
    }
    console.warn(`FCM push skipped/failed for UID ${recipientUid}: ${err.message}`);
  }
}

/**
 * Firestore trigger: Automatically dispatches notifications & mobile pushes on interest, chat, and photo access requests.
 */
exports.onRequestNotificationTrigger = functions.firestore
  .document("requests/{requestId}")
  .onWrite(async (change, context) => {
    if (!change.after.exists) return null;
    const beforeData = change.before.exists ? change.before.data() : null;
    const afterData = change.after.data();

    const { senderUid, receiverUid, status, type } = afterData;
    if (!senderUid || !receiverUid) return null;

    const requestId = context.params.requestId;
    const isPhotoAccess =
      type === "PHOTO_ACCESS_REQUEST" ||
      type === "PHOTO_ACCESS" ||
      requestId.startsWith("photo_");
    const isChatRequest = !isPhotoAccess && type === "CHAT_REQUEST";

    // Case 1: New pending request OR re-opened request transitioning back to PENDING
    const isNewOrReopenedPending =
      status === "PENDING" && (!beforeData || beforeData.status !== "PENDING");

    if (isNewOrReopenedPending) {
      const actor = await getUserActorInfo(senderUid);
      const notifType = isPhotoAccess
        ? "PHOTO_ACCESS_REQUEST"
        : isChatRequest
          ? "CHAT_REQUEST"
          : "CONNECTION_REQUEST";
      const notifId = `${receiverUid}_${notifType}_${senderUid}_${requestId}`;
      const title = isPhotoAccess
        ? "Photo Access Request"
        : isChatRequest
          ? "Chat Request"
          : "New Connection Request";
      const body = isPhotoAccess
        ? `${actor.name} requested access to view your shielded photos.`
        : isChatRequest
          ? `${actor.name} sent you a chat request.`
          : `${actor.name} sent you an interest & chat request.`;

      await db.collection("notifications").doc(notifId).set({
        notificationId: notifId,
        recipientUid: receiverUid,
        actorUid: senderUid,
        actorName: actor.name,
        actorPhotoUrl: actor.photoUrl,
        type: notifType,
        title,
        body,
        read: false,
        actionStatus: "PENDING",
        targetType: isPhotoAccess ? "PHOTO_ACCESS" : "REQUEST",
        targetId: requestId,
        profileUid: senderUid,
        conversationId: "",
        requestId,
        matchId: "",
        messageId: "",
        createdAtEpochMs: Date.now(),
        serverTimestamp: admin.firestore.FieldValue.serverTimestamp()
      }, { merge: true });

      await sendPushNotificationToUser(receiverUid, {
        title,
        body,
        data: {
          notificationId: notifId,
          type: notifType,
          actorUid: senderUid,
          requestId,
          profileUid: senderUid
        }
      });
    }

    // Case 2: Transition PENDING -> ACCEPTED (Accept receipt for interest OR photo access granted)
    if (beforeData && beforeData.status === "PENDING" && status === "ACCEPTED") {
      const actor = await getUserActorInfo(receiverUid);
      const notifType = isPhotoAccess ? "PHOTO_ACCESS_ACCEPTED" : "CONNECTION_ACCEPTED";
      const notifId = `${senderUid}_${notifType}_${receiverUid}_${requestId}`;
      const title = isPhotoAccess ? "Photo Access Granted!" : "Interest Accepted!";
      const body = isPhotoAccess
        ? `${actor.name} allowed you to view their shielded photos.`
        : `${actor.name} accepted your interest proposal. Say Namaste!`;

      await db.collection("notifications").doc(notifId).set({
        notificationId: notifId,
        recipientUid: senderUid,
        actorUid: receiverUid,
        actorName: actor.name,
        actorPhotoUrl: actor.photoUrl,
        type: notifType,
        title,
        body,
        read: false,
        actionStatus: "ACCEPTED",
        targetType: isPhotoAccess ? "PHOTO_ACCESS" : "MATCH",
        targetId: requestId,
        profileUid: receiverUid,
        conversationId: "",
        requestId,
        matchId: "",
        messageId: "",
        createdAtEpochMs: Date.now(),
        serverTimestamp: admin.firestore.FieldValue.serverTimestamp()
      }, { merge: true });

      // Mark receiver's request notification as resolved
      const originalNotifType = isPhotoAccess
        ? "PHOTO_ACCESS_REQUEST"
        : isChatRequest
          ? "CHAT_REQUEST"
          : "CONNECTION_REQUEST";
      const originalNotifId = `${receiverUid}_${originalNotifType}_${senderUid}_${requestId}`;
      await db.collection("notifications").doc(originalNotifId).set({
        actionStatus: "ACCEPTED",
        read: true
      }, { merge: true }).catch(() => {});

      await sendPushNotificationToUser(senderUid, {
        title,
        body,
        data: {
          notificationId: notifId,
          type: notifType,
          actorUid: receiverUid,
          requestId,
          profileUid: receiverUid
        }
      });
    }

    // Case 3: Transition PENDING -> DECLINED (mark receiver's notification resolved)
    if (beforeData && beforeData.status === "PENDING" && status === "DECLINED") {
      const originalNotifType = isPhotoAccess
        ? "PHOTO_ACCESS_REQUEST"
        : isChatRequest
          ? "CHAT_REQUEST"
          : "CONNECTION_REQUEST";
      const originalNotifId = `${receiverUid}_${originalNotifType}_${senderUid}_${requestId}`;
      await db.collection("notifications").doc(originalNotifId).set({
        actionStatus: "DECLINED",
        read: true
      }, { merge: true }).catch(() => {});
    }

    return null;
  });

/**
 * Firestore trigger: Automatically dispatches notifications & mobile pushes when a new message is posted in a conversation.
 */
exports.onMessageNotificationTrigger = functions.firestore
  .document("conversations/{conversationId}/messages/{messageId}")
  .onCreate(async (snapshot, context) => {
    const data = snapshot.data();
    if (!data) return null;

    const { senderUid, receiverUid, body } = data;
    if (!senderUid || !receiverUid) return null;

    const actor = await getUserActorInfo(senderUid);
    const snippet = body && body.length > 80 ? body.substring(0, 77) + "..." : (body || "Sent you a message");
    const notifId = `${receiverUid}_NEW_MESSAGE_${senderUid}_${context.params.messageId}`;
    const title = `Message from ${actor.name}`;

    await db.collection("notifications").doc(notifId).set({
      notificationId: notifId,
      recipientUid: receiverUid,
      actorUid: senderUid,
      actorName: actor.name,
      actorPhotoUrl: actor.photoUrl,
      type: "NEW_MESSAGE",
      title,
      body: snippet,
      read: false,
      actionStatus: "",
      targetType: "CONVERSATION",
      targetId: context.params.conversationId,
      profileUid: senderUid,
      conversationId: context.params.conversationId,
      requestId: "",
      matchId: "",
      messageId: context.params.messageId,
      createdAtEpochMs: Date.now(),
      serverTimestamp: admin.firestore.FieldValue.serverTimestamp()
    }, { merge: true });

    await sendPushNotificationToUser(receiverUid, {
      title,
      body: snippet,
      data: {
        notificationId: notifId,
        type: "NEW_MESSAGE",
        actorUid: senderUid,
        profileUid: senderUid,
        conversationId: context.params.conversationId,
        messageId: context.params.messageId
      }
    });

    return null;
  });

/**
 * Authoritative Callable Cloud Function: recordSelfieVerification
 *
 * Security & Biometric Integrity Guarantees:
 * 1. Requires an authenticated Firebase user (context.auth.uid).
 * 2. Prevents spoofing another user's UID.
 * 3. Validates that the user has reference profile photos in Firestore before allowing VERIFIED status.
 * 4. Repairs inconsistent profilePhotoUrl mappings if photoUrls has valid entries.
 * 5. Requires matchScore >= 72 and status === "VERIFIED" to grant verified status.
 */
exports.recordSelfieVerification = functions.https.onCall(async (data, context) => {
  if (!context.auth || !context.auth.uid) {
    throw new functions.https.HttpsError(
      "unauthenticated",
      "Authentication is required to verify your profile selfie."
    );
  }

  const callerUid = context.auth.uid;
  const targetUid = typeof data?.userId === "string" && data.userId.trim() ? data.userId.trim() : callerUid;
  if (targetUid !== callerUid) {
    throw new functions.https.HttpsError(
      "permission-denied",
      "You can only verify your own profile."
    );
  }

  const rawScore = typeof data?.matchScore === "number" ? Math.round(data.matchScore) : 0;
  const requestedStatus = typeof data?.status === "string" ? data.status.toUpperCase() : "FAILED";
  const reason = typeof data?.reason === "string" ? data.reason.substring(0, 500) : "";
  const selfieStorageUrl = typeof data?.selfieStorageUrl === "string" ? data.selfieStorageUrl.trim() : "";

  const publicRef = db.collection("public_profiles").doc(callerUid);
  const detailedRef = db.collection("detailed_profiles").doc(callerUid);
  const userRef = db.collection("users").doc(callerUid);

  return await db.runTransaction(async (transaction) => {
    const [pubSnap, detSnap] = await Promise.all([
      transaction.get(publicRef),
      transaction.get(detailedRef)
    ]);

    const pubData = pubSnap.exists ? pubSnap.data() : {};
    const detData = detSnap.exists ? detSnap.data() : {};

    const pubPhotos = Array.isArray(pubData?.photoUrls) ? pubData.photoUrls.filter(Boolean) : [];
    const detPhotos = Array.isArray(detData?.photoUrls) ? detData.photoUrls.filter(Boolean) : [];
    const primaryUrl = (typeof pubData?.profilePhotoUrl === "string" && pubData.profilePhotoUrl.trim())
      ? pubData.profilePhotoUrl.trim()
      : (pubPhotos[0] || detPhotos[0] || "");
    const allPhotos = Array.from(new Set([primaryUrl, ...pubPhotos, ...detPhotos].filter(Boolean)));

    const meetsThreshold = requestedStatus === "VERIFIED" && rawScore >= 72 && allPhotos.length > 0;
    const finalVerified = Boolean(meetsThreshold);
    const finalStatus = finalVerified ? "VERIFIED" : (requestedStatus === "PENDING_REVIEW" ? "PENDING_REVIEW" : "FAILED");
    const now = Date.now();

    const userUpdate = {
      uid: callerUid,
      isVerified: finalVerified,
      isPhotoVerified: finalVerified,
      verificationStatus: finalStatus,
      photoMatchScore: rawScore,
      verificationReason: reason,
      updatedAt: now
    };
    if (selfieStorageUrl) {
      userUpdate.selfieStorageUrl = selfieStorageUrl;
    }

    const publicUpdate = {
      uid: callerUid,
      isVerified: finalVerified,
      verificationStatus: finalStatus,
      updatedAt: now
    };
    if (primaryUrl && (!pubData?.profilePhotoUrl || !pubData.profilePhotoUrl.trim())) {
      publicUpdate.profilePhotoUrl = primaryUrl;
    }
    if (allPhotos.length > 0 && pubPhotos.length === 0) {
      publicUpdate.photoUrls = allPhotos;
      publicUpdate.photoCount = allPhotos.length;
    }

    transaction.set(userRef, userUpdate, { merge: true });
    transaction.set(publicRef, publicUpdate, { merge: true });

    return {
      success: true,
      isVerified: finalVerified,
      verificationStatus: finalStatus,
      matchScore: rawScore,
      repairedPrimaryPhotoUrl: primaryUrl,
      photoCount: allPhotos.length
    };
  });
});
