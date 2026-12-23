package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R

enum class StageBackgroundMode {
  CAMERA,
  DEMO,
  CUSTOM_PHOTO,
}

enum class ViewportMode {
  FILL,
  WIDE_FIT,
}

data class ColorSwatch(
  val id: String,
  val label: String,
  val colorHex: Long,
  val isNatural: Boolean = false,
) {
  val composeColor: Color get() = Color(colorHex)
}

object StudioColors {
  val Natural = ColorSwatch("natural", "Original", 0xFFFFFFFF, isNatural = true)
  val Red = ColorSwatch("red", "Red", 0xFFEF4444)
  val Blue = ColorSwatch("blue", "Blue", 0xFF3B82F6)
  val Yellow = ColorSwatch("yellow", "Yellow", 0xFFFACC15)
  val Green = ColorSwatch("green", "Green", 0xFF22C55E)
  val Pink = ColorSwatch("pink", "Pink", 0xFFEC4899)
  val Orange = ColorSwatch("orange", "Orange", 0xFFF97316)
  val Purple = ColorSwatch("purple", "Purple", 0xFFA855F7)
  val Teal = ColorSwatch("teal", "Teal", 0xFF14B8A6)
  val Black = ColorSwatch("black", "Black", 0xFF1E293B)
  val White = ColorSwatch("white", "White", 0xFFF8FAFC)

  val palette: List<ColorSwatch> = listOf(
    Natural, Red, Blue, Yellow, Green, Pink, Orange, Purple, Teal, Black, White
  )

  fun findById(id: String): ColorSwatch =
    palette.firstOrNull { it.id == id } ?: Natural
}

enum class BodyAnchor {
  NONE,
  HEAD_TOP,
  EYES,
  EARS,
  NECK,
  TORSO,
  DRESS,
  LEGS,
  FEET,
}

fun inferBodyAnchor(name: String): BodyAnchor {
  val lower = name.trim().lowercase()
  if (lower.isEmpty()) return BodyAnchor.NONE
  return when {
    listOf("sunglass", "glass", "eyewear", "goggle", "shades").any { it in lower } -> BodyAnchor.EYES
    listOf("headphone", "earmuff", "headset").any { it in lower } -> BodyAnchor.EARS
    listOf("hat", "cap", "beanie", "crown", "tiara", "helmet", "beret", "fedora").any { it in lower } -> BodyAnchor.HEAD_TOP
    listOf("scarf", "necklace", "tie", "bowtie", "collar", "choker").any { it in lower } -> BodyAnchor.NECK
    listOf("dress", "gown", "robe").any { it in lower } -> BodyAnchor.DRESS
    listOf("jeans", "pant", "trouser", "short", "skirt", "legging").any { it in lower } -> BodyAnchor.LEGS
    listOf("sneaker", "shoe", "boot", "sandal", "heel", "slipper", "sock").any { it in lower } -> BodyAnchor.FEET
    listOf("jacket", "shirt", "t-shirt", "tee", "coat", "hoodie", "sweater", "vest", "blazer", "top", "blouse", "backpack", "bag", "jersey", "cardigan").any { it in lower } -> BodyAnchor.TORSO
    else -> BodyAnchor.NONE
  }
}

data class NormPoint(
  val x: Float,
  val y: Float,
  val inFrameLikelihood: Float = 1f,
)

data class DetectedBodyPose(
  val nose: NormPoint? = null,
  val leftEye: NormPoint? = null,
  val rightEye: NormPoint? = null,
  val leftEar: NormPoint? = null,
  val rightEar: NormPoint? = null,
  val leftMouth: NormPoint? = null,
  val rightMouth: NormPoint? = null,
  val leftShoulder: NormPoint? = null,
  val rightShoulder: NormPoint? = null,
  val leftHip: NormPoint? = null,
  val rightHip: NormPoint? = null,
  val leftKnee: NormPoint? = null,
  val rightKnee: NormPoint? = null,
  val leftAnkle: NormPoint? = null,
  val rightAnkle: NormPoint? = null,
  val leftFootIndex: NormPoint? = null,
  val rightFootIndex: NormPoint? = null,
) {
  val hasTorso: Boolean
    get() = (leftShoulder?.inFrameLikelihood ?: 0f) >= 0.4f &&
      (rightShoulder?.inFrameLikelihood ?: 0f) >= 0.4f

  val hasHead: Boolean
    get() = ((leftEye?.inFrameLikelihood ?: 0f) >= 0.4f && (rightEye?.inFrameLikelihood ?: 0f) >= 0.4f) ||
      ((leftEar?.inFrameLikelihood ?: 0f) >= 0.4f && (rightEar?.inFrameLikelihood ?: 0f) >= 0.4f)

  val hasAnyPerson: Boolean
    get() = hasTorso || hasHead
}

data class CatalogItem(
  val id: String,
  val name: String,
  val category: String,
  val builtInKey: String? = null,
  @DrawableRes val photoResId: Int? = null,
  val customImagePath: String? = null,
  val customAudioPath: String? = null,
  val defaultColorId: String = "natural",
  val isPlural: Boolean = false,
  val customDbId: Long? = null,
  val bodyAnchor: BodyAnchor = BodyAnchor.NONE,
  val visibleWidthRatio: Float = 0.85f,
  val visibleHeightRatio: Float = 0.85f,
) {
  val isCustom: Boolean get() = customImagePath != null
  val isPhotorealistic: Boolean get() = photoResId != null || customImagePath != null
  val effectiveBodyAnchor: BodyAnchor
    get() = if (bodyAnchor != BodyAnchor.NONE) bodyAnchor else inferBodyAnchor(name)
  val isWearable: Boolean get() = effectiveBodyAnchor != BodyAnchor.NONE
}

data class PlacedItem(
  val instanceId: String,
  val catalogItem: CatalogItem,
  val normX: Float = 0f,
  val normY: Float = 0f,
  val scale: Float = 1f,
  val rotationDeg: Float = 0f,
  val isFlippedH: Boolean = false,
  val colorSwatch: ColorSwatch = StudioColors.findById(catalogItem.defaultColorId),
  val zIndex: Int = 0,
  val isBodyTracked: Boolean = false,
) {
  fun vocabularyPhrase(): String {
    return if (colorSwatch.isNatural) {
      catalogItem.name
    } else {
      "${colorSwatch.label} ${catalogItem.name}"
    }
  }

  fun spokenArticlePhrase(): String {
    val phrase = vocabularyPhrase().lowercase()
    if (catalogItem.isPlural || (phrase.endsWith("s") &&
      (catalogItem.name.equals("Sneakers", ignoreCase = true) ||
        catalogItem.name.equals("Jeans", ignoreCase = true) ||
        catalogItem.name.equals("Sunglasses", ignoreCase = true) ||
        catalogItem.name.equals("Headphones", ignoreCase = true)))
    ) {
      return phrase
    }
    val startsWithVowel = phrase.firstOrNull()?.lowercaseChar() in setOf('a', 'e', 'i', 'o', 'u')
    val article = if (startsWithVowel) "an" else "a"
    return "$article $phrase"
  }
}

object VocabularySentenceBuilder {
  fun buildSceneSentence(items: List<PlacedItem>): String {
    if (items.isEmpty()) return "Place an item on the stage to practice English!"
    val phrases = items.sortedBy { it.zIndex }.map { it.spokenArticlePhrase() }
    val body = when (phrases.size) {
      1 -> phrases[0]
      2 -> "${phrases[0]} and ${phrases[1]}"
      else -> phrases.dropLast(1).joinToString(", ") + ", and ${phrases.last()}"
    }
    return "I can see $body."
  }
}

object BuiltInCatalog {
  val defaultCategories = listOf("Clothes", "Accessories", "Animals", "Furniture")

  val items: List<CatalogItem> = listOf(
    // Clothes (clean ghost-mannequin front-facing try-on cutouts with exact measured trim ratios)
    CatalogItem(
      "builtin_tshirt", "T-Shirt", "Clothes", builtInKey = "tshirt",
      photoResId = R.drawable.item_tshirt, defaultColorId = "natural",
      bodyAnchor = BodyAnchor.TORSO, visibleWidthRatio = 0.869f, visibleHeightRatio = 0.938f,
    ),
    CatalogItem(
      "builtin_jacket", "Jacket", "Clothes", builtInKey = "jacket",
      photoResId = R.drawable.item_jacket, defaultColorId = "natural",
      bodyAnchor = BodyAnchor.TORSO, visibleWidthRatio = 0.836f, visibleHeightRatio = 0.938f,
    ),
    CatalogItem(
      "builtin_hoodie", "Hoodie", "Clothes", builtInKey = "hoodie",
      photoResId = R.drawable.item_hoodie, defaultColorId = "natural",
      bodyAnchor = BodyAnchor.TORSO, visibleWidthRatio = 0.814f, visibleHeightRatio = 0.938f,
    ),
    CatalogItem(
      "builtin_sweater", "Sweater", "Clothes", builtInKey = "sweater",
      photoResId = R.drawable.item_sweater, defaultColorId = "natural",
      bodyAnchor = BodyAnchor.TORSO, visibleWidthRatio = 0.820f, visibleHeightRatio = 0.938f,
    ),
    CatalogItem(
      "builtin_blazer", "Blazer", "Clothes", builtInKey = "blazer",
      photoResId = R.drawable.item_blazer, defaultColorId = "natural",
      bodyAnchor = BodyAnchor.TORSO, visibleWidthRatio = 0.715f, visibleHeightRatio = 0.938f,
    ),
    CatalogItem(
      "builtin_dress", "Dress", "Clothes", builtInKey = "dress",
      photoResId = R.drawable.item_dress, defaultColorId = "natural",
      bodyAnchor = BodyAnchor.DRESS, visibleWidthRatio = 0.426f, visibleHeightRatio = 0.938f,
    ),
    CatalogItem(
      "builtin_jeans", "Jeans", "Clothes", builtInKey = "jeans",
      photoResId = R.drawable.item_jeans, defaultColorId = "natural", isPlural = true,
      bodyAnchor = BodyAnchor.LEGS, visibleWidthRatio = 0.371f, visibleHeightRatio = 0.938f,
    ),
    CatalogItem(
      "builtin_sneakers", "Sneakers", "Clothes", builtInKey = "sneakers",
      photoResId = R.drawable.item_sneakers, defaultColorId = "natural", isPlural = true,
      bodyAnchor = BodyAnchor.FEET, visibleWidthRatio = 0.938f, visibleHeightRatio = 0.779f,
    ),
    CatalogItem(
      "builtin_hat", "Hat", "Clothes", builtInKey = "hat",
      photoResId = R.drawable.item_hat, defaultColorId = "natural",
      bodyAnchor = BodyAnchor.HEAD_TOP, visibleWidthRatio = 0.938f, visibleHeightRatio = 0.787f,
    ),
    CatalogItem(
      "builtin_beanie", "Beanie", "Clothes", builtInKey = "beanie",
      photoResId = R.drawable.item_beanie, defaultColorId = "natural",
      bodyAnchor = BodyAnchor.HEAD_TOP, visibleWidthRatio = 0.938f, visibleHeightRatio = 0.879f,
    ),
    CatalogItem(
      "builtin_scarf", "Scarf", "Clothes", builtInKey = "scarf",
      photoResId = R.drawable.item_scarf, defaultColorId = "natural",
      bodyAnchor = BodyAnchor.NECK, visibleWidthRatio = 0.682f, visibleHeightRatio = 0.938f,
    ),

    // Accessories (clean front-facing try-on cutouts with exact measured trim ratios)
    CatalogItem(
      "builtin_sunglasses", "Sunglasses", "Accessories", builtInKey = "sunglasses",
      photoResId = R.drawable.item_sunglasses, defaultColorId = "natural", isPlural = true,
      bodyAnchor = BodyAnchor.EYES, visibleWidthRatio = 0.938f, visibleHeightRatio = 0.322f,
    ),
    CatalogItem(
      "builtin_headphones", "Headphones", "Accessories", builtInKey = "headphones",
      photoResId = R.drawable.item_headphones, defaultColorId = "natural", isPlural = true,
      bodyAnchor = BodyAnchor.EARS, visibleWidthRatio = 0.865f, visibleHeightRatio = 0.938f,
    ),
    CatalogItem(
      "builtin_crown", "Crown", "Accessories", builtInKey = "crown",
      photoResId = R.drawable.item_crown, defaultColorId = "natural",
      bodyAnchor = BodyAnchor.HEAD_TOP, visibleWidthRatio = 0.938f, visibleHeightRatio = 0.863f,
    ),
    CatalogItem(
      "builtin_backpack", "Backpack", "Accessories", builtInKey = "backpack",
      photoResId = R.drawable.item_backpack, defaultColorId = "natural",
      bodyAnchor = BodyAnchor.TORSO, visibleWidthRatio = 0.664f, visibleHeightRatio = 0.92f,
    ),
    CatalogItem("builtin_watch", "Watch", "Accessories", builtInKey = "watch", defaultColorId = "blue"),

    // Animals (photorealistic front-facing)
    CatalogItem("builtin_cat", "Cat", "Animals", builtInKey = "cat", photoResId = R.drawable.item_cat, defaultColorId = "natural"),
    CatalogItem("builtin_dog", "Dog", "Animals", builtInKey = "dog", photoResId = R.drawable.item_dog, defaultColorId = "natural"),
    CatalogItem("builtin_butterfly", "Butterfly", "Animals", builtInKey = "butterfly", defaultColorId = "purple"),
    CatalogItem("builtin_owl", "Owl", "Animals", builtInKey = "owl", defaultColorId = "teal"),

    // Furniture (photorealistic front-facing)
    CatalogItem("builtin_chair", "Chair", "Furniture", builtInKey = "chair", photoResId = R.drawable.item_chair, defaultColorId = "natural"),
    CatalogItem("builtin_plant", "Plant", "Furniture", builtInKey = "plant", photoResId = R.drawable.item_plant, defaultColorId = "natural"),
    CatalogItem("builtin_lamp", "Lamp", "Furniture", builtInKey = "lamp", defaultColorId = "yellow"),
    CatalogItem("builtin_sofa", "Sofa", "Furniture", builtInKey = "sofa", defaultColorId = "green"),
  )
}

data class DefaultBackground(
  val id: String,
  val title: String,
  val subtitle: String,
  @DrawableRes val drawableResId: Int,
)

object BuiltInBackgrounds {
  val backgrounds: List<DefaultBackground> = listOf(
    DefaultBackground(
      id = "studio",
      title = "Photo Studio",
      subtitle = "Warm portrait backdrop",
      drawableResId = R.drawable.img_demo_studio,
    ),
    DefaultBackground(
      id = "living_room",
      title = "Living Room",
      subtitle = "Cozy sunlight & oak floor",
      drawableResId = R.drawable.img_bg_living_room,
    ),
    DefaultBackground(
      id = "park",
      title = "Sunny Park",
      subtitle = "Outdoor garden pathway",
      drawableResId = R.drawable.img_bg_park,
    ),
    DefaultBackground(
      id = "bedroom",
      title = "Bedroom Closet",
      subtitle = "Wardrobe & mirror corner",
      drawableResId = R.drawable.img_bg_bedroom,
    ),
    DefaultBackground(
      id = "classroom",
      title = "Classroom",
      subtitle = "English learning stage",
      drawableResId = R.drawable.img_bg_classroom,
    ),
  )
}

