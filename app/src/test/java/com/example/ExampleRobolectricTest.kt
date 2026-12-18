package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.unit.IntSize
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CategoryEntity
import com.example.data.local.StudioDatabase
import com.example.data.local.StudioPackManager
import com.example.data.local.StudioRepository
import com.example.data.model.BuiltInCatalog
import com.example.data.model.PlacedItem
import com.example.data.model.StudioColors
import com.example.data.model.ViewportMode
import com.example.graphics.BitmapUtils
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: StudioDatabase
  private lateinit var repository: StudioRepository

  @Before
  fun setUp() {
    runCatching {
      val field = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
      field.isAccessible = true
      (field.get(null) as? MutableMap<*, *>)?.clear()
    }
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, StudioDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    repository = StudioRepository(db.studioDao())
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `app metadata strings are set`() {
    assertEquals("AR 2D Studio", context.getString(R.string.app_name))
    assertEquals("Made by Ali Azadi", context.getString(R.string.studio_byline))
  }

  @Test
  fun `sneakers drawable is solid and visible while preserving transparent background`() {
    val bmp = android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.item_sneakers)
    assertTrue(bmp != null && bmp.width > 0 && bmp.height > 0)
    var opaqueCount = 0
    for (y in 0 until bmp.height step 2) {
      for (x in 0 until bmp.width step 2) {
        if (Color.alpha(bmp.getPixel(x, y)) > 200) opaqueCount++
      }
    }
    val totalSampled = (bmp.width / 2) * (bmp.height / 2)
    assertTrue("Sneakers should have substantial visible pixels", opaqueCount > totalSampled / 5)
    assertEquals(0, Color.alpha(bmp.getPixel(0, 0)))
  }

  @Test
  fun `removeWhiteBackground clears border white while preserving center subject`() {
    val src = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(src)
    canvas.drawColor(Color.WHITE)
    for (y in 8 until 16) {
      for (x in 8 until 16) {
        src.setPixel(x, y, Color.rgb(220, 40, 40))
      }
    }

    val cleaned = BitmapUtils.removeWhiteBackground(src)
    assertEquals(0, Color.alpha(cleaned.getPixel(0, 0)))
    assertTrue(Color.alpha(cleaned.getPixel(12, 12)) > 200)
  }

  @Test
  fun `recolorPhotorealisticBitmap preserves transparency and shifts opaque hue`() {
    val src = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
    src.setPixel(0, 0, Color.TRANSPARENT)
    src.setPixel(4, 4, Color.rgb(180, 60, 60))

    val blue = BitmapUtils.recolorPhotorealisticBitmap(src, StudioColors.Blue)
    assertEquals(0, Color.alpha(blue.getPixel(0, 0)))
    val recoloredPixel = blue.getPixel(4, 4)
    assertTrue(Color.blue(recoloredPixel) > Color.red(recoloredPixel))
    assertNotEquals(Color.TRANSPARENT, recoloredPixel)
  }

  @Test
  fun `compositeScene renders background and placed items without crashing`() {
    val bg = Bitmap.createBitmap(320, 480, Bitmap.Config.ARGB_8888)
    bg.eraseColor(Color.DKGRAY)
    val item = BuiltInCatalog.items.first { it.id == "builtin_crown" }
    val placed = listOf(PlacedItem("1", item, colorSwatch = StudioColors.Yellow))

    val out = BitmapUtils.compositeScene(
      context = context,
      background = bg,
      stageSize = IntSize(720, 1280),
      viewportMode = ViewportMode.FILL,
      digitalZoomScale = 1.0f,
      placedItems = placed,
    )
    assertTrue(out.width >= 720)
    assertTrue(out.height >= 960)
  }

  @Test
  fun `repository allows deleting preset categories and syncing custom pronunciation`() = runTest {
    repository.ensureDefaultCategories()
    assertTrue(repository.categories.first().any { it.name == "Clothes" })

    repository.deleteCategory("Clothes")
    val afterDelete = repository.categories.first()
    assertTrue(afterDelete.none { it.name == "Clothes" })

    val tempImg = File(context.filesDir, "test_item.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
    val tempAudio = File(context.filesDir, "test_audio.m4a").apply { writeBytes(byteArrayOf(4, 5, 6)) }
    val id = repository.addCustomItem("Robot", "Toys", tempImg.absolutePath, tempAudio.absolutePath)
    assertEquals(tempAudio.absolutePath, repository.customCatalogItems.first().first().customAudioPath)

    repository.deletePronunciation("custom_$id", tempAudio.absolutePath)
    assertEquals(null, repository.customCatalogItems.first().first().customAudioPath)
  }

  @Test
  fun `pack export and import rejects zip slip traversal`() = runTest {
    val maliciousZip = File(context.cacheDir, "evil_pack.zip")
    ZipOutputStream(FileOutputStream(maliciousZip)).use { zos ->
      zos.putNextEntry(ZipEntry("../../evil.txt"))
      zos.write("bad".toByteArray())
      zos.closeEntry()
    }

    val result = StudioPackManager.importPackFromUri(context, Uri.fromFile(maliciousZip), repository)
    assertTrue(result.isFailure)
    maliciousZip.delete()
  }

  @Test
  fun `pack export creates zip and imports categories and items`() = runTest {
    val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
    val imgPath = BitmapUtils.savePngToAppFiles(context, bmp, "custom_items", "pack_test.png")
    val dbId = repository.addCustomItem("Toy Car", "Toys", imgPath, null)
    val customItem = repository.customCatalogItems.first().first { it.customDbId == dbId }

    val intent = StudioPackManager.exportPackAndBuildShareIntent(
      context = context,
      categories = listOf(CategoryEntity("Toys", isDefault = false)),
      items = listOf(customItem),
      pronunciationMap = emptyMap(),
    )
    assertTrue(intent != null)

    val packDir = File(context.filesDir, "shared_packs")
    val createdPack = packDir.listFiles()?.maxByOrNull { it.lastModified() }
    assertTrue(createdPack != null && createdPack.exists())

    val importResult = StudioPackManager.importPackFromUri(context, Uri.fromFile(createdPack!!), repository)
    assertTrue(importResult.isSuccess)
    assertEquals(1, importResult.getOrThrow().categoriesAdded)
    assertEquals(1, importResult.getOrThrow().itemsAdded)
  }

  @Test
  fun `share scene image creates FileProvider chooser intent`() {
    val bmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.CYAN) }
    val path = BitmapUtils.savePngToAppFiles(context, bmp, "shared_scenes", "scene_test.png")
    val intent = StudioPackManager.createShareImageFileIntent(
      context = context,
      file = File(path),
      caption = "I can see a blue jacket.",
    )
    assertTrue(intent != null)
  }
}
