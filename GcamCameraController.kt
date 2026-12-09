package com.renggacandhy.gcam.camera

import android.content.ContentValues
import android.content.Context
import android.hardware.camera2.CaptureRequest
import android.os.Build
import android.provider.MediaStore
import android.util.Range
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.renggacandhy.gcam.model.SharpDetailMode
import com.renggacandhy.gcam.model.StabilizerMode
import java.util.concurrent.Executor

class GcamCameraController(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner
) {
    @Volatile private var camera: Camera? = null
    @Volatile private var imageCapture: ImageCapture? = null
    private val mainExecutor: Executor = ContextCompat.getMainExecutor(context)
    private var provider: ProcessCameraProvider? = null

    @OptIn(ExperimentalCamera2Interop::class)
    fun bindCamera(
        previewView: PreviewView,
        stabilizerMode: StabilizerMode,
        sharpDetailMode: SharpDetailMode,
        hdrEnabled: Boolean,
        flashMode: Int = 0
    ) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val cameraProvider = future.get()
                provider = cameraProvider

                val previewBuilder = Preview.Builder()
                val previewInterop = Camera2Interop.Extender(previewBuilder)

                if (stabilizerMode == StabilizerMode.OFF) {
                    previewInterop.setCaptureRequestOption(
                        CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                        CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF
                    )
                    previewInterop.setCaptureRequestOption(
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF
                    )
                } else {
                    previewInterop.setCaptureRequestOption(
                        CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                        CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON
                    )
                    // Preview stabilization request is supported from Android 13.
                    if (Build.VERSION.SDK_INT >= 33) {
                        previewInterop.setCaptureRequestOption(
                            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                            CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_PREVIEW_STABILIZATION
                        )
                    }
                }

                val preview = previewBuilder.build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

                val captureBuilder = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setJpegQuality(98)

                val captureInterop = Camera2Interop.Extender(captureBuilder)
                captureInterop.setCaptureRequestOption(
                    CaptureRequest.NOISE_REDUCTION_MODE,
                    CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY
                )
                captureInterop.setCaptureRequestOption(
                    CaptureRequest.EDGE_MODE,
                    if (sharpDetailMode == SharpDetailMode.ULTRA_SHARP)
                        CaptureRequest.EDGE_MODE_HIGH_QUALITY
                    else CaptureRequest.EDGE_MODE_FAST
                )
                if (stabilizerMode != StabilizerMode.OFF) {
                    captureInterop.setCaptureRequestOption(
                        CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                        CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON
                    )
                }

                val capture = captureBuilder.build().apply {
                    flashMode = when (flashMode) {
                        1 -> ImageCapture.FLASH_MODE_AUTO
                        2 -> ImageCapture.FLASH_MODE_ON
                        else -> ImageCapture.FLASH_MODE_OFF
                    }
                }

                cameraProvider.unbindAll()
                camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    capture
                )
                imageCapture = capture
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, mainExecutor)
    }

    fun setZoomRatio(ratio: Float) {
        val c = camera ?: return
        val safe = ratio.coerceIn(
            c.cameraInfo.zoomState.value?.minZoomRatio ?: 1f,
            c.cameraInfo.zoomState.value?.maxZoomRatio ?: ratio
        )
        c.cameraControl.setZoomRatio(safe)
    }

    fun setExposureCompensation(normalizedValue: Float) {
        val c = camera ?: return
        val range = c.cameraInfo.exposureState.exposureCompensationRange
        val maxAbs = maxOf(kotlin.math.abs(range.lower), kotlin.math.abs(range.upper))
        val index = (normalizedValue.coerceIn(-1f, 1f) * maxAbs)
            .toInt().coerceIn(range.lower, range.upper)
        c.cameraControl.setExposureCompensationIndex(index)
    }

    fun takePicture(onSaved: (android.net.Uri) -> Unit, onError: (Throwable) -> Unit) {
        val capture = imageCapture
        if (capture == null) {
            onError(IllegalStateException("Kamera belum siap"))
            return
        }

        val name = "GCAM_RENGGA_${System.currentTimeMillis()}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/GCam by Rengga Candhy")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val options = ImageCapture.OutputFileOptions.Builder(
            context.contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values
        ).build()

        capture.takePicture(options, mainExecutor, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                val uri = output.savedUri
                if (uri != null && Build.VERSION.SDK_INT >= 29) {
                    val update = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    context.contentResolver.update(uri, update, null, null)
                }
                if (uri != null) onSaved(uri)
                else onError(IllegalStateException("Foto tersimpan tetapi URI tidak tersedia"))
            }

            override fun onError(exception: ImageCaptureException) {
                onError(exception)
            }
        })
    }

    fun dispose() {
        provider?.unbindAll()
        camera = null
        imageCapture = null
    }
}
