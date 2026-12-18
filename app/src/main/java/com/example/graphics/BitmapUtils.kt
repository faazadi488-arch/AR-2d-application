package com.example.graphics

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.ColorUtils
import com.example.data.model.ColorSwatch
import com.example.data.model.PlacedItem
import com.example.data.model.StudioColors
import com.example.data.model.ViewportMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

object BitmapUtils {

  fun loadSampledBitmap(context: Context, uri: Uri, maxDimension: Int = 1080): Bitmap? {
    return runCatching {
      val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, optsBounds)
      }
      var sampleSize = 1
      val largest = max(optsBounds.outWidth, optsBounds.outHeight)
      while (largest / sampleSize > maxDimension) {
        sampleSize *= 2
      }
      val opts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, opts)
      } ?: return@runCatching null

      val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
        ExifInterface(stream).getAttributeInt(
          ExifInterface.TAG_ORIENTATION,
          ExifInterface.ORIENTATION_NORMAL,
        )
      } ?: ExifInterface.ORIENTATION_NORMAL

      applyExifOrientation(decoded, orientation)
    }.getOrNull()
  }

  private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
      else -> return bitmap
    }
    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    if (rotated !== bitmap) bitmap.recycle()
    return rotated
  }

  fun loadBitmapFromFile(path: String): Bitmap? {
    return runCatching {
      BitmapFactory.decodeFile(
        path,
        BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 },
      )
    }.getOrNull()
  }

  /**
   * Luminance-preserving recoloring for realistic photos so fabric folds, seams, and highlights stay natural.
   */
  fun recolorPhotorealisticBitmap(source: Bitmap, swatch: ColorSwatch): Bitmap {
    if (swatch.isNatural) return source
    val width = source.width
    val height = source.height
    val pixels = IntArray(width * height)
    source.getPixels(pixels, 0, width, 0, 0, width, height)

    val targetColor = swatch.colorHex.toInt()
    val targetHsl = FloatArray(3)
    ColorUtils.colorToHSL(targetColor, targetHsl)
    val srcHsl = FloatArray(3)

    val isBlack = swatch.id == StudioColors.Black.id
    val isWhite = swatch.id == StudioColors.White.id

    for (i in pixels.indices) {
      val px = pixels[i]
      val a = Color.alpha(px)
      if (a == 0) continue

      ColorUtils.colorToHSL(px, srcHsl)
      val srcL = srcHsl[2]

      when {
        isBlack -> {
          srcHsl[0] = targetHsl[0]
          srcHsl[1] = 0.14f
          srcHsl[2] = (srcL * 0.36f).coerceIn(0.05f, 0.34f)
        }
        isWhite -> {
          srcHsl[1] = (srcHsl[1] * 0.10f).coerceAtMost(0.08f)
          srcHsl[2] = (0.58f + srcL * 0.38f).coerceIn(0.55f, 0.97f)
        }
        else -> {
          srcHsl[0] = targetHsl[0]
          srcHsl[1] = (targetHsl[1] * 0.85f).coerceIn(0.45f, 0.95f)
          srcHsl[2] = (srcL * 0.62f + targetHsl[2] * 0.38f).coerceIn(0.14f, 0.88f)
        }
      }
      val rgb = ColorUtils.HSLToColor(srcHsl)
      pixels[i] = Color.argb(a, Color.red(rgb), Color.green(rgb), Color.blue(rgb))
    }

    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
  }

  /**
   * Removes white/near-white background pixels cleanly via edge flood-fill + soft luminance feathering.
   */
  fun removeWhiteBackground(source: Bitmap, threshold: Int = 225): Bitmap {
    val width = source.width
    val height = source.height
    val pixels = IntArray(width * height)
    source.getPixels(pixels, 0, width, 0, 0, width, height)

    val visited = BooleanArray(width * height)
    val queue = IntArray(width * height)
    var head = 0
    var tail = 0

    fun isLightNeutral(pixel: Int): Boolean {
      val a = Color.alpha(pixel)
      if (a < 20) return true
      val r = Color.red(pixel)
      val g = Color.green(pixel)
      val b = Color.blue(pixel)
      val minC = min(r, min(g, b))
      val maxC = max(r, max(g, b))
      val saturationSpread = maxC - minC
      return minC >= threshold && saturationSpread <= 35
    }

    for (x in 0 until width) {
      val topIdx = x
      if (!visited[topIdx] && isLightNeutral(pixels[topIdx])) {
        visited[topIdx] = true
        queue[tail++] = topIdx
      }
      val botIdx = (height - 1) * width + x
      if (!visited[botIdx] && isLightNeutral(pixels[botIdx])) {
        visited[botIdx] = true
        queue[tail++] = botIdx
      }
    }
    for (y in 0 until height) {
      val leftIdx = y * width
      if (!visited[leftIdx] && isLightNeutral(pixels[leftIdx])) {
        visited[leftIdx] = true
        queue[tail++] = leftIdx
      }
      val rightIdx = y * width + (width - 1)
      if (!visited[rightIdx] && isLightNeutral(pixels[rightIdx])) {
        visited[rightIdx] = true
        queue[tail++] = rightIdx
      }
    }

    while (head < tail) {
      val idx = queue[head++]
      pixels[idx] = Color.TRANSPARENT
      val x = idx % width
      val y = idx / width

      if (x > 0) {
        val n = idx - 1
        if (!visited[n] && isLightNeutral(pixels[n])) {
          visited[n] = true
          queue[tail++] = n
        }
      }
      if (x < width - 1) {
        val n = idx + 1
        if (!visited[n] && isLightNeutral(pixels[n])) {
          visited[n] = true
          queue[tail++] = n
        }
      }
      if (y > 0) {
        val n = idx - width
        if (!visited[n] && isLightNeutral(pixels[n])) {
          visited[n] = true
          queue[tail++] = n
        }
      }
      if (y < height - 1) {
        val n = idx + width
        if (!visited[n] && isLightNeutral(pixels[n])) {
          visited[n] = true
          queue[tail++] = n
        }
      }
    }

    for (y in 1 until height - 1) {
      for (x in 1 until width - 1) {
        val idx = y * width + x
        val px = pixels[idx]
        if (Color.alpha(px) > 0) {
          val touchesTransparent =
            pixels[idx - 1] == 0 || pixels[idx + 1] == 0 || pixels[idx - width] == 0 || pixels[idx + width] == 0
          if (touchesTransparent) {
            val r = Color.red(px)
            val g = Color.green(px)
            val b = Color.blue(px)
            val luma = (r + g + b) / 3
            if (luma > threshold - 25) {
              pixels[idx] = Color.argb(110, r, g, b)
            }
          }
        }
      }
    }

    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
  }

  fun savePngToAppFiles(context: Context, bitmap: Bitmap, subdir: String, filename: String): String {
    val dir = File(context.filesDir, subdir).apply { mkdirs() }
    val outFile = File(dir, filename)
    FileOutputStream(outFile).use { fos ->
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
    }
    return outFile.absolutePath
  }

  fun exportPngToMediaStore(context: Context, sourceFilePath: String, displayName: String): Result<Uri> {
    return runCatching {
      val srcFile = File(sourceFilePath)
      require(srcFile.exists()) { "Image file not found" }
      val resolver = context.contentResolver
      val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AR 2D Studio")
          put(MediaStore.Images.Media.IS_PENDING, 1)
        }
      }
      val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: error("Unable to create MediaStore entry")
      resolver.openOutputStream(uri)?.use { out ->
        srcFile.inputStream().use { input -> input.copyTo(out) }
      } ?: error("Unable to open MediaStore output stream")

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
      }
      uri
    }
  }

  fun compositeScene(
    context: Context,
    background: Bitmap,
    stageSize: IntSize,
    viewportMode: ViewportMode,
    digitalZoomScale: Float,
    placedItems: List<PlacedItem>,
  ): Bitmap {
    val targetW = max(stageSize.width, 720).coerceAtMost(1440)
    val aspect = if (stageSize.width > 0 && stageSize.height > 0) {
      stageSize.height.toFloat() / stageSize.width.toFloat()
    } else {
      16f / 9f
    }
    val targetH = (targetW * aspect).toInt().coerceAtLeast(960)

    val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(Color.parseColor("#12111A"))

    val bgW = background.width.toFloat()
    val bgH = background.height.toFloat()
    val baseScale = when (viewportMode) {
      ViewportMode.FILL -> max(targetW / bgW, targetH / bgH)
      ViewportMode.WIDE_FIT -> min(targetW / bgW, targetH / bgH)
    }
    val totalBgScale = baseScale * digitalZoomScale
    val matrix = Matrix().apply {
      postTranslate(-bgW / 2f, -bgH / 2f)
      postScale(totalBgScale, totalBgScale)
      postTranslate(targetW / 2f, targetH / 2f)
    }
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(background, matrix, bgPaint)

    val baseItemPx = targetW * 0.38f
    val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val sorted = placedItems.sortedBy { it.zIndex }
    for (item in sorted) {
      val itemBmp = ItemArtworkRenderer.resolveItemBitmap(
        context = context,
        item = item.catalogItem,
        swatch = item.colorSwatch,
        sizePx = 480,
      ) ?: continue

      val centerX = targetW / 2f + item.normX * targetW
      val centerY = targetH / 2f + item.normY * targetH
      val scaleFactor = (baseItemPx * item.scale) / max(itemBmp.width, itemBmp.height).toFloat()

      canvas.save()
      canvas.translate(centerX, centerY)
      canvas.rotate(item.rotationDeg)
      canvas.scale(if (item.isFlippedH) -scaleFactor else scaleFactor, scaleFactor)
      canvas.drawBitmap(itemBmp, -itemBmp.width / 2f, -itemBmp.height / 2f, itemPaint)
      canvas.restore()
    }

    return out
  }
}
