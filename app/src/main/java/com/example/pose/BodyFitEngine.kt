package com.example.pose

import android.graphics.Bitmap
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.compose.ui.unit.IntSize
import com.example.data.model.BodyAnchor
import com.example.data.model.CatalogItem
import com.example.data.model.DetectedBodyPose
import com.example.data.model.NormPoint
import com.example.data.model.ViewportMode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseDetector
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.suspendCancellableCoroutine

data class BodyFitTransform(
  val normX: Float,
  val normY: Float,
  val scale: Float,
  val rotationDeg: Float,
)

private data class StagePt(val x: Float, val y: Float)

object BodyFitEngine {

  const val BASE_ITEM_WIDTH_FRACTION = 0.38f

  private const val MIN_LIKELIHOOD = 0.40f
  private const val MIN_LOWER_LIKELIHOOD = 0.25f

  fun smoothPose(
    previous: DetectedBodyPose?,
    current: DetectedBodyPose,
    alpha: Float = 0.35f,
  ): DetectedBodyPose {
    if (previous == null) return current
    val a = alpha.coerceIn(0.05f, 1.0f)
    fun blend(old: NormPoint?, next: NormPoint?): NormPoint? {
      if (next == null) return old
      if (old == null || next.inFrameLikelihood < MIN_LOWER_LIKELIHOOD) return next
      if (old.inFrameLikelihood < MIN_LOWER_LIKELIHOOD) return next
      return NormPoint(
        x = old.x + (next.x - old.x) * a,
        y = old.y + (next.y - old.y) * a,
        inFrameLikelihood = old.inFrameLikelihood + (next.inFrameLikelihood - old.inFrameLikelihood) * a,
      )
    }
    return DetectedBodyPose(
      nose = blend(previous.nose, current.nose),
      leftEye = blend(previous.leftEye, current.leftEye),
      rightEye = blend(previous.rightEye, current.rightEye),
      leftEar = blend(previous.leftEar, current.leftEar),
      rightEar = blend(previous.rightEar, current.rightEar),
      leftMouth = blend(previous.leftMouth, current.leftMouth),
      rightMouth = blend(previous.rightMouth, current.rightMouth),
      leftShoulder = blend(previous.leftShoulder, current.leftShoulder),
      rightShoulder = blend(previous.rightShoulder, current.rightShoulder),
      leftHip = blend(previous.leftHip, current.leftHip),
      rightHip = blend(previous.rightHip, current.rightHip),
      leftKnee = blend(previous.leftKnee, current.leftKnee),
      rightKnee = blend(previous.rightKnee, current.rightKnee),
      leftAnkle = blend(previous.leftAnkle, current.leftAnkle),
      rightAnkle = blend(previous.rightAnkle, current.rightAnkle),
      leftFootIndex = blend(previous.leftFootIndex, current.leftFootIndex),
      rightFootIndex = blend(previous.rightFootIndex, current.rightFootIndex),
    )
  }

  fun computeFitTransform(
    item: CatalogItem,
    pose: DetectedBodyPose,
    stageSize: IntSize,
    viewportMode: ViewportMode,
    digitalZoomScale: Float,
    sourceWidth: Int,
    sourceHeight: Int,
    mirrorX: Boolean,
  ): BodyFitTransform? {
    val anchor = item.effectiveBodyAnchor
    if (anchor == BodyAnchor.NONE) return null
    val stageW = stageSize.width.toFloat()
    val stageH = stageSize.height.toFloat()
    if (stageW <= 1f || stageH <= 1f) return null

    val srcW = sourceWidth.coerceAtLeast(1).toFloat()
    val srcH = sourceHeight.coerceAtLeast(1).toFloat()
    val fitScale = when (viewportMode) {
      ViewportMode.FILL -> max(stageW / srcW, stageH / srcH)
      ViewportMode.WIDE_FIT -> min(stageW / srcW, stageH / srcH)
    }
    val zoom = digitalZoomScale.coerceIn(0.5f, 3.0f)
    val basePx = stageW * BASE_ITEM_WIDTH_FRACTION

    val visibleW = item.visibleWidthRatio.coerceIn(0.25f, 1.0f)
    val visibleH = item.visibleHeightRatio.coerceIn(0.25f, 1.0f)

    fun mapPt(pt: NormPoint?, minConfidence: Float = MIN_LIKELIHOOD): StagePt? {
      if (pt == null || pt.inFrameLikelihood < minConfidence) return null
      val nx = if (mirrorX) 1f - pt.x else pt.x
      val ny = pt.y
      val px = stageW * 0.5f + (nx - 0.5f) * srcW * fitScale * zoom
      val py = stageH * 0.5f + (ny - 0.5f) * srcH * fitScale * zoom
      return StagePt(px, py)
    }

    fun dist(a: StagePt, b: StagePt): Float = hypot(b.x - a.x, b.y - a.y)

    fun mid(a: StagePt, b: StagePt): StagePt = StagePt((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f)

    fun lerp(a: StagePt, b: StagePt, t: Float): StagePt = StagePt(
      a.x + (b.x - a.x) * t,
      a.y + (b.y - a.y) * t,
    )

    // Orient left-to-right on screen so tilt angle always stays in [-90, 90] and never flips upside down.
    fun screenTiltDeg(a: StagePt, b: StagePt, maxAbsDeg: Float = 45f): Float {
      val left = if (a.x <= b.x) a else b
      val right = if (a.x <= b.x) b else a
      val deg = (atan2(right.y - left.y, right.x - left.x) * 180.0 / PI).toFloat()
      return deg.coerceIn(-maxAbsDeg, maxAbsDeg)
    }

    fun screenUpVector(a: StagePt, b: StagePt): StagePt {
      val left = if (a.x <= b.x) a else b
      val right = if (a.x <= b.x) b else a
      val dx = right.x - left.x
      val dy = right.y - left.y
      val len = hypot(dx, dy).coerceAtLeast(1e-4f)
      // Perpendicular pointing upward on screen (negative y in Android screen coords)
      return StagePt(dy / len, -dx / len)
    }

    fun finalize(center: StagePt, targetScale: Float, rotationDeg: Float): BodyFitTransform {
      val normX = ((center.x - stageW * 0.5f) / stageW).coerceIn(-0.48f, 0.48f)
      val normY = ((center.y - stageH * 0.5f) / stageH).coerceIn(-0.48f, 0.48f)
      return BodyFitTransform(
        normX = normX,
        normY = normY,
        scale = targetScale.coerceIn(0.28f, 3.4f),
        rotationDeg = rotationDeg,
      )
    }

    val lShoulder = mapPt(pose.leftShoulder)
    val rShoulder = mapPt(pose.rightShoulder)
    val lHip = mapPt(pose.leftHip)
    val rHip = mapPt(pose.rightHip)
    val lKnee = mapPt(pose.leftKnee, MIN_LOWER_LIKELIHOOD)
    val rKnee = mapPt(pose.rightKnee, MIN_LOWER_LIKELIHOOD)
    val lAnkle = mapPt(pose.leftAnkle, MIN_LOWER_LIKELIHOOD)
    val rAnkle = mapPt(pose.rightAnkle, MIN_LOWER_LIKELIHOOD)
    val lFoot = mapPt(pose.leftFootIndex, MIN_LOWER_LIKELIHOOD)
    val rFoot = mapPt(pose.rightFootIndex, MIN_LOWER_LIKELIHOOD)
    val lEye = mapPt(pose.leftEye)
    val rEye = mapPt(pose.rightEye)
    val lEar = mapPt(pose.leftEar)
    val rEar = mapPt(pose.rightEar)
    val lMouth = mapPt(pose.leftMouth)
    val rMouth = mapPt(pose.rightMouth)
    val nose = mapPt(pose.nose)

    val shoulderCenter = if (lShoulder != null && rShoulder != null) mid(lShoulder, rShoulder) else null
    val shoulderDist = if (lShoulder != null && rShoulder != null) dist(lShoulder, rShoulder).coerceAtLeast(18f) else null
    val hipCenter = if (lHip != null && rHip != null) mid(lHip, rHip) else null
    val hipDist = if (lHip != null && rHip != null) dist(lHip, rHip).coerceAtLeast(14f) else null

    val kneeCenter = when {
      lKnee != null && rKnee != null -> mid(lKnee, rKnee)
      lKnee != null -> lKnee
      rKnee != null -> rKnee
      else -> null
    }
    val ankleCenter = when {
      lAnkle != null && rAnkle != null -> mid(lAnkle, rAnkle)
      lAnkle != null -> lAnkle
      rAnkle != null -> rAnkle
      else -> null
    }

    val isBackpack = item.name.contains("backpack", ignoreCase = true) || item.name.contains("bag", ignoreCase = true)
    val isCrown = item.name.contains("crown", ignoreCase = true) || item.name.contains("tiara", ignoreCase = true)
    val isShortsOrSkirt = item.name.contains("short", ignoreCase = true) || item.name.contains("skirt", ignoreCase = true)

    return when (anchor) {
      BodyAnchor.TORSO -> {
        if (lShoulder == null || rShoulder == null || shoulderCenter == null || shoulderDist == null) return null
        val angle = screenTiltDeg(lShoulder, rShoulder, 45f)
        val up = screenUpVector(lShoulder, rShoulder)
        val torsoH = if (hipCenter != null) {
          dist(shoulderCenter, hipCenter).coerceIn(shoulderDist * 0.9f, shoulderDist * 2.4f)
        } else {
          shoulderDist * 1.48f
        }
        val isHoodie = item.name.contains("hoodie", ignoreCase = true)
        val targetVisW = shoulderDist * when {
          isBackpack -> 1.08f
          isHoodie -> 1.48f
          else -> 1.42f
        }
        val targetVisH = torsoH * when {
          isBackpack -> 1.05f
          isHoodie -> 1.32f
          else -> 1.24f
        }
        val scaleW = targetVisW / (basePx * visibleW)
        val scaleH = targetVisH / (basePx * visibleH)
        val targetScale = max(scaleW, scaleH * 0.92f)
        val tCenter = when {
          isBackpack -> 0.42f
          isHoodie -> 0.41f
          else -> 0.45f
        }
        val center = if (hipCenter != null) {
          lerp(shoulderCenter, hipCenter, tCenter)
        } else {
          StagePt(
            shoulderCenter.x - up.x * torsoH * tCenter,
            shoulderCenter.y - up.y * torsoH * tCenter,
          )
        }
        finalize(center, targetScale, angle)
      }

      BodyAnchor.DRESS -> {
        if (lShoulder == null || rShoulder == null || shoulderCenter == null || shoulderDist == null) return null
        val angle = screenTiltDeg(lShoulder, rShoulder, 40f)
        val up = screenUpVector(lShoulder, rShoulder)
        val torsoH = if (hipCenter != null) {
          dist(shoulderCenter, hipCenter).coerceIn(shoulderDist * 0.9f, shoulderDist * 2.3f)
        } else {
          shoulderDist * 1.45f
        }
        val dressH = if (kneeCenter != null) {
          dist(shoulderCenter, kneeCenter).coerceIn(torsoH * 1.4f, torsoH * 2.8f) * 1.12f
        } else {
          torsoH * 2.15f
        }
        val targetVisW = shoulderDist * 1.56f
        val scaleW = targetVisW / (basePx * visibleW)
        val scaleH = dressH / (basePx * visibleH)
        val center = StagePt(
          shoulderCenter.x - up.x * dressH * 0.46f,
          shoulderCenter.y - up.y * dressH * 0.46f,
        )
        finalize(center, max(scaleW, scaleH), angle)
      }

      BodyAnchor.NECK -> {
        if (lShoulder == null || rShoulder == null || shoulderCenter == null || shoulderDist == null) return null
        val angle = screenTiltDeg(lShoulder, rShoulder, 45f)
        val up = screenUpVector(lShoulder, rShoulder)
        val mouthCenter = if (lMouth != null && rMouth != null) mid(lMouth, rMouth) else null
        // Shift slightly downward so the circular scarf loop hugs the neck and fringed ends drape over the chest
        val neckLine = if (mouthCenter != null) {
          lerp(shoulderCenter, mouthCenter, 0.22f)
        } else {
          StagePt(
            shoulderCenter.x + up.x * shoulderDist * 0.12f,
            shoulderCenter.y + up.y * shoulderDist * 0.12f,
          )
        }
        val targetVisW = shoulderDist * 0.72f
        val scarfScale = targetVisW / (basePx * visibleW)
        val scarfVisH = scarfScale * basePx * visibleH
        val center = StagePt(
          neckLine.x - up.x * scarfVisH * 0.24f,
          neckLine.y - up.y * scarfVisH * 0.24f,
        )
        finalize(center, scarfScale, angle)
      }

      BodyAnchor.LEGS -> {
        if (lHip == null || rHip == null || hipCenter == null || hipDist == null) return null
        val angle = screenTiltDeg(lHip, rHip, 35f)
        val up = screenUpVector(lHip, rHip)
        val estimatedLegH = when {
          ankleCenter != null -> dist(hipCenter, ankleCenter).coerceIn(hipDist * 1.4f, hipDist * 4.5f)
          kneeCenter != null -> dist(hipCenter, kneeCenter).coerceIn(hipDist * 0.9f, hipDist * 2.4f) * 1.92f
          shoulderCenter != null -> dist(shoulderCenter, hipCenter) * 1.65f
          else -> hipDist * 2.85f
        }
        val waistOffset = estimatedLegH * 0.08f
        val waistCenter = StagePt(hipCenter.x + up.x * waistOffset, hipCenter.y + up.y * waistOffset)
        val targetVisH = if (isShortsOrSkirt) estimatedLegH * 0.56f else estimatedLegH * 1.12f
        val targetVisW = hipDist * 1.55f
        val scaleW = targetVisW / (basePx * visibleW)
        val scaleH = targetVisH / (basePx * visibleH)
        val center = StagePt(
          waistCenter.x - up.x * targetVisH * 0.48f,
          waistCenter.y - up.y * targetVisH * 0.48f,
        )
        finalize(center, max(scaleW, scaleH), angle)
      }

      BodyAnchor.FEET -> {
        val leftShoe = lFoot ?: lAnkle
        val rightShoe = rFoot ?: rAnkle
        val center = when {
          leftShoe != null && rightShoe != null -> mid(leftShoe, rightShoe)
          leftShoe != null -> leftShoe
          rightShoe != null -> rightShoe
          else -> return null
        }
        val angle = if (leftShoe != null && rightShoe != null) {
          screenTiltDeg(leftShoe, rightShoe, 30f)
        } else {
          0f
        }
        val span = when {
          leftShoe != null && rightShoe != null -> max(dist(leftShoe, rightShoe) * 1.65f, (hipDist ?: 0f) * 1.1f)
          hipDist != null -> hipDist * 1.05f
          shoulderDist != null -> shoulderDist * 0.72f
          else -> basePx * 0.75f
        }.coerceAtLeast(36f)
        finalize(center, span / (basePx * visibleW), angle)
      }

      BodyAnchor.EYES -> {
        val refA = lEye ?: lEar ?: return null
        val refB = rEye ?: rEar ?: return null
        val center = mid(refA, refB)
        val angle = screenTiltDeg(refA, refB, 45f)
        val targetVisW = when {
          lEar != null && rEar != null -> dist(lEar, rEar) * 0.96f
          lEye != null && rEye != null -> dist(lEye, rEye) * 2.55f
          else -> dist(refA, refB) * 1.15f
        }.coerceAtLeast(24f)
        finalize(center, targetVisW / (basePx * visibleW), angle)
      }

      BodyAnchor.EARS -> {
        val refA = lEar ?: lEye ?: return null
        val refB = rEar ?: rEye ?: return null
        val baseCenter = mid(refA, refB)
        val angle = screenTiltDeg(refA, refB, 45f)
        val up = screenUpVector(refA, refB)
        val earSpan = when {
          lEar != null && rEar != null -> dist(lEar, rEar)
          else -> dist(refA, refB) * 2.15f
        }.coerceAtLeast(28f)
        // Shift slightly upward so the headband rests over the top of the head
        val center = StagePt(
          baseCenter.x + up.x * earSpan * 0.24f,
          baseCenter.y + up.y * earSpan * 0.24f,
        )
        val targetVisW = earSpan * 1.28f
        finalize(center, targetVisW / (basePx * visibleW), angle)
      }

      BodyAnchor.HEAD_TOP -> {
        val refA = lEye ?: lEar ?: return null
        val refB = rEye ?: rEar ?: return null
        val baseCenter = mid(refA, refB)
        val angle = screenTiltDeg(refA, refB, 45f)
        val up = screenUpVector(refA, refB)
        val headWidth = when {
          lEar != null && rEar != null -> dist(lEar, rEar) * 1.18f
          lEye != null && rEye != null -> dist(lEye, rEye) * 2.45f
          nose != null -> dist(baseCenter, nose) * 3.1f
          else -> return null
        }.coerceAtLeast(30f)
        val lift = headWidth * if (isCrown) 0.62f else 0.56f
        val center = StagePt(
          baseCenter.x + up.x * lift,
          baseCenter.y + up.y * lift,
        )
        val targetVisW = headWidth * if (isCrown) 1.05f else 1.28f
        finalize(center, targetVisW / (basePx * visibleW), angle)
      }

      BodyAnchor.NONE -> null
    }
  }
}

class BodyPoseDetectorHelper {

  private val isClosed = AtomicBoolean(false)

  private val liveDetector: PoseDetector by lazy {
    val options = PoseDetectorOptions.Builder()
      .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
      .build()
    PoseDetection.getClient(options)
  }

  private val photoDetector: PoseDetector by lazy {
    val options = PoseDetectorOptions.Builder()
      .setDetectorMode(PoseDetectorOptions.SINGLE_IMAGE_MODE)
      .build()
    PoseDetection.getClient(options)
  }

  @OptIn(ExperimentalGetImage::class)
  fun createLiveAnalyzer(
    useFrontCamera: Boolean,
    onPoseResult: (pose: DetectedBodyPose?, uprightWidth: Int, uprightHeight: Int, mirrorX: Boolean) -> Unit,
  ): ImageAnalysis.Analyzer = ImageAnalysis.Analyzer { imageProxy: ImageProxy ->
    if (isClosed.get()) {
      imageProxy.close()
      return@Analyzer
    }
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
      imageProxy.close()
      return@Analyzer
    }
    val rotationDeg = imageProxy.imageInfo.rotationDegrees
    val uprightW = if (rotationDeg == 90 || rotationDeg == 270) imageProxy.height else imageProxy.width
    val uprightH = if (rotationDeg == 90 || rotationDeg == 270) imageProxy.width else imageProxy.height
    val inputImage = InputImage.fromMediaImage(mediaImage, rotationDeg)

    runCatching {
      liveDetector.process(inputImage)
        .addOnSuccessListener { pose ->
          if (!isClosed.get()) {
            val mapped = pose.toDetectedBodyPose(uprightW, uprightH)
            onPoseResult(mapped.takeIf { it.hasAnyPerson }, uprightW, uprightH, useFrontCamera)
          }
        }
        .addOnCompleteListener {
          imageProxy.close()
        }
    }.onFailure {
      imageProxy.close()
    }
  }

  suspend fun detectPoseInBitmap(bitmap: Bitmap): DetectedBodyPose? =
    suspendCancellableCoroutine { cont ->
      if (isClosed.get() || bitmap.isRecycled) {
        cont.resume(null)
        return@suspendCancellableCoroutine
      }
      val inputImage = InputImage.fromBitmap(bitmap, 0)
      runCatching {
        photoDetector.process(inputImage)
          .addOnSuccessListener { pose ->
            if (cont.isActive) {
              val mapped = pose.toDetectedBodyPose(bitmap.width, bitmap.height)
              cont.resume(mapped.takeIf { it.hasAnyPerson })
            }
          }
          .addOnFailureListener {
            if (cont.isActive) cont.resume(null)
          }
      }.onFailure {
        if (cont.isActive) cont.resume(null)
      }
    }

  fun close() {
    if (isClosed.compareAndSet(false, true)) {
      runCatching { liveDetector.close() }
      runCatching { photoDetector.close() }
    }
  }

  private fun Pose.toDetectedBodyPose(width: Int, height: Int): DetectedBodyPose {
    val w = width.coerceAtLeast(1).toFloat()
    val h = height.coerceAtLeast(1).toFloat()
    fun pt(type: Int): NormPoint? {
      val lm: PoseLandmark = getPoseLandmark(type) ?: return null
      return NormPoint(
        x = lm.position.x / w,
        y = lm.position.y / h,
        inFrameLikelihood = lm.inFrameLikelihood,
      )
    }
    return DetectedBodyPose(
      nose = pt(PoseLandmark.NOSE),
      leftEye = pt(PoseLandmark.LEFT_EYE),
      rightEye = pt(PoseLandmark.RIGHT_EYE),
      leftEar = pt(PoseLandmark.LEFT_EAR),
      rightEar = pt(PoseLandmark.RIGHT_EAR),
      leftMouth = pt(PoseLandmark.LEFT_MOUTH),
      rightMouth = pt(PoseLandmark.RIGHT_MOUTH),
      leftShoulder = pt(PoseLandmark.LEFT_SHOULDER),
      rightShoulder = pt(PoseLandmark.RIGHT_SHOULDER),
      leftHip = pt(PoseLandmark.LEFT_HIP),
      rightHip = pt(PoseLandmark.RIGHT_HIP),
      leftKnee = pt(PoseLandmark.LEFT_KNEE),
      rightKnee = pt(PoseLandmark.RIGHT_KNEE),
      leftAnkle = pt(PoseLandmark.LEFT_ANKLE),
      rightAnkle = pt(PoseLandmark.RIGHT_ANKLE),
      leftFootIndex = pt(PoseLandmark.LEFT_FOOT_INDEX),
      rightFootIndex = pt(PoseLandmark.RIGHT_FOOT_INDEX),
    )
  }
}
