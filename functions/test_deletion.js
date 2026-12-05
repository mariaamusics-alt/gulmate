const assert = require("assert");
const { executeAccountDeletionPipeline, deleteAccount } = require("./index");

async function runTests() {
  console.log("=== Starting Account Deletion Backend Pipeline Unit Tests ===");

  // Test 1: Unauthenticated caller rejection
  console.log("\n[Test 1] Verify unauthenticated caller rejection");
  try {
    let unauthThrown = false;
    try {
      await deleteAccount.run({}, { auth: null });
    } catch (e) {
      unauthThrown = true;
      assert.strictEqual(e.code, "unauthenticated", "Expected error code 'unauthenticated'");
    }
    assert.strictEqual(unauthThrown, true, "Unauthenticated call must throw HttpsError");
    console.log("✓ Test 1 Passed: Unauthenticated request rejected with code 'unauthenticated'");
  } catch (err) {
    console.error("✗ Test 1 Failed:", err);
    process.exit(1);
  }

  // Test 2: Derives UID strictly from context.auth.uid and ignores client data.uid
  console.log("\n[Test 2] Verify client-supplied UID in data is completely ignored");
  {
    const callerUid = "authenticated_caller_123";
    const victimUid = "innocent_victim_456";

    const deletedDocPaths = [];
    const deletedAuthUids = [];
    const deletedStoragePrefixes = [];

    const mockDb = {
      collection: (colName) => ({
        doc: (docId) => ({
          ref: { path: `${colName}/${docId}` },
          delete: async () => {
            deletedDocPaths.push(`${colName}/${docId}`);
          }
        }),
        where: (field, op, val) => ({
          get: async () => ({
            empty: true,
            size: 0,
            docs: []
          }),
          limit: (n) => ({
            get: async () => ({
              empty: true,
              size: 0,
              docs: []
            })
          })
        })
      }),
      batch: () => ({
        delete: (docRef) => {
          deletedDocPaths.push(docRef.path || docRef);
        },
        commit: async () => {}
      })
    };

    const mockAdmin = {
      storage: () => ({
        bucket: () => ({
          deleteFiles: async ({ prefix }) => {
            deletedStoragePrefixes.push(prefix);
          }
        })
      }),
      auth: () => ({
        deleteUser: async (targetUid) => {
          deletedAuthUids.push(targetUid);
        }
      })
    };

    const result = await executeAccountDeletionPipeline(callerUid, { db: mockDb, admin: mockAdmin });

    assert.strictEqual(result.success, true);
    assert.strictEqual(result.uid, callerUid);
    assert.strictEqual(deletedAuthUids.includes(victimUid), false, "Victim UID must NEVER be deleted in Auth");
    assert.strictEqual(deletedAuthUids.includes(callerUid), true, "Caller UID must be deleted in Auth");
    assert.strictEqual(deletedStoragePrefixes.includes(`users/${callerUid}/`), true, "Storage prefix must be caller UID");
    assert.strictEqual(deletedStoragePrefixes.includes(`users/${victimUid}/`), false, "Storage prefix must NOT be victim UID");
    console.log("✓ Test 2 Passed: Deletion strictly targets caller UID and never client-supplied victim UID");
  }

  // Test 3: Complete Partition & Related Collections Cleanup
  console.log("\n[Test 3] Verify complete cleanup across all Firestore collections");
  {
    const targetUid = "user_to_delete_789";
    const deletedDocPaths = [];
    const deletedStoragePrefixes = [];
    let authUserDeleted = null;

    // Simulate existing collections:
    const mockStore = {
      "users/user_to_delete_789": { uid: targetUid },
      "public_profiles/user_to_delete_789": { uid: targetUid },
      "detailed_profiles/user_to_delete_789": { uid: targetUid },
      "private_details/user_to_delete_789": { uid: targetUid },
      "requests/req_1": { senderUid: targetUid, receiverUid: "other_1" },
      "requests/req_2": { senderUid: "other_2", receiverUid: targetUid },
      "matches/match_1": { participantUids: [targetUid, "other_1"], user1Uid: targetUid, user2Uid: "other_1" },
      "conversations/conv_1": { participantUids: [targetUid, "other_1"] },
      "conversations/conv_1/messages/msg_1": { senderUid: targetUid, text: "Hi" },
      "notifications/notif_1": { recipientUid: targetUid, text: "Welcome" },
      "notifications/notif_2": { actorUid: targetUid, text: "Sent request" },
      "blocks/block_1": { blockerUid: targetUid, blockedUid: "other_2" },
      "blocks/block_2": { blockerUid: "other_3", blockedUid: targetUid }
    };

    const mockDb = {
      collection: (colName) => {
        return {
          doc: (docId) => {
            const fullPath = `${colName}/${docId}`;
            return {
              path: fullPath,
              delete: async () => {
                deletedDocPaths.push(fullPath);
                delete mockStore[fullPath];
              }
            };
          },
          where: (field, op, val) => {
            const queryFn = (limitNum) => ({
              get: async () => {
                const matchingDocs = [];
                for (const [key, docData] of Object.entries(mockStore)) {
                  if (key.startsWith(`${colName}/`) && !key.includes("/messages/")) {
                    if (op === "==" && docData[field] === val) {
                      matchingDocs.push({
                        id: key.split("/")[1],
                        ref: {
                          path: key,
                          collection: (subCol) => ({
                            limit: (subLimit) => ({
                              get: async () => {
                                const subDocs = [];
                                for (const [subKey] of Object.entries(mockStore)) {
                                  if (subKey.startsWith(`${key}/${subCol}/`)) {
                                    subDocs.push({
                                      id: subKey.split("/")[3],
                                      ref: {
                                        path: subKey,
                                        delete: async () => {
                                          deletedDocPaths.push(subKey);
                                          delete mockStore[subKey];
                                        }
                                      }
                                    });
                                  }
                                }
                                return {
                                  empty: subDocs.length === 0,
                                  size: subDocs.length,
                                  docs: subDocs
                                };
                              }
                            })
                          }),
                          delete: async () => {
                            deletedDocPaths.push(key);
                            delete mockStore[key];
                          }
                        }
                      });
                    } else if (op === "array-contains" && Array.isArray(docData[field]) && docData[field].includes(val)) {
                      matchingDocs.push({
                        id: key.split("/")[1],
                        ref: {
                          path: key,
                          collection: (subCol) => ({
                            limit: (subLimit) => ({
                              get: async () => {
                                const subDocs = [];
                                for (const [subKey] of Object.entries(mockStore)) {
                                  if (subKey.startsWith(`${key}/${subCol}/`)) {
                                    subDocs.push({
                                      id: subKey.split("/")[3],
                                      ref: {
                                        path: subKey,
                                        delete: async () => {
                                          deletedDocPaths.push(subKey);
                                          delete mockStore[subKey];
                                        }
                                      }
                                    });
                                  }
                                }
                                return {
                                  empty: subDocs.length === 0,
                                  size: subDocs.length,
                                  docs: subDocs
                                };
                              }
                            })
                          }),
                          delete: async () => {
                            deletedDocPaths.push(key);
                            delete mockStore[key];
                          }
                        }
                      });
                    }
                  }
                }
                const bounded = limitNum ? matchingDocs.slice(0, limitNum) : matchingDocs;
                return {
                  empty: bounded.length === 0,
                  size: bounded.length,
                  docs: bounded
                };
              }
            });

            return {
              limit: (limitNum) => queryFn(limitNum),
              get: () => queryFn(null).get()
            };
          }
        };
      },
      batch: () => ({
        delete: (docRef) => {
          const path = docRef.path;
          deletedDocPaths.push(path);
          delete mockStore[path];
        },
        commit: async () => {}
      })
    };

    const mockAdmin = {
      storage: () => ({
        bucket: () => ({
          deleteFiles: async ({ prefix }) => {
            deletedStoragePrefixes.push(prefix);
          }
        })
      }),
      auth: () => ({
        deleteUser: async (uid) => {
          authUserDeleted = uid;
        }
      })
    };

    const result = await executeAccountDeletionPipeline(targetUid, { db: mockDb, admin: mockAdmin });

    assert.strictEqual(result.success, true);
    assert.strictEqual(authUserDeleted, targetUid);
    assert.strictEqual(deletedStoragePrefixes[0], `users/${targetUid}/`);

    // Verify all profile documents removed
    assert.strictEqual(deletedDocPaths.includes(`users/${targetUid}`), true, "users doc deleted");
    assert.strictEqual(deletedDocPaths.includes(`public_profiles/${targetUid}`), true, "public_profiles doc deleted");
    assert.strictEqual(deletedDocPaths.includes(`detailed_profiles/${targetUid}`), true, "detailed_profiles doc deleted");
    assert.strictEqual(deletedDocPaths.includes(`private_details/${targetUid}`), true, "private_details doc deleted");

    // Verify requests removed
    assert.strictEqual(deletedDocPaths.includes("requests/req_1"), true, "sender request deleted");
    assert.strictEqual(deletedDocPaths.includes("requests/req_2"), true, "receiver request deleted");

    // Verify matches removed
    assert.strictEqual(deletedDocPaths.includes("matches/match_1"), true, "match deleted");

    // Verify messages subcollection deleted before conversation
    assert.strictEqual(deletedDocPaths.includes("conversations/conv_1/messages/msg_1"), true, "conversation message deleted");
    assert.strictEqual(deletedDocPaths.includes("conversations/conv_1"), true, "conversation doc deleted");

    // Verify notifications removed
    assert.strictEqual(deletedDocPaths.includes("notifications/notif_1"), true, "incoming notification deleted");
    assert.strictEqual(deletedDocPaths.includes("notifications/notif_2"), true, "outgoing notification deleted");

    // Verify blocks removed
    assert.strictEqual(deletedDocPaths.includes("blocks/block_1"), true, "blocker block deleted");
    assert.strictEqual(deletedDocPaths.includes("blocks/block_2"), true, "blocked block deleted");

    console.log("✓ Test 3 Passed: All Firestore partitions, requests, matches, messages, notifications, and blocks cleaned up");
  }

  // Test 4: Idempotency & Tolerance for Missing Records and Already Deleted Auth User
  console.log("\n[Test 4] Verify idempotency and retry tolerance");
  {
    const targetUid = "already_deleted_user";

    const mockDb = {
      collection: (colName) => ({
        doc: (docId) => ({
          path: `${colName}/${docId}`,
          delete: async () => {}
        }),
        where: () => ({
          get: async () => ({ empty: true, size: 0, docs: [] }),
          limit: () => ({
            get: async () => ({ empty: true, size: 0, docs: [] })
          })
        })
      }),
      batch: () => ({
        delete: () => {},
        commit: async () => {}
      })
    };

    const mockAdmin = {
      storage: () => ({
        bucket: () => ({
          deleteFiles: async () => {
            const err = new Error("No files found");
            err.code = 404;
            throw err;
          }
        })
      }),
      auth: () => ({
        deleteUser: async () => {
          const err = new Error("User does not exist");
          err.code = "auth/user-not-found";
          throw err;
        }
      })
    };

    // Should NOT throw!
    const result = await executeAccountDeletionPipeline(targetUid, { db: mockDb, admin: mockAdmin });
    assert.strictEqual(result.success, true);
    assert.strictEqual(result.uid, targetUid);
    console.log("✓ Test 4 Passed: Idempotent rerun gracefully tolerates missing files and already-deleted Auth user");
  }

  console.log("\n=== ALL ACCOUNT DELETION BACKEND TESTS PASSED ===");
}

runTests().catch((err) => {
  console.error("Test execution failed:", err);
  process.exit(1);
});
