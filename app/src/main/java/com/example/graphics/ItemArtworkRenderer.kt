package com.example.graphics

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.LruCache
import androidx.core.graphics.ColorUtils

object ItemArtworkRenderer {

  private val bitmapCache = LruCache<String, Bitmap>(64)

  fun getBuiltInBitmap(key: String, colorHex: Long, sizePx: Int = 480): Bitmap {
    val cacheKey = "${key}_${colorHex}_$sizePx"
    bitmapCache.get(cacheKey)?.let { return it }

    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val baseColor = colorHex.toInt()
    drawArtwork(canvas, key, baseColor, sizePx.toFloat())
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

  private fun drawArtwork(canvas: Canvas, key: String, baseColor: Int, s: Float) {
    val strokeColor = Color.parseColor("#181624")
    val darkShade = shade(baseColor, 0.72f)
    val lightShade = tintLight(baseColor, 0.28f)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = baseColor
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
      strokeWidth = s * 0.032f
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
      "jacket" -> {
        val body = Path().apply {
          moveTo(s * 0.32f, s * 0.16f)
          lineTo(s * 0.12f, s * 0.30f)
          lineTo(s * 0.08f, s * 0.62f)
          lineTo(s * 0.21f, s * 0.65f)
          lineTo(s * 0.24f, s * 0.42f)
          lineTo(s * 0.24f, s * 0.84f)
          lineTo(s * 0.76f, s * 0.84f)
          lineTo(s * 0.76f, s * 0.42f)
          lineTo(s * 0.79f, s * 0.65f)
          lineTo(s * 0.92f, s * 0.62f)
          lineTo(s * 0.88f, s * 0.30f)
          lineTo(s * 0.68f, s * 0.16f)
          quadTo(s * 0.50f, s * 0.26f, s * 0.32f, s * 0.16f)
          close()
        }
        canvas.drawPath(body, fillPaint)
        // Collar lapels
        val collar = Path().apply {
          moveTo(s * 0.32f, s * 0.16f)
          lineTo(s * 0.44f, s * 0.34f)
          lineTo(s * 0.50f, s * 0.26f)
          lineTo(s * 0.56f, s * 0.34f)
          lineTo(s * 0.68f, s * 0.16f)
          quadTo(s * 0.50f, s * 0.24f, s * 0.32f, s * 0.16f)
          close()
        }
        canvas.drawPath(collar, shadePaint)
        // Cuffs and hem
        canvas.drawRect(s * 0.24f, s * 0.76f, s * 0.76f, s * 0.84f, shadePaint)
        canvas.drawPath(body, strokePaint)
        canvas.drawLine(s * 0.50f, s * 0.26f, s * 0.50f, s * 0.84f, strokePaint)
        // Pockets
        canvas.drawRoundRect(RectF(s * 0.29f, s * 0.56f, s * 0.43f, s * 0.68f), s * 0.02f, s * 0.02f, shadePaint)
        canvas.drawRoundRect(RectF(s * 0.57f, s * 0.56f, s * 0.71f, s * 0.68f), s * 0.02f, s * 0.02f, shadePaint)
      }

      "tshirt" -> {
        val shirt = Path().apply {
          moveTo(s * 0.34f, s * 0.18f)
          lineTo(s * 0.12f, s * 0.28f)
          lineTo(s * 0.08f, s * 0.48f)
          lineTo(s * 0.23f, s * 0.52f)
          lineTo(s * 0.25f, s * 0.39f)
          lineTo(s * 0.25f, s * 0.84f)
          lineTo(s * 0.75f, s * 0.84f)
          lineTo(s * 0.75f, s * 0.39f)
          lineTo(s * 0.77f, s * 0.52f)
          lineTo(s * 0.92f, s * 0.48f)
          lineTo(s * 0.88f, s * 0.28f)
          lineTo(s * 0.66f, s * 0.18f)
          quadTo(s * 0.50f, s * 0.30f, s * 0.34f, s * 0.18f)
          close()
        }
        canvas.drawPath(shirt, fillPaint)
        // Chest stripe accent
        canvas.drawRoundRect(RectF(s * 0.26f, s * 0.44f, s * 0.74f, s * 0.53f), s * 0.02f, s * 0.02f, highlightPaint)
        canvas.drawPath(shirt, strokePaint)
        // Neck rib
        val neck = Path().apply {
          moveTo(s * 0.34f, s * 0.18f)
          quadTo(s * 0.50f, s * 0.33f, s * 0.66f, s * 0.18f)
        }
        canvas.drawPath(neck, strokePaint)
      }

      "jeans" -> {
        val pants = Path().apply {
          moveTo(s * 0.26f, s * 0.14f)
          lineTo(s * 0.74f, s * 0.14f)
          lineTo(s * 0.78f, s * 0.86f)
          lineTo(s * 0.56f, s * 0.86f)
          lineTo(s * 0.50f, s * 0.46f)
          lineTo(s * 0.44f, s * 0.86f)
          lineTo(s * 0.22f, s * 0.86f)
          close()
        }
        canvas.drawPath(pants, fillPaint)
        canvas.drawRect(s * 0.26f, s * 0.14f, s * 0.74f, s * 0.22f, shadePaint)
        canvas.drawPath(pants, strokePaint)
        canvas.drawLine(s * 0.26f, s * 0.22f, s * 0.74f, s * 0.22f, strokePaint)
        canvas.drawCircle(s * 0.50f, s * 0.18f, s * 0.022f, highlightPaint)
      }

      "dress" -> {
        val dress = Path().apply {
          moveTo(s * 0.35f, s * 0.14f)
          lineTo(s * 0.40f, s * 0.14f)
          lineTo(s * 0.42f, s * 0.25f)
          quadTo(s * 0.50f, s * 0.30f, s * 0.58f, s * 0.25f)
          lineTo(s * 0.60f, s * 0.14f)
          lineTo(s * 0.65f, s * 0.14f)
          lineTo(s * 0.67f, s * 0.40f)
          lineTo(s * 0.84f, s * 0.84f)
          quadTo(s * 0.50f, s * 0.90f, s * 0.16f, s * 0.84f)
          lineTo(s * 0.33f, s * 0.40f)
          close()
        }
        canvas.drawPath(dress, fillPaint)
        canvas.drawRoundRect(RectF(s * 0.32f, s * 0.38f, s * 0.68f, s * 0.44f), s * 0.02f, s * 0.02f, shadePaint)
        canvas.drawPath(dress, strokePaint)
      }

      "sneakers" -> {
        // Classic side-profile sneaker
        val upper = Path().apply {
          moveTo(s * 0.16f, s * 0.42f)
          lineTo(s * 0.34f, s * 0.38f)
          lineTo(s * 0.54f, s * 0.54f)
          quadTo(s * 0.86f, s * 0.55f, s * 0.88f, s * 0.72f)
          lineTo(s * 0.14f, s * 0.72f)
          close()
        }
        canvas.drawPath(upper, fillPaint)
        val sole = RectF(s * 0.12f, s * 0.70f, s * 0.90f, s * 0.82f)
        canvas.drawRoundRect(sole, s * 0.04f, s * 0.04f, whitePaint)
        canvas.drawPath(upper, strokePaint)
        canvas.drawRoundRect(sole, s * 0.04f, s * 0.04f, strokePaint)
        // Laces
        canvas.drawLine(s * 0.42f, s * 0.46f, s * 0.50f, s * 0.44f, whitePaint.apply { strokeWidth = s * 0.025f; style = Paint.Style.STROKE })
        canvas.drawLine(s * 0.48f, s * 0.52f, s * 0.56f, s * 0.50f, whitePaint)
        whitePaint.style = Paint.Style.FILL
      }

      "hat" -> {
        val crown = Path().apply {
          moveTo(s * 0.24f, s * 0.60f)
          quadTo(s * 0.24f, s * 0.24f, s * 0.52f, s * 0.24f)
          quadTo(s * 0.74f, s * 0.24f, s * 0.74f, s * 0.60f)
          close()
        }
        canvas.drawPath(crown, fillPaint)
        val visor = Path().apply {
          moveTo(s * 0.20f, s * 0.60f)
          quadTo(s * 0.60f, s * 0.55f, s * 0.92f, s * 0.66f)
          quadTo(s * 0.58f, s * 0.74f, s * 0.20f, s * 0.64f)
          close()
        }
        canvas.drawPath(visor, shadePaint)
        canvas.drawPath(crown, strokePaint)
        canvas.drawPath(visor, strokePaint)
        canvas.drawCircle(s * 0.49f, s * 0.22f, s * 0.035f, shadePaint)
        canvas.drawCircle(s * 0.49f, s * 0.22f, s * 0.035f, strokePaint)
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
        canvas.drawLine(s * 0.30f, s * 0.65f, s * 0.48f, s * 0.65f, highlightPaint.apply { strokeWidth = s * 0.04f; style = Paint.Style.STROKE })
        highlightPaint.style = Paint.Style.FILL
      }

      "sunglasses" -> {
        val leftLens = RectF(s * 0.10f, s * 0.36f, s * 0.46f, s * 0.64f)
        val rightLens = RectF(s * 0.54f, s * 0.36f, s * 0.90f, s * 0.64f)
        val glassDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader = LinearGradient(0f, s * 0.36f, 0f, s * 0.64f, Color.parseColor("#2E2C3E"), Color.parseColor("#111018"), Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(leftLens, s * 0.09f, s * 0.09f, glassDark)
        canvas.drawRoundRect(rightLens, s * 0.09f, s * 0.09f, glassDark)
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          color = baseColor
          strokeWidth = s * 0.055f
        }
        canvas.drawRoundRect(leftLens, s * 0.09f, s * 0.09f, framePaint)
        canvas.drawRoundRect(rightLens, s * 0.09f, s * 0.09f, framePaint)
        canvas.drawLine(s * 0.46f, s * 0.44f, s * 0.54f, s * 0.44f, framePaint)
        // Gloss highlight
        canvas.drawLine(s * 0.18f, s * 0.44f, s * 0.28f, s * 0.56f, whitePaint.apply { alpha = 150; strokeWidth = s * 0.03f; style = Paint.Style.STROKE })
        canvas.drawLine(s * 0.62f, s * 0.44f, s * 0.72f, s * 0.56f, whitePaint)
        whitePaint.alpha = 255
        whitePaint.style = Paint.Style.FILL
      }

      "backpack" -> {
        val handle = RectF(s * 0.40f, s * 0.12f, s * 0.60f, s * 0.26f)
        canvas.drawRoundRect(handle, s * 0.06f, s * 0.06f, strokePaint)
        val main = RectF(s * 0.22f, s * 0.20f, s * 0.78f, s * 0.86f)
        canvas.drawRoundRect(main, s * 0.16f, s * 0.16f, fillPaint)
        val pocket = RectF(s * 0.29f, s * 0.52f, s * 0.71f, s * 0.79f)
        canvas.drawRoundRect(pocket, s * 0.09f, s * 0.09f, shadePaint)
        canvas.drawRoundRect(main, s * 0.16f, s * 0.16f, strokePaint)
        canvas.drawRoundRect(pocket, s * 0.09f, s * 0.09f, strokePaint)
        canvas.drawLine(s * 0.36f, s * 0.60f, s * 0.64f, s * 0.60f, strokePaint)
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

      "headphones" -> {
        val band = RectF(s * 0.18f, s * 0.18f, s * 0.82f, s * 0.80f)
        val bandStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          color = baseColor
          strokeWidth = s * 0.08f
          strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(band, 180f, 180f, false, bandStroke)
        canvas.drawArc(band, 180f, 180f, false, strokePaint)
        val leftCup = RectF(s * 0.10f, s * 0.48f, s * 0.28f, s * 0.78f)
        val rightCup = RectF(s * 0.72f, s * 0.48f, s * 0.90f, s * 0.78f)
        canvas.drawRoundRect(leftCup, s * 0.08f, s * 0.08f, fillPaint)
        canvas.drawRoundRect(rightCup, s * 0.08f, s * 0.08f, fillPaint)
        canvas.drawRoundRect(leftCup, s * 0.08f, s * 0.08f, strokePaint)
        canvas.drawRoundRect(rightCup, s * 0.08f, s * 0.08f, strokePaint)
      }

      "cat" -> {
        // Ears
        val leftEar = Path().apply {
          moveTo(s * 0.22f, s * 0.42f); lineTo(s * 0.24f, s * 0.16f); lineTo(s * 0.42f, s * 0.30f); close()
        }
        val rightEar = Path().apply {
          moveTo(s * 0.78f, s * 0.42f); lineTo(s * 0.76f, s * 0.16f); lineTo(s * 0.58f, s * 0.30f); close()
        }
        canvas.drawPath(leftEar, fillPaint)
        canvas.drawPath(rightEar, fillPaint)
        canvas.drawPath(leftEar, strokePaint)
        canvas.drawPath(rightEar, strokePaint)
        val head = RectF(s * 0.20f, s * 0.26f, s * 0.80f, s * 0.82f)
        canvas.drawOval(head, fillPaint)
        canvas.drawOval(head, strokePaint)
        canvas.drawCircle(s * 0.38f, s * 0.48f, s * 0.045f, detailPaint)
        canvas.drawCircle(s * 0.62f, s * 0.48f, s * 0.045f, detailPaint)
        canvas.drawCircle(s * 0.50f, s * 0.58f, s * 0.035f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FB7185") })
        // Whiskers
        canvas.drawLine(s * 0.12f, s * 0.56f, s * 0.30f, s * 0.58f, strokePaint)
        canvas.drawLine(s * 0.12f, s * 0.64f, s * 0.30f, s * 0.62f, strokePaint)
        canvas.drawLine(s * 0.70f, s * 0.58f, s * 0.88f, s * 0.56f, strokePaint)
        canvas.drawLine(s * 0.70f, s * 0.62f, s * 0.88f, s * 0.64f, strokePaint)
      }

      "dog" -> {
        val leftEar = RectF(s * 0.12f, s * 0.32f, s * 0.32f, s * 0.70f)
        val rightEar = RectF(s * 0.68f, s * 0.32f, s * 0.88f, s * 0.70f)
        canvas.drawRoundRect(leftEar, s * 0.10f, s * 0.10f, shadePaint)
        canvas.drawRoundRect(rightEar, s * 0.10f, s * 0.10f, shadePaint)
        canvas.drawRoundRect(leftEar, s * 0.10f, s * 0.10f, strokePaint)
        canvas.drawRoundRect(rightEar, s * 0.10f, s * 0.10f, strokePaint)
        val head = RectF(s * 0.22f, s * 0.22f, s * 0.78f, s * 0.78f)
        canvas.drawOval(head, fillPaint)
        canvas.drawOval(head, strokePaint)
        val snout = RectF(s * 0.34f, s * 0.50f, s * 0.66f, s * 0.74f)
        canvas.drawOval(snout, highlightPaint)
        canvas.drawCircle(s * 0.38f, s * 0.42f, s * 0.045f, detailPaint)
        canvas.drawCircle(s * 0.62f, s * 0.42f, s * 0.045f, detailPaint)
        canvas.drawOval(RectF(s * 0.44f, s * 0.53f, s * 0.56f, s * 0.62f), detailPaint)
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

      "chair" -> {
        val back = RectF(s * 0.28f, s * 0.14f, s * 0.72f, s * 0.50f)
        val seat = RectF(s * 0.24f, s * 0.50f, s * 0.76f, s * 0.62f)
        canvas.drawRoundRect(back, s * 0.06f, s * 0.06f, fillPaint)
        canvas.drawRoundRect(back, s * 0.06f, s * 0.06f, strokePaint)
        canvas.drawRoundRect(seat, s * 0.04f, s * 0.04f, shadePaint)
        canvas.drawRoundRect(seat, s * 0.04f, s * 0.04f, strokePaint)
        canvas.drawLine(s * 0.30f, s * 0.62f, s * 0.28f, s * 0.86f, strokePaint)
        canvas.drawLine(s * 0.70f, s * 0.62f, s * 0.72f, s * 0.86f, strokePaint)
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

      "plant" -> {
        val leafCenter = RectF(s * 0.40f, s * 0.14f, s * 0.60f, s * 0.54f)
        val leafLeft = RectF(s * 0.18f, s * 0.26f, s * 0.48f, s * 0.56f)
        val leafRight = RectF(s * 0.52f, s * 0.26f, s * 0.82f, s * 0.56f)
        canvas.drawOval(leafLeft, shadePaint)
        canvas.drawOval(leafRight, shadePaint)
        canvas.drawOval(leafCenter, fillPaint)
        canvas.drawOval(leafLeft, strokePaint)
        canvas.drawOval(leafRight, strokePaint)
        canvas.drawOval(leafCenter, strokePaint)
        val pot = Path().apply {
          moveTo(s * 0.28f, s * 0.54f)
          lineTo(s * 0.72f, s * 0.54f)
          lineTo(s * 0.64f, s * 0.86f)
          lineTo(s * 0.36f, s * 0.86f)
          close()
        }
        val potPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D97757") }
        canvas.drawPath(pot, potPaint)
        canvas.drawPath(pot, strokePaint)
      }

      else -> {
        canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.34f, fillPaint)
        canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.34f, strokePaint)
      }
    }
  }
}
