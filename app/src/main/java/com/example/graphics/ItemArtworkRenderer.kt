package com.example.graphics

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.LruCache
import androidx.core.graphics.ColorUtils
import com.example.data.model.CatalogItem
import com.example.data.model.ColorSwatch
import com.example.data.model.StudioColors

object ItemArtworkRenderer {

  private val bitmapCache = LruCache<String, Bitmap>(72)

  fun resolveItemBitmap(
    context: Context,
    item: CatalogItem,
    swatch: ColorSwatch,
    sizePx: Int = 480,
  ): Bitmap? {
    val cacheKey = "${item.id}_${swatch.id}_$sizePx"
    bitmapCache.get(cacheKey)?.let { return it }

    val resolved: Bitmap? = when {
      item.photoResId != null -> {
        val rawKey = "raw_res_${item.photoResId}_$sizePx"
        val base = bitmapCache.get(rawKey) ?: run {
          val decoded = BitmapFactory.decodeResource(
            context.resources,
            item.photoResId,
            BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 },
          )
          if (decoded != null) {
            val scaled = if (decoded.width > sizePx || decoded.height > sizePx) {
              Bitmap.createScaledBitmap(decoded, sizePx, sizePx, true)
            } else {
              decoded
            }
            bitmapCache.put(rawKey, scaled)
            scaled
          } else {
            null
          }
        }
        base?.let { BitmapUtils.recolorPhotorealisticBitmap(it, swatch) }
      }

      item.customImagePath != null -> {
        val rawKey = "raw_file_${item.customImagePath}"
        val base = bitmapCache.get(rawKey) ?: BitmapUtils.loadBitmapFromFile(item.customImagePath)?.also {
          bitmapCache.put(rawKey, it)
        }
        base?.let { BitmapUtils.recolorPhotorealisticBitmap(it, swatch) }
      }

      item.builtInKey != null -> {
        val effectiveHex = if (swatch.isNatural) {
          StudioColors.findById(item.defaultColorId).takeUnless { it.isNatural }?.colorHex
            ?: StudioColors.Blue.colorHex
        } else {
          swatch.colorHex
        }
        getFrontVectorBitmap(item.builtInKey, effectiveHex, sizePx)
      }

      else -> null
    }

    if (resolved != null) {
      bitmapCache.put(cacheKey, resolved)
    }
    return resolved
  }

  fun getFrontVectorBitmap(key: String, colorHex: Long, sizePx: Int = 480): Bitmap {
    val cacheKey = "vec_${key}_${colorHex}_$sizePx"
    bitmapCache.get(cacheKey)?.let { return it }

    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawFrontArtwork(canvas, key, colorHex.toInt(), sizePx.toFloat())
    bitmapCache.put(cacheKey, bitmap)
    return bitmap
  }

  private fun shade(color: Int, factor: Float): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color, hsl)
    hsl[2] = (hsl[2] * factor).coerceIn(0.05f, 0.96f)
    return ColorUtils.HSLToColor(hsl)
  }

  private fun tintLight(color: Int, amount: Float): Int {
    return ColorUtils.blendARGB(color, Color.WHITE, amount)
  }

  private fun drawFrontArtwork(canvas: Canvas, key: String, baseColor: Int, s: Float) {
    val strokeColor = Color.parseColor("#181624")
    val darkShade = shade(baseColor, 0.68f)
    val lightShade = tintLight(baseColor, 0.34f)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      shader = LinearGradient(0f, s * 0.1f, s, s * 0.9f, lightShade, darkShade, Shader.TileMode.CLAMP)
    }
    val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = darkShade
    }
    val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = lightShade
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      color = strokeColor
      strokeWidth = s * 0.026f
      strokeJoin = Paint.Join.ROUND
      strokeCap = Paint.Cap.ROUND
    }
    val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = strokeColor
    }
    val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = Color.WHITE
    }

    when (key) {
      "dress" -> {
        val dress = Path().apply {
          moveTo(s * 0.35f, s * 0.12f)
          lineTo(s * 0.40f, s * 0.12f)
          lineTo(s * 0.42f, s * 0.24f)
          quadTo(s * 0.50f, s * 0.29f, s * 0.58f, s * 0.24f)
          lineTo(s * 0.60f, s * 0.12f)
          lineTo(s * 0.65f, s * 0.12f)
          lineTo(s * 0.68f, s * 0.40f)
          lineTo(s * 0.85f, s * 0.86f)
          quadTo(s * 0.50f, s * 0.92f, s * 0.15f, s * 0.86f)
          lineTo(s * 0.32f, s * 0.40f)
          close()
        }
        canvas.drawPath(dress, fillPaint)
        canvas.drawRoundRect(RectF(s * 0.31f, s * 0.38f, s * 0.69f, s * 0.44f), s * 0.02f, s * 0.02f, shadePaint)
        canvas.drawPath(dress, strokePaint)
        // Subtle front pleats
        canvas.drawLine(s * 0.42f, s * 0.45f, s * 0.36f, s * 0.87f, strokePaint.apply { alpha = 85 })
        canvas.drawLine(s * 0.58f, s * 0.45f, s * 0.64f, s * 0.87f, strokePaint)
        strokePaint.alpha = 255
      }

      "scarf" -> {
        val tail1 = RectF(s * 0.30f, s * 0.38f, s * 0.48f, s * 0.84f)
        val tail2 = RectF(s * 0.52f, s * 0.40f, s * 0.70f, s * 0.76f)
        val neck = RectF(s * 0.20f, s * 0.22f, s * 0.80f, s * 0.44f)
        canvas.drawRoundRect(tail2, s * 0.04f, s * 0.04f, shadePaint)
        canvas.drawRoundRect(tail2, s * 0.04f, s * 0.04f, strokePaint)
        canvas.drawRoundRect(tail1, s * 0.04f, s * 0.04f, fillPaint)
        canvas.drawRoundRect(tail1, s * 0.04f, s * 0.04f, strokePaint)
        canvas.drawRoundRect(neck, s * 0.10f, s * 0.10f, fillPaint)
        canvas.drawRoundRect(neck, s * 0.10f, s * 0.10f, strokePaint)
      }

      "crown" -> {
        val crown = Path().apply {
          moveTo(s * 0.16f, s * 0.74f)
          lineTo(s * 0.14f, s * 0.32f)
          lineTo(s * 0.35f, s * 0.50f)
          lineTo(s * 0.50f, s * 0.22f)
          lineTo(s * 0.65f, s * 0.50f)
          lineTo(s * 0.86f, s * 0.32f)
          lineTo(s * 0.84f, s * 0.74f)
          close()
        }
        canvas.drawPath(crown, fillPaint)
        canvas.drawRect(s * 0.16f, s * 0.66f, s * 0.84f, s * 0.74f, shadePaint)
        canvas.drawPath(crown, strokePaint)
        canvas.drawCircle(s * 0.14f, s * 0.30f, s * 0.045f, highlightPaint)
        canvas.drawCircle(s * 0.50f, s * 0.20f, s * 0.055f, highlightPaint)
        canvas.drawCircle(s * 0.86f, s * 0.30f, s * 0.045f, highlightPaint)
        canvas.drawCircle(s * 0.50f, s * 0.54f, s * 0.05f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444") })
      }

      "watch" -> {
        val strap = RectF(s * 0.38f, s * 0.10f, s * 0.62f, s * 0.90f)
        canvas.drawRoundRect(strap, s * 0.06f, s * 0.06f, fillPaint)
        canvas.drawRoundRect(strap, s * 0.06f, s * 0.06f, strokePaint)
        canvas.drawCircle(s * 0.50f, s * 0.50f, s * 0.24f, shadePaint)
        canvas.drawCircle(s * 0.50f, s * 0.50f, s * 0.20f, whitePaint)
        canvas.drawCircle(s * 0.50f, s * 0.50f, s * 0.24f, strokePaint)
        canvas.drawLine(s * 0.50f, s * 0.50f, s * 0.50f, s * 0.36f, strokePaint)
        canvas.drawLine(s * 0.50f, s * 0.50f, s * 0.60f, s * 0.54f, strokePaint)
      }

      "butterfly" -> {
        val topLeft = RectF(s * 0.10f, s * 0.18f, s * 0.48f, s * 0.54f)
        val topRight = RectF(s * 0.52f, s * 0.18f, s * 0.90f, s * 0.54f)
        val botLeft = RectF(s * 0.18f, s * 0.48f, s * 0.48f, s * 0.80f)
        val botRight = RectF(s * 0.52f, s * 0.48f, s * 0.82f, s * 0.80f)
        canvas.drawOval(topLeft, fillPaint)
        canvas.drawOval(topRight, fillPaint)
        canvas.drawOval(botLeft, shadePaint)
        canvas.drawOval(botRight, shadePaint)
        canvas.drawOval(topLeft, strokePaint)
        canvas.drawOval(topRight, strokePaint)
        canvas.drawOval(botLeft, strokePaint)
        canvas.drawOval(botRight, strokePaint)
        canvas.drawCircle(s * 0.28f, s * 0.35f, s * 0.07f, highlightPaint)
        canvas.drawCircle(s * 0.72f, s * 0.35f, s * 0.07f, highlightPaint)
        val body = RectF(s * 0.45f, s * 0.24f, s * 0.55f, s * 0.76f)
        canvas.drawRoundRect(body, s * 0.05f, s * 0.05f, detailPaint)
      }

      "owl" -> {
        val body = RectF(s * 0.22f, s * 0.20f, s * 0.78f, s * 0.84f)
        canvas.drawRoundRect(body, s * 0.26f, s * 0.26f, fillPaint)
        val belly = RectF(s * 0.32f, s * 0.50f, s * 0.68f, s * 0.80f)
        canvas.drawOval(belly, highlightPaint)
        canvas.drawRoundRect(body, s * 0.26f, s * 0.26f, strokePaint)
        canvas.drawCircle(s * 0.38f, s * 0.40f, s * 0.11f, whitePaint)
        canvas.drawCircle(s * 0.62f, s * 0.40f, s * 0.11f, whitePaint)
        canvas.drawCircle(s * 0.38f, s * 0.40f, s * 0.11f, strokePaint)
        canvas.drawCircle(s * 0.62f, s * 0.40f, s * 0.11f, strokePaint)
        canvas.drawCircle(s * 0.39f, s * 0.40f, s * 0.045f, detailPaint)
        canvas.drawCircle(s * 0.61f, s * 0.40f, s * 0.045f, detailPaint)
        val beak = Path().apply {
          moveTo(s * 0.45f, s * 0.47f); lineTo(s * 0.55f, s * 0.47f); lineTo(s * 0.50f, s * 0.56f); close()
        }
        canvas.drawPath(beak, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") })
      }

      "lamp" -> {
        val shade = Path().apply {
          moveTo(s * 0.30f, s * 0.16f)
          lineTo(s * 0.70f, s * 0.16f)
          lineTo(s * 0.82f, s * 0.48f)
          lineTo(s * 0.18f, s * 0.48f)
          close()
        }
        canvas.drawPath(shade, fillPaint)
        canvas.drawPath(shade, strokePaint)
        canvas.drawLine(s * 0.50f, s * 0.48f, s * 0.50f, s * 0.78f, strokePaint)
        val base = RectF(s * 0.32f, s * 0.76f, s * 0.68f, s * 0.86f)
        canvas.drawRoundRect(base, s * 0.04f, s * 0.04f, shadePaint)
        canvas.drawRoundRect(base, s * 0.04f, s * 0.04f, strokePaint)
      }

      "sofa" -> {
        val back = RectF(s * 0.14f, s * 0.28f, s * 0.86f, s * 0.62f)
        val seat = RectF(s * 0.12f, s * 0.50f, s * 0.88f, s * 0.74f)
        val leftArm = RectF(s * 0.08f, s * 0.42f, s * 0.22f, s * 0.74f)
        val rightArm = RectF(s * 0.78f, s * 0.42f, s * 0.92f, s * 0.74f)
        canvas.drawRoundRect(back, s * 0.10f, s * 0.10f, fillPaint)
        canvas.drawRoundRect(back, s * 0.10f, s * 0.10f, strokePaint)
        canvas.drawRoundRect(seat, s * 0.06f, s * 0.06f, highlightPaint)
        canvas.drawRoundRect(seat, s * 0.06f, s * 0.06f, strokePaint)
        canvas.drawRoundRect(leftArm, s * 0.06f, s * 0.06f, shadePaint)
        canvas.drawRoundRect(rightArm, s * 0.06f, s * 0.06f, shadePaint)
        canvas.drawRoundRect(leftArm, s * 0.06f, s * 0.06f, strokePaint)
        canvas.drawRoundRect(rightArm, s * 0.06f, s * 0.06f, strokePaint)
        canvas.drawLine(s * 0.20f, s * 0.74f, s * 0.20f, s * 0.84f, strokePaint)
        canvas.drawLine(s * 0.80f, s * 0.74f, s * 0.80f, s * 0.84f, strokePaint)
      }

      else -> {
        canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.34f, fillPaint)
        canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.34f, strokePaint)
      }
    }
  }
}
