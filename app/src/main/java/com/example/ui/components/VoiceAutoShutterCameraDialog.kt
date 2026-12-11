package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.LocalNeoTokens
import kotlinx.coroutines.delay

private const val CAM_TAG = "NeoAutoCamera"

@SuppressLint("MissingPermission")
@Composable
fun VoiceAutoShutterCameraDialog(
    autoClick: Boolean = true,
    onPhotoCaptured: (ByteArray, Bitmap?) -> Unit,
    onFallbackSystemCamera: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    val context = LocalContext.current

    var countdown by remember { mutableIntStateOf(if (autoClick) 2 else 0) }
    var statusText by remember { mutableStateOf("Starting camera preview...") }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var cameraReady by remember { mutableStateOf(false) }

    val holder = remember { Camera2CaptureHolder(context) }

    DisposableEffect(Unit) {
        onDispose { holder.close() }
    }

    LaunchedEffect(cameraReady, autoClick) {
        if (cameraReady && autoClick) {
            statusText = "Auto-shutter in 2..."
            countdown = 2
            delay(900L)
            statusText = "Auto-shutter in 1..."
            countdown = 1
            delay(900L)
            countdown = 0
            statusText = "Clicking photo..."
            holder.captureNow(
                onCaptured = { bytes ->
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    onPhotoCaptured(bytes, bmp)
                },
                onError = { err ->
                    cameraError = err
                }
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("NEO Voice Camera") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).apply {
                                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                        holder.openCamera(
                                            surfaceTexture = st,
                                            onReady = {
                                                cameraReady = true
                                                statusText = if (autoClick) "Hold steady..." else "Camera ready"
                                            },
                                            onError = { err -> cameraError = err }
                                        )
                                    }

                                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                        holder.close()
                                        return true
                                    }

                                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                    )

                    if (countdown > 0 && cameraReady) {
                        Text(
                            text = "$countdown",
                            style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                    }
                }

                if (cameraError != null) {
                    Text(
                        text = cameraError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.error
                    )
                    NeoButton(
                        text = "Open System Camera",
                        icon = Icons.Rounded.CameraAlt,
                        primary = false,
                        onClick = {
                            onDismiss()
                            onFallbackSystemCamera()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    enabled = cameraReady,
                    onClick = {
                        statusText = "Clicking photo..."
                        holder.captureNow(
                            onCaptured = { bytes ->
                                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                onPhotoCaptured(bytes, bmp)
                            },
                            onError = { cameraError = it }
                        )
                    }
                ) { Text("Click Now") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@SuppressLint("MissingPermission")
private class Camera2CaptureHolder(private val context: Context) {
    private val mainHandler = Handler(android.os.Looper.getMainLooper())
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var pendingCallback: ((ByteArray) -> Unit)? = null

    fun openCamera(
        surfaceTexture: SurfaceTexture,
        onReady: () -> Unit,
        onError: (String) -> Unit
    ) {
        val safeReady = { mainHandler.post { onReady() } }
        val safeError: (String) -> Unit = { msg -> mainHandler.post { onError(msg) } }
        runCatching {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
            } ?: manager.cameraIdList.firstOrNull()
                ?: throw IllegalStateException("No camera available on this device.")

            thread = HandlerThread("NeoCamThread").apply { start() }
            handler = Handler(thread!!.looper)

            imageReader = ImageReader.newInstance(1280, 960, ImageFormat.JPEG, 2).apply {
                setOnImageAvailableListener({ reader ->
                    val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                    try {
                        val buffer = image.planes[0].buffer
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        val cb = pendingCallback
                        pendingCallback = null
                        if (cb != null) {
                            mainHandler.post { cb(bytes) }
                        }
                    } finally {
                        image.close()
                    }
                }, handler)
            }

            manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    surfaceTexture.setDefaultBufferSize(1280, 960)
                    val previewSurface = Surface(surfaceTexture)
                    val readerSurface = imageReader!!.surface
                    runCatching {
                        @Suppress("DEPRECATION")
                        camera.createCaptureSession(
                            listOf(previewSurface, readerSurface),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(captureSession: CameraCaptureSession) {
                                    session = captureSession
                                    runCatching {
                                        val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                            addTarget(previewSurface)
                                        }
                                        captureSession.setRepeatingRequest(req.build(), null, handler)
                                        safeReady()
                                    }
                                }

                                override fun onConfigureFailed(captureSession: CameraCaptureSession) {
                                    safeError("Camera session configuration failed.")
                                }
                            },
                            handler
                        )
                    }.onFailure { safeError(it.localizedMessage ?: "Camera preview failed.") }
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    cameraDevice = null
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    cameraDevice = null
                    safeError("Camera hardware error ($error).")
                }
            }, handler)
        }.onFailure {
            Log.e(CAM_TAG, "openCamera failed", it)
            safeError(it.localizedMessage ?: "Unable to open camera.")
        }
    }

    fun captureNow(onCaptured: (ByteArray) -> Unit, onError: (String) -> Unit) {
        val cam = cameraDevice
        val capSession = session
        val reader = imageReader
        if (cam == null || capSession == null || reader == null) {
            onError("Camera is not ready yet.")
            return
        }
        runCatching {
            pendingCallback = onCaptured
            val req = cam.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                addTarget(reader.surface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            }
            capSession.capture(req.build(), null, handler)
        }.onFailure {
            pendingCallback = null
            onError(it.localizedMessage ?: "Shutter capture failed.")
        }
    }

    fun close() {
        runCatching { session?.close() }
        runCatching { cameraDevice?.close() }
        runCatching { imageReader?.close() }
        runCatching { thread?.quitSafely() }
        session = null
        cameraDevice = null
        imageReader = null
        thread = null
        handler = null
    }
}
