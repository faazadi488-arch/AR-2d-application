package com.example.data.model

import androidx.compose.ui.graphics.Color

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
    Red, Blue, Yellow, Green, Pink, Orange, Purple, Teal, Black, White
  )

  fun findById(id: String): ColorSwatch =
    (listOf(Natural) + palette).firstOrNull { it.id == id } ?: Blue
}

data class CatalogItem(
  val id: String,
  val name: String,
  val category: String,
  val builtInKey: String? = null,
  val customImagePath: String? = null,
  val customAudioPath: String? = null,
  val defaultColorId: String = "red",
  val isPlural: Boolean = false,
  val customDbId: Long? = null,
) {
  val isCustom: Boolean get() = customImagePath != null
}

data class PlacedItem(
  val instanceId: String,
  val catalogItem: CatalogItem,
  val normX: Float = 0f, // Normalized offset from stage center (-0.5..0.5 of stage width)
  val normY: Float = 0f, // Normalized offset from stage center (-0.5..0.5 of stage height)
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
    if (catalogItem.isPlural || phrase.endsWith("s") &&
      (catalogItem.name.equals("Sneakers", ignoreCase = true) ||
        catalogItem.name.equals("Jeans", ignoreCase = true) ||
        catalogItem.name.equals("Sunglasses", ignoreCase = true) ||
        catalogItem.name.equals("Headphones", ignoreCase = true))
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
    // Clothes
    CatalogItem("builtin_jacket", "Jacket", "Clothes", builtInKey = "jacket", defaultColorId = "red"),
    CatalogItem("builtin_tshirt", "T-Shirt", "Clothes", builtInKey = "tshirt", defaultColorId = "blue"),
    CatalogItem("builtin_jeans", "Jeans", "Clothes", builtInKey = "jeans", defaultColorId = "blue", isPlural = true),
    CatalogItem("builtin_dress", "Dress", "Clothes", builtInKey = "dress", defaultColorId = "pink"),
    CatalogItem("builtin_sneakers", "Sneakers", "Clothes", builtInKey = "sneakers", defaultColorId = "orange", isPlural = true),
    CatalogItem("builtin_hat", "Hat", "Clothes", builtInKey = "hat", defaultColorId = "yellow"),
    CatalogItem("builtin_scarf", "Scarf", "Clothes", builtInKey = "scarf", defaultColorId = "purple"),

    // Accessories
    CatalogItem("builtin_sunglasses", "Sunglasses", "Accessories", builtInKey = "sunglasses", defaultColorId = "black", isPlural = true),
    CatalogItem("builtin_backpack", "Backpack", "Accessories", builtInKey = "backpack", defaultColorId = "teal"),
    CatalogItem("builtin_crown", "Crown", "Accessories", builtInKey = "crown", defaultColorId = "yellow"),
    CatalogItem("builtin_watch", "Watch", "Accessories", builtInKey = "watch", defaultColorId = "blue"),
    CatalogItem("builtin_headphones", "Headphones", "Accessories", builtInKey = "headphones", defaultColorId = "red", isPlural = true),

    // Animals
    CatalogItem("builtin_cat", "Cat", "Animals", builtInKey = "cat", defaultColorId = "orange"),
    CatalogItem("builtin_dog", "Dog", "Animals", builtInKey = "dog", defaultColorId = "yellow"),
    CatalogItem("builtin_butterfly", "Butterfly", "Animals", builtInKey = "butterfly", defaultColorId = "purple"),
    CatalogItem("builtin_owl", "Owl", "Animals", builtInKey = "owl", defaultColorId = "teal"),

    // Furniture
    CatalogItem("builtin_chair", "Chair", "Furniture", builtInKey = "chair", defaultColorId = "orange"),
    CatalogItem("builtin_lamp", "Lamp", "Furniture", builtInKey = "lamp", defaultColorId = "yellow"),
    CatalogItem("builtin_sofa", "Sofa", "Furniture", builtInKey = "sofa", defaultColorId = "green"),
    CatalogItem("builtin_plant", "Plant", "Furniture", builtInKey = "plant", defaultColorId = "green"),
  )
}
