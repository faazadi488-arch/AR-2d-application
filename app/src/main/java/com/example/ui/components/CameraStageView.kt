package com.example.ui.components

import android.graphics.Bitmap
import android.view.ViewGroup
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.DetectedBodyPose
import com.example.data.model.StageBackgroundMode
import com.example.data.model.ViewportMode
import com.example.pose.BodyPoseDetectorHelper
import java.util.concurrent.Executors

@Composable
fun CameraStageBackground(
  mode: StageBackgroundMode,
  hasCameraPermission: Boolean,
  useFrontCamera: Boolean,
  zoomRatio: Float,
  viewportMode: ViewportMode,
  defaultBackgroundResId: Int,
  customBackgroundBitmap: Bitmap?,
  autoFitEnabled: Boolean = false,
  onPoseDetected: (pose: DetectedBodyPose?, uprightWidth: Int, uprightHeight: Int, mirrorX: Boolean) -> Unit = { _, _, _, _ -> },
  onHardwareZoomRangeChanged: (Float, Float) -> Unit,
  onPreviewViewReady: (PreviewView?) -> Unit,
  onCameraUnavailable: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val onPoseDetectedState by rememberUpdatedState(onPoseDetected)

  var boundCamera by remember { mutableStateOf<Camera?>(null) }
  var digitalFallbackScale by remember { mutableStateOf(1.0f) }

  if (mode == StageBackgroundMode.CAMERA && hasCameraPermission) {
    val previewView = remember {
      PreviewView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
      }
    }

    LaunchedEffect(previewView) {
      onPreviewViewReady(previewView)
    }

    LaunchedEffect(viewportMode) {
      previewView.scaleType = when (viewportMode) {
        ViewportMode.FILL -> PreviewView.ScaleType.FILL_CENTER
        ViewportMode.WIDE_FIT -> PreviewView.ScaleType.FIT_CENTER
      }
    }

    DisposableEffect(useFrontCamera, autoFitEnabled, lifecycleOwner) {
      val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
      var cameraProvider: ProcessCameraProvider? = null
      val analysisExecutor = if (autoFitEnabled) Executors.newSingleThreadExecutor() else null
      val poseHelper = if (autoFitEnabled) BodyPoseDetectorHelper() else null
      val mainExecutor = ContextCompat.getMainExecutor(context)

      val listener = Runnable {
        runCatching {
          val provider = cameraProviderFuture.get()
          cameraProvider = provider
          val selector = if (useFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
          } else {
            CameraSelector.DEFAULT_BACK_CAMERA
          }

          val preview = Preview.Builder().build().also {
            it.surfaceProvider = previewView.surfaceProvider
          }
          provider.unbindAll()

          val camera = if (autoFitEnabled && analysisExecutor != null && poseHelper != null) {
            val imageAnalysis = ImageAnalysis.Builder()
              .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
              .build()
              .also { analysis ->
                analysis.setAnalyzer(
                  analysisExecutor,
                  poseHelper.createLiveAnalyzer(useFrontCamera = useFrontCamera) { pose, w, h, mirror ->
                    mainExecutor.execute {
                      onPoseDetectedState(pose, w, h, mirror)
                    }
                  },
                )
              }
            runCatching {
              provider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
            }.getOrElse {
              provider.unbindAll()
              provider.bindToLifecycle(lifecycleOwner, selector, preview)
            }
          } else {
            provider.bindToLifecycle(lifecycleOwner, selector, preview)
          }
          boundCamera = camera

          val zoomState = camera.cameraInfo.zoomState.value
          if (zoomState != null) {
            onHardwareZoomRangeChanged(zoomState.minZoomRatio, zoomState.maxZoomRatio)
          }
        }.onFailure {
          onCameraUnavailable()
        }
      }

      cameraProviderFuture.addListener(listener, mainExecutor)

      onDispose {
        boundCamera = null
        runCatching { cameraProvider?.unbindAll() }
        poseHelper?.close()
        analysisExecutor?.shutdown()
      }
    }

    LaunchedEffect(zoomRatio, boundCamera) {
      val camera = boundCamera
      if (camera != null) {
        val zoomState = camera.cameraInfo.zoomState.value
        val minHw = zoomState?.minZoomRatio ?: 1.0f
        val maxHw = zoomState?.maxZoomRatio ?: 1.0f
        val clampedHw = zoomRatio.coerceIn(minHw, maxHw)
        camera.cameraControl.setZoomRatio(clampedHw)
        digitalFallbackScale = (zoomRatio / clampedHw).coerceIn(0.5f, 3.0f)
      } else {
        digitalFallbackScale = zoomRatio
      }
    }

    Box(
      modifier = modifier
        .fillMaxSize()
        .background(Color(0xFF12111A))
    ) {
      AndroidView(
        factory = { previewView },
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            scaleX = digitalFallbackScale
            scaleY = digitalFallbackScale
          },
      )
    }
  } else {
    LaunchedEffect(mode, hasCameraPermission) {
      onPreviewViewReady(null)
    }
    val contentScale = when (viewportMode) {
      ViewportMode.FILL -> ContentScale.Crop
      ViewportMode.WIDE_FIT -> ContentScale.Fit
    }
    Box(
      modifier = modifier
        .fillMaxSize()
        .background(Color(0xFF12111A))
    ) {
      if (mode == StageBackgroundMode.CUSTOM_PHOTO && customBackgroundBitmap != null) {
        Image(
          bitmap = customBackgroundBitmap.asImageBitmap(),
          contentDescription = "Uploaded background photo",
          contentScale = contentScale,
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              scaleX = zoomRatio
              scaleY = zoomRatio
            },
        )
      } else {
        Image(
          painter = painterResource(id = defaultBackgroundResId),
          contentDescription = "Default studio background",
          contentScale = contentScale,
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              scaleX = zoomRatio
              scaleY = zoomRatio
            },
        )
      }
    }
  }
}
