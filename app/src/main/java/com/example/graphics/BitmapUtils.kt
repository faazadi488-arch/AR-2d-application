package com.example.graphics

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.unit.IntSize
import com.example.data.model.PlacedItem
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
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, opts)
      }
    }.getOrNull()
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
   * Removes white/near-white background pixels cleanly via edge flood-fill + soft luminance keying.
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

    // Seed border pixels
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

    // Soft feather pass on edge pixels touching transparent pixels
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

  fun buildTintColorFilter(colorHex: Long): ColorFilter {
    val c = colorHex.toInt()
    val r = Color.red(c) / 255f
    val g = Color.green(c) / 255f
    val b = Color.blue(c) / 255f
    // Blend original shading with chosen hue
    val matrix = ColorMatrix(
      floatArrayOf(
        0.35f + 0.65f * r, 0f, 0f, 0f, 35f * r,
        0f, 0.35f + 0.65f * g, 0f, 0f, 35f * g,
        0f, 0f, 0.35f + 0.65f * b, 0f, 35f * b,
        0f, 0f, 0f, 1f, 0f,
      )
    )
    return ColorMatrixColorFilter(matrix)
  }

  fun compositeScene(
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

    // Draw background respecting ViewportMode + digital zoom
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

    // Draw placed 2D items in z-order
    val baseItemPx = targetW * 0.36f
    val sorted = placedItems.sortedBy { it.zIndex }
    for (item in sorted) {
      val itemBmp = if (item.catalogItem.builtInKey != null) {
        ItemArtworkRenderer.getBuiltInBitmap(
          key = item.catalogItem.builtInKey,
          colorHex = item.colorSwatch.colorHex,
          sizePx = 480,
        )
      } else if (item.catalogItem.customImagePath != null) {
        loadBitmapFromFile(item.catalogItem.customImagePath)
      } else {
        null
      } ?: continue

      val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
      if (item.catalogItem.isCustom && !item.colorSwatch.isNatural) {
        itemPaint.colorFilter = PorterDuffColorFilter(item.colorSwatch.colorHex.toInt(), PorterDuff.Mode.MULTIPLY)
      }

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
