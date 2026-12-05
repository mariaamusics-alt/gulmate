package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.repository.MatrimonyRepository
import com.example.ui.components.MatrimonyAvatar
import com.example.ui.components.VideoCallDialog
import com.example.ui.components.VoiceCallDialog
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen
import com.example.util.AudioPlayerHelper
import com.example.util.AudioRecorderHelper
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    profile: MatrimonyProfileEntity,
    messages: List<MessageEntity>,
    icebreakers: List<String>,
    isGeneratingIcebreakers: Boolean,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSendVoiceNote: (audioFile: File, durationSeconds: Int) -> Unit,
    onLogCall: (callType: String, durationSeconds: Int) -> Unit,
    onGenerateIcebreakers: () -> Unit,
    onMarkMessagesRead: () -> Unit = {},
    currentViewerUid: String = "",
    modifier: Modifier = Modifier
) {
    val isPhotoAccessGranted = (currentViewerUid.isNotBlank() && profile.allowedViewerUidsList.contains(currentViewerUid)) ||
        profile.id == currentViewerUid ||
        profile.id.startsWith("USER_MY_PROFILE")
    val primaryPhotoUrl = profile.effectivePhotos.firstOrNull().orEmpty()
    val context = LocalContext.current
    var messageText by remember { mutableStateOf("") }

    // Helpers for Audio Playback and Recording
    val audioPlayer = remember { AudioPlayerHelper(context) }
    val audioRecorder = remember { AudioRecorderHelper(context) }

    // Playback state observation
    val currentPlayingUrl by audioPlayer.currentPlayingUrl.collectAsState()
    val isPlaying by audioPlayer.isPlaying.collectAsState()
    val currentPositionMs by audioPlayer.currentPositionMs.collectAsState()
    val durationMs by audioPlayer.durationMs.collectAsState()
    val isBuffering by audioPlayer.isBuffering.collectAsState()

    // Recording State
    var isRecordingVoiceNote by remember { mutableStateOf(false) }
    var isHandsFreeRecording by remember { mutableStateOf(false) }
    var recordingDurationSeconds by remember { mutableIntStateOf(0) }
    var recordedAudioFile by remember { mutableStateOf<File?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var isCancelledBySwipe by remember { mutableStateOf(false) }

    // Recorded Preview State (Listen-back before sending)
    var hasRecordedPreview by remember { mutableStateOf(false) }
    var savedDurationSeconds by remember { mutableIntStateOf(0) }

    var showVoiceCallDialog by remember { mutableStateOf(false) }
    var showVideoCallDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    // Ensure audio resources are released safely when user navigates away
    DisposableEffect(Unit) {
        onDispose {
            audioRecorder.cancelRecording()
            audioPlayer.release()
        }
    }

    // Deduplicate messages in UI for guaranteed single presentation
    val displayMessages = remember(messages) {
        MatrimonyRepository.deduplicateMessages(messages)
    }

    // Recording Timer Coroutine
    LaunchedEffect(isRecordingVoiceNote) {
        if (isRecordingVoiceNote) {
            recordingDurationSeconds = 0
            while (isRecordingVoiceNote) {
                delay(1000)
                recordingDurationSeconds++
            }
        }
    }

    LaunchedEffect(displayMessages.size) {
        if (displayMessages.isNotEmpty()) {
            listState.animateScrollToItem(displayMessages.size - 1)
        }
    }

    val unreadIncomingKey = remember(displayMessages) {
        displayMessages
            .filter { !it.isFromUser && !it.status.trim().equals("READ", ignoreCase = true) }
            .joinToString(",") { it.cloudMessageId ?: it.id.toString() }
    }

    LaunchedEffect(unreadIncomingKey) {
        if (unreadIncomingKey.isNotEmpty()) {
            onMarkMessagesRead()
        }
    }

    // Permission Launcher for Microphone
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            Toast.makeText(context, "Microphone permission granted. Press and hold to record.", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Microphone permission is required to record voice notes.", Toast.LENGTH_SHORT).show()
        }
    }

    fun startRecording() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            try {
                isCancelledBySwipe = false
                isHandsFreeRecording = false
                dragOffsetX = 0f
                audioPlayer.pause()
                val file = audioRecorder.startRecording()
                recordedAudioFile = file
                isRecordingVoiceNote = true
                recordingDurationSeconds = 0
            } catch (e: Exception) {
                Toast.makeText(context, "Could not start recording: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun stopAndSend() {
        if (!isRecordingVoiceNote) return
        isRecordingVoiceNote = false
        isHandsFreeRecording = false
        val duration = recordingDurationSeconds.coerceAtLeast(1)
        val file = audioRecorder.stopRecording()
        if (file != null && file.exists() && file.length() > 0) {
            onSendVoiceNote(file, duration)
        } else {
            Toast.makeText(context, "Voice note too short (hold to record)", Toast.LENGTH_SHORT).show()
        }
        dragOffsetX = 0f
        isCancelledBySwipe = false
    }

    fun stopAndPreview() {
        if (!isRecordingVoiceNote) return
        isRecordingVoiceNote = false
        isHandsFreeRecording = false
        savedDurationSeconds = recordingDurationSeconds.coerceAtLeast(1)
        val file = audioRecorder.stopRecording()
        if (file != null && file.exists() && file.length() > 0) {
            recordedAudioFile = file
            hasRecordedPreview = true
        }
        dragOffsetX = 0f
        isCancelledBySwipe = false
    }

    fun cancelRecording() {
        if (!isRecordingVoiceNote) return
        isRecordingVoiceNote = false
        isHandsFreeRecording = false
        audioRecorder.cancelRecording()
        recordedAudioFile = null
        dragOffsetX = 0f
        isCancelledBySwipe = false
        Toast.makeText(context, "Recording cancelled", Toast.LENGTH_SHORT).show()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("chat_detail_screen")
        ) {
            // Top Bar with Voice Call & Video Call Icons
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MatrimonyAvatar(
                            initials = profile.initials,
                            colorHex = profile.avatarColorHex,
                            size = 38.dp,
                            isVerified = profile.isVerified,
                            isOnline = true,
                            photoUrl = primaryPhotoUrl,
                            isPhotoLocked = profile.isPhotoShielded(primaryPhotoUrl, 0),
                            isAccessGranted = isPhotoAccessGranted
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = profile.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "${profile.profession} • ${profile.city}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showVoiceCallDialog = true },
                        modifier = Modifier.testTag("voice_call_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = "Voice Call",
                            tint = MatrimonyBurgundy
                        )
                    }

                    IconButton(
                        onClick = { showVideoCallDialog = true },
                        modifier = Modifier.testTag("video_call_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = "Video Call",
                            tint = MatrimonyBurgundy
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )

            // Realtime Connection Banner
            Surface(
                color = VerifiedGreen.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = VerifiedGreen,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "End-to-End Encrypted Match Chat",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MatrimonyBurgundy,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Mutual Match",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MatrimonyBurgundy
                    )
                }
            }

            // Messages Thread Area
            if (displayMessages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MatrimonyAvatar(
                            initials = profile.initials,
                            colorHex = profile.avatarColorHex,
                            size = 64.dp,
                            isVerified = profile.isVerified,
                            isOnline = true,
                            photoUrl = primaryPhotoUrl,
                            isPhotoLocked = profile.isPhotoShielded(primaryPhotoUrl, 0),
                            isAccessGranted = isPhotoAccessGranted
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "You are matched with ${profile.name}!",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Start the conversation with a message, voice note, or call.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(displayMessages, key = { "${it.id}_${it.timestamp}" }) { msg ->
                        MessageBubble(
                            message = msg,
                            matchName = profile.name,
                            audioPlayer = audioPlayer,
                            currentPlayingUrl = currentPlayingUrl,
                            isPlaying = isPlaying,
                            currentPositionMs = currentPositionMs,
                            durationMs = durationMs,
                            isBuffering = isBuffering
                        )
                    }
                }
            }

            // AI Icebreaker Prompt Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Surface(
                    onClick = onGenerateIcebreakers,
                    shape = RoundedCornerShape(12.dp),
                    color = MatrimonyBurgundy.copy(alpha = 0.08f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_icebreaker_button")
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isGeneratingIcebreakers) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = MatrimonyBurgundy)
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MatrimonyBurgundy,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isGeneratingIcebreakers) "Gemini is crafting icebreakers..." else "Generate AI Icebreakers with Gemini",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MatrimonyBurgundy
                        )
                    }
                }

                if (icebreakers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Suggested Starters (Tap to paste):",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        icebreakers.forEach { icebreaker ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { messageText = icebreaker }
                            ) {
                                Text(
                                    text = "💡 $icebreaker",
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(8.dp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Input Bar with Real Voice Note Recording
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (hasRecordedPreview) {
                    // Listen Back to Recorded Voice Note Preview UI
                    val previewFile = recordedAudioFile
                    val isPreviewPlaying = isPlaying && previewFile != null && currentPlayingUrl == previewFile.absolutePath
                    val previewDurationMs = if (durationMs > 0L) durationMs else (savedDurationSeconds * 1000L)
                    val sliderVal = if (isPreviewPlaying && previewDurationMs > 0L) {
                        (currentPositionMs.toFloat() / previewDurationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    val durationMin = savedDurationSeconds / 60
                    val durationSec = savedDurationSeconds % 60
                    val timeStr = String.format("%02d:%02d", durationMin, durationSec)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("voice_note_preview_bar")
                    ) {
                        Text(
                            text = "🎧 Listen back before sending:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MatrimonyBurgundy
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    audioPlayer.stop()
                                    hasRecordedPreview = false
                                    recordedAudioFile?.delete()
                                    recordedAudioFile = null
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete Recorded Preview",
                                    tint = Color.Red
                                )
                            }

                            IconButton(
                                onClick = {
                                    previewFile?.let { file ->
                                        audioPlayer.togglePlayPause(file.absolutePath)
                                    }
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MatrimonyBurgundy)
                            ) {
                                Icon(
                                    imageVector = if (isPreviewPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Listen Back Play/Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Preview Voice Note", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(timeStr, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Slider(
                                    value = sliderVal,
                                    onValueChange = { frac ->
                                        previewFile?.let { file ->
                                            if (currentPlayingUrl != file.absolutePath) {
                                                audioPlayer.play(file.absolutePath)
                                            }
                                            audioPlayer.seekTo((frac * previewDurationMs).toLong())
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(24.dp),
                                    colors = SliderDefaults.colors(
                                        thumbColor = MatrimonyBurgundy,
                                        activeTrackColor = MatrimonyBurgundy
                                    )
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            IconButton(
                                onClick = {
                                    audioPlayer.stop()
                                    hasRecordedPreview = false
                                    previewFile?.let { file ->
                                        onSendVoiceNote(file, savedDurationSeconds)
                                    }
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MatrimonyBurgundy)
                                    .testTag("send_preview_voice_note_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send Recorded Voice Note",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isRecordingVoiceNote) {
                            // Active Audio Recording UI (Pulsing Indicator + Swipe to Cancel)
                            val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                            val pulseAlpha by infiniteTransition.animateFloat(
                                initialValue = 0.3f,
                                targetValue = 1.0f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(600, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "pulseAlpha"
                            )

                            val durationMin = recordingDurationSeconds / 60
                            val durationSec = recordingDurationSeconds % 60
                            val timeStr = String.format("%02d:%02d", durationMin, durationSec)

                            // Discard / Trash button
                            IconButton(
                                onClick = { cancelRecording() },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("discard_voice_note_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Discard Voice Note",
                                    tint = Color.Red
                                )
                            }

                            // Recording timer and waveform cue (moves with swipe-to-cancel)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .offset { IntOffset(dragOffsetX.roundToInt(), 0) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color.Red.copy(alpha = pulseAlpha))
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = timeStr,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Red
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronLeft,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Slide to cancel",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Stop & Preview Button
                            IconButton(
                                onClick = { stopAndPreview() },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .testTag("preview_voice_note_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = "Stop to Preview",
                                    tint = MatrimonyBurgundy,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))
                        } else {
                            OutlinedTextField(
                                value = messageText,
                                onValueChange = { messageText = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_input_field"),
                                placeholder = { Text("Message or hold mic to record...") },
                                shape = RoundedCornerShape(24.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MatrimonyBurgundy,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                maxLines = 3
                            )

                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        // Right Action Button (Persistent in composition tree!)
                        if (messageText.isNotBlank() && !isRecordingVoiceNote) {
                            IconButton(
                                onClick = {
                                    onSendMessage(messageText)
                                    messageText = ""
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(MatrimonyBurgundy, CircleShape)
                                    .testTag("send_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            val density = LocalDensity.current
                            val cancelThresholdPx = with(density) { 120.dp.toPx() }

                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isRecordingVoiceNote) {
                                            Color(0xFFD32F2F)
                                        } else {
                                            MatrimonyBurgundy
                                        }
                                    )
                                    .testTag("record_voice_note_button")
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                // 1. Wait for touch down & immediately consume to lock pointer
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                down.consume()

                                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                    continue
                                                }

                                                // 2. Call startRecording() when pressed
                                                startRecording()

                                                var totalDragX = 0f
                                                var isCancelled = false
                                                val pointerId = down.id

                                                while (true) {
                                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                                    val change = event.changes.firstOrNull { it.id == pointerId }

                                                    if (change == null || !change.pressed) {
                                                        // 3. Call stopAndSend() only when the user deliberately lifts their finger
                                                        if (!isCancelled) {
                                                            stopAndSend()
                                                        }
                                                        break
                                                    }

                                                    // Consume all pointer movement so minor finger movements do NOT trigger a cancel event
                                                    val dragDelta = change.positionChange().x
                                                    totalDragX += dragDelta
                                                    if (totalDragX < 0f) {
                                                        dragOffsetX = totalDragX
                                                    }

                                                    // 4. Call cancelRecording() only if the user explicitly drags far away (lock release/swipe to cancel)
                                                    if (totalDragX < -cancelThresholdPx) {
                                                        isCancelled = true
                                                        isCancelledBySwipe = true
                                                        cancelRecording()
                                                        break
                                                    }

                                                    change.consume()
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Record Voice Note",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Voice Call Overlay
        if (showVoiceCallDialog) {
            VoiceCallDialog(
                profile = profile,
                onEndCall = { duration ->
                    showVoiceCallDialog = false
                    if (duration > 0) {
                        onLogCall("Voice Call", duration)
                    }
                }
            )
        }

        // Video Call Overlay
        if (showVideoCallDialog) {
            VideoCallDialog(
                profile = profile,
                onEndCall = { duration ->
                    showVideoCallDialog = false
                    if (duration > 0) {
                        onLogCall("Video Call", duration)
                    }
                }
            )
        }
    }
}

@Composable
private fun MessageBubble(
    message: MessageEntity,
    matchName: String,
    audioPlayer: AudioPlayerHelper,
    currentPlayingUrl: String?,
    isPlaying: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    isBuffering: Boolean
) {
    val isUser = message.isFromUser
    val timeFormatted = remember(message.timestamp) {
        try {
            val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
            sdf.format(Date(message.timestamp))
        } catch (e: Exception) {
            "Just now"
        }
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = if (isUser) MatrimonyBurgundy else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth(0.85f)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (!isUser) {
                    Text(
                        text = message.senderName.ifBlank { matchName },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MatrimonyBurgundy
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                when (message.messageType) {
                    "VOICE_NOTE" -> {
                        VoiceNoteBubbleContent(
                            message = message,
                            isUser = isUser,
                            audioPlayer = audioPlayer,
                            currentPlayingUrl = currentPlayingUrl,
                            isPlaying = isPlaying,
                            currentPositionMs = currentPositionMs,
                            durationMs = durationMs,
                            isBuffering = isBuffering
                        )
                    }
                    "CALL_LOG" -> {
                        CallLogBubbleContent(
                            text = message.text,
                            isUser = isUser
                        )
                    }
                    else -> {
                        Text(
                            text = message.text,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = timeFormatted,
                        fontSize = 10.sp,
                        color = if (isUser) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isUser) {
                        Spacer(modifier = Modifier.width(4.dp))
                        when (message.status.trim().uppercase()) {
                            "READ" -> {
                                Icon(
                                    imageVector = Icons.Default.DoneAll,
                                    contentDescription = "Read",
                                    tint = Color(0xFF80D8FF),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            "DELIVERED" -> {
                                Icon(
                                    imageVector = Icons.Default.DoneAll,
                                    contentDescription = "Delivered",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            "FAILED" -> {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = "Failed",
                                    tint = Color(0xFFFF8A80),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Sent",
                                    tint = Color.White.copy(alpha = 0.75f),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceNoteBubbleContent(
    message: MessageEntity,
    isUser: Boolean,
    audioPlayer: AudioPlayerHelper,
    currentPlayingUrl: String?,
    isPlaying: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    isBuffering: Boolean
) {
    val context = LocalContext.current
    val url = message.mediaUrl
    val isThisPlaying = isPlaying && !url.isNullOrBlank() && currentPlayingUrl == url
    val isThisBuffering = isBuffering && !url.isNullOrBlank() && currentPlayingUrl == url

    val effectiveDurationMs = if (isThisPlaying && durationMs > 0L) {
        durationMs
    } else {
        (message.audioDurationSeconds.coerceAtLeast(1) * 1000L)
    }

    val sliderFraction = if (isThisPlaying && effectiveDurationMs > 0L) {
        (currentPositionMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val displaySeconds = if (isThisPlaying) {
        (currentPositionMs / 1000L).toInt()
    } else {
        message.audioDurationSeconds.coerceAtLeast(1)
    }
    val min = displaySeconds / 60
    val sec = displaySeconds % 60
    val timeLabel = String.format("%02d:%02d", min, sec)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                if (!url.isNullOrBlank()) {
                    audioPlayer.togglePlayPause(url)
                } else {
                    Toast.makeText(context, "Audio file is preparing...", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (isUser) Color.White.copy(alpha = 0.25f) else MatrimonyBurgundy.copy(alpha = 0.15f))
        ) {
            if (isThisBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = if (isUser) Color.White else MatrimonyBurgundy,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = if (isThisPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play/Pause Voice Note",
                    tint = if (isUser) Color.White else MatrimonyBurgundy,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = if (isUser) Color.White else MatrimonyBurgundy,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Voice Note",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isUser) Color.White else MatrimonyBurgundy
                    )
                }

                Text(
                    text = timeLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isUser) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Slider(
                value = sliderFraction,
                onValueChange = { frac ->
                    if (!url.isNullOrBlank()) {
                        if (currentPlayingUrl != url) {
                            audioPlayer.play(url)
                        }
                        audioPlayer.seekTo((frac * effectiveDurationMs).toLong())
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
                colors = SliderDefaults.colors(
                    thumbColor = if (isUser) Color.White else MatrimonyBurgundy,
                    activeTrackColor = if (isUser) Color.White else MatrimonyBurgundy,
                    inactiveTrackColor = if (isUser) Color.White.copy(alpha = 0.35f) else MatrimonyBurgundy.copy(alpha = 0.2f)
                )
            )
        }
    }
}

@Composable
private fun CallLogBubbleContent(text: String, isUser: Boolean) {
    val isVideo = text.contains("Video", ignoreCase = true)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        Icon(
            imageVector = if (isVideo) Icons.Default.Videocam else Icons.Default.Call,
            contentDescription = null,
            tint = if (isUser) Color.White else MatrimonyBurgundy,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
        )
    }
}
