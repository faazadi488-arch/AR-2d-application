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
) {
  val isCustom: Boolean get() = customImagePath != null
  val isPhotorealistic: Boolean get() = photoResId != null || customImagePath != null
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
    // Clothes (photorealistic front-facing)
    CatalogItem("builtin_jacket", "Jacket", "Clothes", builtInKey = "jacket", photoResId = R.drawable.item_jacket, defaultColorId = "natural"),
    CatalogItem("builtin_tshirt", "T-Shirt", "Clothes", builtInKey = "tshirt", photoResId = R.drawable.item_tshirt, defaultColorId = "natural"),
    CatalogItem("builtin_jeans", "Jeans", "Clothes", builtInKey = "jeans", photoResId = R.drawable.item_jeans, defaultColorId = "natural", isPlural = true),
    CatalogItem("builtin_sneakers", "Sneakers", "Clothes", builtInKey = "sneakers", photoResId = R.drawable.item_sneakers, defaultColorId = "natural", isPlural = true),
    CatalogItem("builtin_hat", "Hat", "Clothes", builtInKey = "hat", photoResId = R.drawable.item_hat, defaultColorId = "natural"),
    CatalogItem("builtin_dress", "Dress", "Clothes", builtInKey = "dress", defaultColorId = "pink"),
    CatalogItem("builtin_scarf", "Scarf", "Clothes", builtInKey = "scarf", defaultColorId = "purple"),

    // Accessories (photorealistic front-facing)
    CatalogItem("builtin_sunglasses", "Sunglasses", "Accessories", builtInKey = "sunglasses", photoResId = R.drawable.item_sunglasses, defaultColorId = "natural", isPlural = true),
    CatalogItem("builtin_backpack", "Backpack", "Accessories", builtInKey = "backpack", photoResId = R.drawable.item_backpack, defaultColorId = "natural"),
    CatalogItem("builtin_headphones", "Headphones", "Accessories", builtInKey = "headphones", photoResId = R.drawable.item_headphones, defaultColorId = "natural", isPlural = true),
    CatalogItem("builtin_crown", "Crown", "Accessories", builtInKey = "crown", defaultColorId = "yellow"),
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

