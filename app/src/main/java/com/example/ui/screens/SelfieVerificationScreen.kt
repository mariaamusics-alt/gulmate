package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.LuxuryGoldGradient
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen
import com.example.ui.viewmodel.SelfieVerificationUiState
import com.example.ui.viewmodel.SelfieVerificationViewModel
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

enum class SelfieCameraAvailability {
    CHECKING,
    FRONT_CAMERA_READY,
    FRONT_UNAVAILABLE_BACK_AVAILABLE,
    BACK_CAMERA_CONFIRMED,
    NO_CAMERA_OR_INIT_ERROR
}

/**
 * Live Camera Selfie Verification Screen with Face Guide Oval Overlay.
 *
 * Requirements strictly enforced:
 * - Live front-camera preview using CameraX (never silently switches to rear camera without user confirmation)
 * - Oval face guide overlay in center of preview screen
 * - No gallery picker (enforce strictly live capture)
 * - "Capture & Verify" button that captures the frame as compressed JPEG
 * - Uploads to private Firebase Storage: users/{userId}/verification/selfie_verification.jpg
 * - Face comparison against authenticated user's reference gallery photos
 * - Firestore update: isVerified = true, verificationStatus = "VERIFIED" (or "FAILED")
 */
@Composable
fun SelfieVerificationScreen(
    userId: String,
    profileImageUrl: String,
    onBack: () -> Unit,
    onVerificationComplete: (isVerified: Boolean) -> Unit,
    onVerificationResult: ((com.example.data.repository.BiometricVerificationResult) -> Unit)? = null,
    referencePhotoUrls: List<String> = emptyList(),
    onSkip: () -> Unit = onBack,
    modifier: Modifier = Modifier,
    viewModel: SelfieVerificationViewModel = viewModel(),
    initialCameraAvailabilityForTest: SelfieCameraAvailability? = null,
    initialCameraErrorMessageForTest: String? = null,
    isAlreadyVerified: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsState()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    BackHandler {
        viewModel.resetState()
        onBack()
    }

    val cameraExecutor: ExecutorService = remember { Executors.newSingleThreadExecutor() }
    var imageCapture: ImageCapture? by remember { mutableStateOf(null) }
    var previewViewRef: PreviewView? by remember { mutableStateOf(null) }
    var cameraProviderRef: ProcessCameraProvider? by remember { mutableStateOf(null) }
    var isCapturingFrame by remember { mutableStateOf(false) }
    var useBackCameraConfirmed by remember {
        mutableStateOf(initialCameraAvailabilityForTest == SelfieCameraAvailability.BACK_CAMERA_CONFIRMED)
    }
    var cameraAvailability by remember {
        mutableStateOf(initialCameraAvailabilityForTest ?: SelfieCameraAvailability.CHECKING)
    }
    var cameraInitError by remember {
        mutableStateOf(initialCameraErrorMessageForTest)
    }

    fun bindSelectedCamera(
        provider: ProcessCameraProvider,
        previewView: PreviewView,
        allowConfirmedBackCamera: Boolean
    ) {
        try {
            val hasFront = runCatching { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false)
            val hasBack = runCatching { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false)

            val selectorToBind: CameraSelector? = when {
                hasFront -> {
                    cameraAvailability = SelfieCameraAvailability.FRONT_CAMERA_READY
                    cameraInitError = null
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }
                hasBack && allowConfirmedBackCamera -> {
                    cameraAvailability = SelfieCameraAvailability.BACK_CAMERA_CONFIRMED
                    cameraInitError = null
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                hasBack && !allowConfirmedBackCamera -> {
                    provider.unbindAll()
                    imageCapture = null
                    cameraAvailability = SelfieCameraAvailability.FRONT_UNAVAILABLE_BACK_AVAILABLE
                    cameraInitError = null
                    null
                }
                else -> {
                    provider.unbindAll()
                    imageCapture = null
                    cameraAvailability = SelfieCameraAvailability.NO_CAMERA_OR_INIT_ERROR
                    cameraInitError = "No front or rear camera hardware is available on this device."
                    null
                }
            }

            if (selectorToBind != null) {
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    selectorToBind,
                    preview,
                    capture
                )
                imageCapture = capture
            }
        } catch (e: Throwable) {
            Log.e("SelfieVerification", "Camera binding failed: ${e.message}", e)
            imageCapture = null
            cameraAvailability = SelfieCameraAvailability.NO_CAMERA_OR_INIT_ERROR
            cameraInitError = "Camera initialization failed: ${e.localizedMessage ?: "Unable to bind camera to lifecycle."}"
        }
    }

    DisposableEffect(lifecycleOwner) {
        onDispose {
            try {
                cameraProviderRef?.unbindAll()
            } catch (_: Throwable) {}
            imageCapture = null
            cameraExecutor.shutdown()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("selfie_verification_screen")
    ) {
        if (!hasCameraPermission) {
            // Permission Request State
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp)
                    .testTag("camera_permission_denied_container"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Camera Permission Required",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Gulmate requires live camera access to capture an authentic verification selfie. Gallery uploads are disabled to prevent fake profiles.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("grant_camera_permission_button")
                ) {
                    Text("Grant Camera Permission")
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        viewModel.resetState()
                        onBack()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("permission_denied_back_button")
                ) {
                    Text("Return to Profile", color = Color.White)
                }
            }
        } else {
            // 1. Live CameraX Viewfinder (Requires Front Camera; never silently switches to Back Camera)
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    previewViewRef = previewView

                    if (initialCameraAvailabilityForTest == null) {
                        try {
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener({
                                try {
                                    val cameraProvider = cameraProviderFuture.get()
                                    cameraProviderRef = cameraProvider
                                    bindSelectedCamera(
                                        provider = cameraProvider,
                                        previewView = previewView,
                                        allowConfirmedBackCamera = useBackCameraConfirmed
                                    )
                                } catch (e: Throwable) {
                                    Log.e("SelfieVerification", "CameraProvider get failed: ${e.message}", e)
                                    imageCapture = null
                                    cameraAvailability = SelfieCameraAvailability.NO_CAMERA_OR_INIT_ERROR
                                    cameraInitError = "Camera initialization failed: ${e.localizedMessage ?: "Camera service unavailable."}"
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                        } catch (e: Throwable) {
                            Log.e("SelfieVerification", "CameraProvider initialization failed: ${e.message}", e)
                            imageCapture = null
                            cameraAvailability = SelfieCameraAvailability.NO_CAMERA_OR_INIT_ERROR
                            cameraInitError = "Camera initialization failed: ${e.localizedMessage ?: "Camera provider unavailable."}"
                        }
                    }

                    previewView
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("camerax_preview_view")
            )

            // 2. Center Oval Face Guide Overlay with Scrim Dimming
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("face_guide_oval_canvas")
            ) {
                val canvasWidth = size.width
                val canvasHeight = size.height

                val ovalWidth = canvasWidth * 0.76f
                val ovalHeight = canvasHeight * 0.48f
                val left = (canvasWidth - ovalWidth) / 2f
                val top = (canvasHeight - ovalHeight) / 2.6f

                // Outer dimmed scrim
                val fullRect = Path().apply {
                    addRect(Rect(0f, 0f, canvasWidth, canvasHeight))
                }
                val ovalHole = Path().apply {
                    addOval(Rect(left, top, left + ovalWidth, top + ovalHeight))
                }
                val scrimPath = Path.combine(PathOperation.Difference, fullRect, ovalHole)
                drawPath(scrimPath, color = Color.Black.copy(alpha = 0.60f))

                // Oval border guide in verified brand tint
                drawOval(
                    color = Color(0xFF1DA1F2), // Material 3 Verified Blue
                    topLeft = Offset(left, top),
                    size = Size(ovalWidth, ovalHeight),
                    style = Stroke(width = 3.5.dp.toPx())
                )
            }

            // 3. Top Navigation & Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        viewModel.resetState()
                        onBack()
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .testTag("selfie_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = Color(0xFF1DA1F2),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Blue Badge Verification",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                TextButton(
                    onClick = {
                        viewModel.resetState()
                        onSkip()
                    },
                    modifier = Modifier.testTag("skip_verification_button")
                ) {
                    Text(
                        text = "Skip for Now",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // 4. Face Guide Instruction Pill + Rear Camera Mode Banner (when explicitly confirmed)
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 70.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.70f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Face,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Center your face inside the oval",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (cameraAvailability == SelfieCameraAvailability.BACK_CAMERA_CONFIRMED) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MatrimonyBurgundy.copy(alpha = 0.90f),
                        modifier = Modifier.testTag("rear_camera_confirmed_banner")
                    ) {
                        Text(
                            text = "Rear Camera Mode (User Confirmed)",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // 5. Bottom Controls (Strictly Live Capture - Gallery Disabled)
            val isCameraReadyForCapture =
                cameraAvailability == SelfieCameraAvailability.FRONT_CAMERA_READY ||
                    cameraAvailability == SelfieCameraAvailability.BACK_CAMERA_CONFIRMED

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "🔒 Live Biometric Check • Gallery uploads disabled to ensure authenticity",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Capture & Verify Button
                Button(
                    onClick = {
                        val mainExecutor = ContextCompat.getMainExecutor(context)
                        val capture = imageCapture
                        if (capture == null || !isCameraReadyForCapture) {
                            viewModel.reportCaptureError(
                                cameraInitError
                                    ?: "Camera is not ready for capture. Please ensure your camera is available and try again."
                            )
                            return@Button
                        }

                        isCapturingFrame = true
                        val isFrontCameraActive = cameraAvailability == SelfieCameraAvailability.FRONT_CAMERA_READY
                        try {
                            capture.takePicture(
                                cameraExecutor,
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        try {
                                            val bytes = imageProxyToJpegBytes(
                                                image = image,
                                                mirrorHorizontally = isFrontCameraActive
                                            )
                                            image.close()
                                            mainExecutor.execute {
                                                isCapturingFrame = false
                                                if (bytes.isEmpty()) {
                                                    viewModel.reportCaptureError("Captured selfie frame was empty. Please try again.")
                                                } else {
                                                    viewModel.verifySelfieCapture(
                                                        userId = userId,
                                                        profileImageUrl = profileImageUrl,
                                                        rawPhotoBytes = bytes,
                                                        referencePhotoUrls = referencePhotoUrls,
                                                        contextOverride = context,
                                                        preserveExistingVerifiedBadge = isAlreadyVerified
                                                    )
                                                }
                                            }
                                        } catch (e: Throwable) {
                                            Log.e("SelfieVerification", "Capture processing failed: ${e.message}", e)
                                            runCatching { image.close() }
                                            mainExecutor.execute {
                                                isCapturingFrame = false
                                                viewModel.reportCaptureError("Unable to process captured selfie frame (${e.localizedMessage ?: "image error"}). Please try again.")
                                            }
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        Log.e("SelfieVerification", "Camera capture error: ${exception.message}", exception)
                                        mainExecutor.execute {
                                            isCapturingFrame = false
                                            viewModel.reportCaptureError(
                                                "Camera capture failed (${exception.localizedMessage ?: "Camera unavailable"}). Please ensure your camera is unobstructed and try again."
                                            )
                                        }
                                    }
                                }
                            )
                        } catch (e: Throwable) {
                            isCapturingFrame = false
                            viewModel.reportCaptureError("Unable to capture selfie from camera (${e.localizedMessage ?: "capture failed"}). Please try again.")
                        }
                    },
                    enabled = isCameraReadyForCapture && !isCapturingFrame && uiState !is SelfieVerificationUiState.Processing,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1DA1F2), // Twitter/M3 Verified Blue
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("capture_and_verify_button")
                ) {
                    if (isCapturingFrame) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Capturing Frame...", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Capture & Verify", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 5b. Explicit Confirmation Dialog when Front Camera is Unavailable but Rear Camera Exists
            if (cameraAvailability == SelfieCameraAvailability.FRONT_UNAVAILABLE_BACK_AVAILABLE) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.85f))
                        .testTag("front_camera_unavailable_dialog"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = MatrimonyBurgundy,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Front Selfie Camera Unavailable",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "A front-facing camera was not detected on this device. For your security and privacy, we never switch to the rear camera without your explicit confirmation.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = {
                                    useBackCameraConfirmed = true
                                    cameraAvailability = SelfieCameraAvailability.BACK_CAMERA_CONFIRMED
                                    val provider = cameraProviderRef
                                    val preview = previewViewRef
                                    if (provider != null && preview != null) {
                                        bindSelectedCamera(
                                            provider = provider,
                                            previewView = preview,
                                            allowConfirmedBackCamera = true
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("confirm_rear_camera_button")
                            ) {
                                Text("Use Rear Camera Instead", fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    viewModel.resetState()
                                    onBack()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cancel_rear_camera_button")
                            ) {
                                Text("Return to Profile")
                            }
                        }
                    }
                }
            }

            // 5c. Camera Initialization Failure Overlay (No Camera Available or Binding Failed)
            if (cameraAvailability == SelfieCameraAvailability.NO_CAMERA_OR_INIT_ERROR) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.85f))
                        .testTag("camera_init_error_overlay"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = "Camera Error",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Camera Unavailable",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = cameraInitError
                                    ?: "Unable to initialize the camera for live selfie verification.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = {
                                    viewModel.resetState()
                                    onBack()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("camera_error_back_button")
                            ) {
                                Text("Return to Profile", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 6. Processing Dialog / Sheet
        if (uiState is SelfieVerificationUiState.Processing) {
            val step = (uiState as SelfieVerificationUiState.Processing).stepDescription
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .testTag("verification_processing_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF1E1E1E),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFF1DA1F2),
                            modifier = Modifier.size(48.dp),
                            strokeWidth = 3.dp
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "AI Biometric Verification",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Immediately notify caller of verification result (skip stripping an existing verified badge on failed voluntary re-check)
        LaunchedEffect(uiState, isAlreadyVerified) {
            when (val state = uiState) {
                is SelfieVerificationUiState.Success -> onVerificationResult?.invoke(state.result)
                is SelfieVerificationUiState.Failed -> {
                    if (!isAlreadyVerified) {
                        onVerificationResult?.invoke(state.result)
                    }
                }
                else -> Unit
            }
        }

        // 7. Result Dialog: SUCCESS (Blue Verified Badge)
        if (uiState is SelfieVerificationUiState.Success) {
            val result = (uiState as SelfieVerificationUiState.Success).result
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .testTag("verification_success_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF1DA1F2).copy(alpha = 0.12f),
                            modifier = Modifier.size(76.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Verified Blue Badge",
                                    tint = Color(0xFF1DA1F2),
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Profile Verified",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF1DA1F2),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Congratulations! Your live selfie matched your profile photo (${result.confidence}% match score). You have received the Blue Verified Badge on your profile.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (result.reason.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = result.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = {
                                viewModel.resetState()
                                onVerificationResult?.invoke(result)
                                onVerificationComplete(true)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1DA1F2)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verification_done_button")
                        ) {
                            Text("Done • Return to Profile", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 8. Result Dialog: FAILED (Mismatch)
        if (uiState is SelfieVerificationUiState.Failed) {
            val result = (uiState as SelfieVerificationUiState.Failed).result
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .testTag("verification_failed_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            modifier = Modifier.size(76.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = "Not Verified",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Not Verified (${result.confidence}% Match)",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = result.reason.ifBlank { "Live selfie landmarks did not sufficiently match the registered profile image." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = { viewModel.resetState() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verification_retry_button")
                        ) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Try Again", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.resetState()
                                if (!isAlreadyVerified) {
                                    onVerificationResult?.invoke(result)
                                }
                                onVerificationComplete(isAlreadyVerified)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verification_failed_back_button")
                        ) {
                            Text("Return to Profile")
                        }
                    }
                }
            }
        }

        // 9. Error Dialog (Service / Network / Camera error — distinct from 0% Match)
        if (uiState is SelfieVerificationUiState.Error) {
            val msg = (uiState as SelfieVerificationUiState.Error).message
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .testTag("verification_error_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = "Verification Error",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Verification Error",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = msg,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { viewModel.resetState() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verification_error_dismiss_button")
                        ) {
                            Text("Try Again", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.resetState()
                                onBack()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Return to Profile")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Converts an ImageProxy from CameraX into downsampled, compressed JPEG bytes,
 * correcting rotation & horizontal mirror orientation (for front-camera only) without risking OutOfMemoryError.
 */
private fun imageProxyToJpegBytes(
    image: ImageProxy,
    mirrorHorizontally: Boolean = true
): ByteArray {
    val rawBitmap: Bitmap? = runCatching { image.toBitmap() }.getOrNull() ?: run {
        val plane = image.planes.firstOrNull() ?: return ByteArray(0)
        val buffer: ByteBuffer = plane.buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        var sampleSize = 1
        val maxDim = 768
        while ((boundsOpts.outWidth / sampleSize) > maxDim * 2 || (boundsOpts.outHeight / sampleSize) > maxDim * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    if (rawBitmap == null) {
        val plane = image.planes.firstOrNull() ?: return ByteArray(0)
        val buffer = plane.buffer
        buffer.rewind()
        val rawBytes = ByteArray(buffer.remaining())
        buffer.get(rawBytes)
        return rawBytes
    }

    val maxDimension = 768
    val scaledBitmap = if (rawBitmap.width > maxDimension || rawBitmap.height > maxDimension) {
        val ratio = minOf(maxDimension.toFloat() / rawBitmap.width, maxDimension.toFloat() / rawBitmap.height)
        val targetW = (rawBitmap.width * ratio).toInt().coerceAtLeast(64)
        val targetH = (rawBitmap.height * ratio).toInt().coerceAtLeast(64)
        Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true)
    } else {
        rawBitmap
    }

    // Handle rotation degrees from sensor + horizontal mirror for front-camera selfie
    val rotationDegrees = image.imageInfo.rotationDegrees
    val matrix = Matrix()
    if (rotationDegrees != 0) {
        matrix.postRotate(rotationDegrees.toFloat())
    }
    if (mirrorHorizontally) {
        matrix.postScale(-1f, 1f, scaledBitmap.width / 2f, scaledBitmap.height / 2f)
    }

    val rotatedBitmap = Bitmap.createBitmap(
        scaledBitmap,
        0,
        0,
        scaledBitmap.width,
        scaledBitmap.height,
        matrix,
        true
    )

    val outputStream = ByteArrayOutputStream()
    rotatedBitmap.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
    return outputStream.toByteArray()
}
