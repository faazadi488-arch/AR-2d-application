package com.example

import androidx.compose.ui.unit.IntSize
import com.example.data.model.BodyAnchor
import com.example.data.model.BuiltInBackgrounds
import com.example.data.model.BuiltInCatalog
import com.example.data.model.CatalogItem
import com.example.data.model.DetectedBodyPose
import com.example.data.model.NormPoint
import com.example.data.model.PlacedItem
import com.example.data.model.StudioColors
import com.example.data.model.ViewportMode
import com.example.data.model.VocabularySentenceBuilder
import com.example.data.model.inferBodyAnchor
import com.example.pose.BodyFitEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

  private fun standingPose(
    shiftX: Float = 0f,
    eyeTiltY: Float = 0f,
  ) = DetectedBodyPose(
    nose = NormPoint(0.50f + shiftX, 0.22f),
    leftEye = NormPoint(0.53f + shiftX, 0.19f + eyeTiltY),
    rightEye = NormPoint(0.47f + shiftX, 0.19f - eyeTiltY),
    leftEar = NormPoint(0.57f + shiftX, 0.20f + eyeTiltY),
    rightEar = NormPoint(0.43f + shiftX, 0.20f - eyeTiltY),
    leftMouth = NormPoint(0.52f + shiftX, 0.24f),
    rightMouth = NormPoint(0.48f + shiftX, 0.24f),
    leftShoulder = NormPoint(0.62f + shiftX, 0.32f),
    rightShoulder = NormPoint(0.38f + shiftX, 0.32f),
    leftHip = NormPoint(0.58f + shiftX, 0.54f),
    rightHip = NormPoint(0.42f + shiftX, 0.54f),
    leftKnee = NormPoint(0.57f + shiftX, 0.72f),
    rightKnee = NormPoint(0.43f + shiftX, 0.72f),
    leftAnkle = NormPoint(0.56f + shiftX, 0.89f),
    rightAnkle = NormPoint(0.44f + shiftX, 0.89f),
    leftFootIndex = NormPoint(0.58f + shiftX, 0.92f),
    rightFootIndex = NormPoint(0.42f + shiftX, 0.92f),
  )

  @Test
  fun `inferBodyAnchor classifies custom wearables and ignores non-wearables`() {
    assertEquals(BodyAnchor.TORSO, inferBodyAnchor("Blue Hoodie"))
    assertEquals(BodyAnchor.HEAD_TOP, inferBodyAnchor("Baseball Cap"))
    assertEquals(BodyAnchor.EYES, inferBodyAnchor("Cool Shades"))
    assertEquals(BodyAnchor.EARS, inferBodyAnchor("Gaming Headset"))
    assertEquals(BodyAnchor.LEGS, inferBodyAnchor("Denim Shorts"))
    assertEquals(BodyAnchor.FEET, inferBodyAnchor("Winter Boots"))
    assertEquals(BodyAnchor.NECK, inferBodyAnchor("Red Scarf"))
    assertEquals(BodyAnchor.DRESS, inferBodyAnchor("Summer Dress"))
    assertEquals(BodyAnchor.NONE, inferBodyAnchor("Wooden Chair"))
    assertEquals(BodyAnchor.NONE, inferBodyAnchor("Fluffy Cat"))
  }

  @Test
  fun `computeFitTransform fits torso, head, eyes, legs, and feet in proper vertical order`() {
    val stage = IntSize(1080, 1920)
    val pose = standingPose()

    val hat = BuiltInCatalog.items.first { it.id == "builtin_hat" }
    val sunglasses = BuiltInCatalog.items.first { it.id == "builtin_sunglasses" }
    val jacket = BuiltInCatalog.items.first { it.id == "builtin_jacket" }
    val jeans = BuiltInCatalog.items.first { it.id == "builtin_jeans" }
    val sneakers = BuiltInCatalog.items.first { it.id == "builtin_sneakers" }
    val cat = BuiltInCatalog.items.first { it.id == "builtin_cat" }

    val hatFit = BodyFitEngine.computeFitTransform(hat, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, false)
    val eyesFit = BodyFitEngine.computeFitTransform(sunglasses, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, false)
    val jacketFit = BodyFitEngine.computeFitTransform(jacket, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, false)
    val jeansFit = BodyFitEngine.computeFitTransform(jeans, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, false)
    val sneakersFit = BodyFitEngine.computeFitTransform(sneakers, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, false)
    val catFit = BodyFitEngine.computeFitTransform(cat, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, false)

    assertNotNull(hatFit)
    assertNotNull(eyesFit)
    assertNotNull(jacketFit)
    assertNotNull(jeansFit)
    assertNotNull(sneakersFit)
    assertNull(catFit)

    // Strict top-to-bottom anatomical order
    assertTrue("Hat above sunglasses", hatFit!!.normY < eyesFit!!.normY)
    assertTrue("Sunglasses above jacket", eyesFit.normY < jacketFit!!.normY)
    assertTrue("Jacket above jeans", jacketFit.normY < jeansFit!!.normY)
    assertTrue("Jeans above sneakers", jeansFit.normY < sneakersFit!!.normY)

    // Jacket width should comfortably span shoulders (norm shoulder span = 0.24)
    assertTrue("Jacket scale realistic", jacketFit.scale in 0.7f..1.4f)
    // Sunglasses centered right on eye line (0.19 - 0.5 = -0.31)
    assertEquals(-0.31f, eyesFit.normY, 0.02f)
  }

  @Test
  fun `computeFitTransform mirrors X and flips tilt sign for front camera`() {
    val stage = IntSize(1080, 1920)
    val pose = standingPose(shiftX = 0.12f, eyeTiltY = 0.015f)
    val sunglasses = BuiltInCatalog.items.first { it.id == "builtin_sunglasses" }

    val backFit = BodyFitEngine.computeFitTransform(sunglasses, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, mirrorX = false)!!
    val frontFit = BodyFitEngine.computeFitTransform(sunglasses, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, mirrorX = true)!!

    assertEquals(-backFit.normX, frontFit.normX, 0.001f)
    assertEquals(backFit.normY, frontFit.normY, 0.001f)
    assertEquals(-backFit.rotationDeg, frontFit.rotationDeg, 0.5f)
    assertTrue("Tilted head produces nonzero angle", kotlin.math.abs(backFit.rotationDeg) > 5f)
  }

  @Test
  fun `smoothPose interpolates landmarks smoothly without NaN`() {
    val prev = standingPose(shiftX = 0f)
    val next = standingPose(shiftX = 0.2f)
    val smoothed = BodyFitEngine.smoothPose(prev, next, alpha = 0.5f)

    assertEquals(0.60f, smoothed.nose!!.x, 0.001f)
    assertFalse(smoothed.leftShoulder!!.x.isNaN())
    assertFalse(smoothed.rightShoulder!!.y.isNaN())
  }

  @Test
  fun `all built in outfits use photorealistic cutouts and fit cleanly`() {
    val stage = IntSize(1080, 1920)
    val pose = standingPose()
    val clothes = BuiltInCatalog.items.filter { it.category == "Clothes" }
    assertTrue("Should have expanded wardrobe", clothes.size >= 11)
    assertTrue(clothes.all { it.photoResId != null && it.isWearable })

    val hoodie = BuiltInCatalog.items.first { it.id == "builtin_hoodie" }
    val blazer = BuiltInCatalog.items.first { it.id == "builtin_blazer" }
    val sweater = BuiltInCatalog.items.first { it.id == "builtin_sweater" }
    val beanie = BuiltInCatalog.items.first { it.id == "builtin_beanie" }
    val scarf = BuiltInCatalog.items.first { it.id == "builtin_scarf" }
    val dress = BuiltInCatalog.items.first { it.id == "builtin_dress" }
    val crown = BuiltInCatalog.items.first { it.id == "builtin_crown" }

    val beanieFit = BodyFitEngine.computeFitTransform(beanie, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, false)!!
    val crownFit = BodyFitEngine.computeFitTransform(crown, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, false)!!
    val scarfFit = BodyFitEngine.computeFitTransform(scarf, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, false)!!
    val hoodieFit = BodyFitEngine.computeFitTransform(hoodie, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, false)!!
    val blazerFit = BodyFitEngine.computeFitTransform(blazer, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, false)!!
    val sweaterFit = BodyFitEngine.computeFitTransform(sweater, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, false)!!
    val dressFit = BodyFitEngine.computeFitTransform(dress, pose, stage, ViewportMode.FILL, 1f, 1080, 1920, false)!!

    assertTrue(beanieFit.normY < scarfFit.normY)
    assertTrue(crownFit.normY < scarfFit.normY)
    assertTrue(scarfFit.normY < hoodieFit.normY)
    assertTrue(hoodieFit.scale in 0.7f..1.6f)
    assertTrue(blazerFit.scale in 0.7f..1.6f)
    assertTrue(sweaterFit.scale in 0.7f..1.6f)
    assertTrue(dressFit.scale in 1.2f..3.0f)
  }
}
