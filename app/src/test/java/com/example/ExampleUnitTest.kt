package com.example

import com.example.data.model.BuiltInBackgrounds
import com.example.data.model.BuiltInCatalog
import com.example.data.model.CatalogItem
import com.example.data.model.PlacedItem
import com.example.data.model.StudioColors
import com.example.data.model.VocabularySentenceBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun `built in catalog has unique ids and valid default categories`() {
    val ids = BuiltInCatalog.items.map { it.id }
    assertEquals(ids.size, ids.toSet().size)
    assertTrue(BuiltInCatalog.items.all { it.category in BuiltInCatalog.defaultCategories })
    assertTrue(BuiltInCatalog.items.none { it.isCustom })
  }

  @Test
  fun `built in backgrounds has multiple unique scenes`() {
    val bgs = BuiltInBackgrounds.backgrounds
    assertTrue(bgs.size >= 5)
    assertEquals(bgs.size, bgs.map { it.id }.toSet().size)
    assertTrue(bgs.all { it.title.isNotBlank() && it.drawableResId != 0 })
  }

  @Test
  fun `vocabulary phrase omits natural color label and includes custom colors`() {
    val jacket = BuiltInCatalog.items.first { it.id == "builtin_jacket" }
    val naturalPlaced = PlacedItem("1", jacket, colorSwatch = StudioColors.Natural)
    assertEquals("Jacket", naturalPlaced.vocabularyPhrase())
    assertEquals("a jacket", naturalPlaced.spokenArticlePhrase())

    val redPlaced = PlacedItem("2", jacket, colorSwatch = StudioColors.Red)
    assertEquals("Red Jacket", redPlaced.vocabularyPhrase())
    assertEquals("a red jacket", redPlaced.spokenArticlePhrase())
  }

  @Test
  fun `spoken article handles vowels and plural nouns`() {
    val owl = BuiltInCatalog.items.first { it.id == "builtin_owl" }
    val orangeOwl = PlacedItem("1", owl, colorSwatch = StudioColors.Orange)
    assertEquals("an orange owl", orangeOwl.spokenArticlePhrase())

    val sneakers = BuiltInCatalog.items.first { it.id == "builtin_sneakers" }
    val blueSneakers = PlacedItem("2", sneakers, colorSwatch = StudioColors.Blue)
    assertEquals("blue sneakers", blueSneakers.spokenArticlePhrase())

    val customApple = CatalogItem("c1", "Apple", "Food", customImagePath = "/tmp/apple.png")
    val naturalApple = PlacedItem("3", customApple, colorSwatch = StudioColors.Natural)
    assertEquals("an apple", naturalApple.spokenArticlePhrase())
  }

  @Test
  fun `sentence builder orders by zIndex and formats oxford comma`() {
    val jacket = BuiltInCatalog.items.first { it.id == "builtin_jacket" }
    val jeans = BuiltInCatalog.items.first { it.id == "builtin_jeans" }
    val hat = BuiltInCatalog.items.first { it.id == "builtin_hat" }

    assertEquals(
      "Place an item on the stage to practice English!",
      VocabularySentenceBuilder.buildSceneSentence(emptyList()),
    )

    val items = listOf(
      PlacedItem("3", hat, colorSwatch = StudioColors.Yellow, zIndex = 3),
      PlacedItem("1", jacket, colorSwatch = StudioColors.Red, zIndex = 1),
      PlacedItem("2", jeans, colorSwatch = StudioColors.Blue, zIndex = 2),
    )
    assertEquals(
      "I can see a red jacket, blue jeans, and a yellow hat.",
      VocabularySentenceBuilder.buildSceneSentence(items),
    )
  }

  @Test
  fun `studio colors lookup falls back to natural`() {
    assertEquals(StudioColors.Red, StudioColors.findById("red"))
    assertEquals(StudioColors.Natural, StudioColors.findById("unknown_id"))
    assertFalse(StudioColors.Red.isNatural)
  }
}
