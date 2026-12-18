package com.example.data.local

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.CatalogItem
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

data class PackImportResult(
  val categoriesAdded: Int,
  val itemsAdded: Int,
  val voicesAdded: Int,
)

object StudioPackManager {

  fun createSharePhotoIntent(context: Context, photo: GalleryPhotoEntity): Intent? {
    return createShareImageFileIntent(context, File(photo.imagePath), photo.sentence)
  }

  fun createShareImageFileIntent(context: Context, file: File, caption: String): Intent? {
    if (!file.exists()) return null
    val uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      file,
    )
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = "image/png"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_TEXT, "$caption\n— Made with AR 2D Studio")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(sendIntent, "Share AR Creation")
  }

  fun exportPackAndBuildShareIntent(
    context: Context,
    categories: List<CategoryEntity>,
    items: List<CatalogItem>,
    pronunciationMap: Map<String, String>,
  ): Intent? {
    val packDir = File(context.filesDir, "shared_packs").apply { mkdirs() }
    val outFile = File(packDir, "AR2DStudio_Pack_${System.currentTimeMillis()}.ar2d.zip")

    val manifest = JSONObject()
    manifest.put("version", 1)
    manifest.put("app", "AR 2D Studio")

    val catArray = JSONArray()
    categories.forEach { catArray.put(it.name) }
    manifest.put("categories", catArray)

    val itemsArray = JSONArray()
    val audioEntries = mutableListOf<Pair<String, File>>()
    val imageEntries = mutableListOf<Pair<String, File>>()

    items.forEachIndexed { idx, item ->
      val imgPath = item.customImagePath ?: return@forEachIndexed
      val imgFile = File(imgPath)
      if (!imgFile.exists()) return@forEachIndexed

      val imageEntryName = "images/item_${idx}.png"
      imageEntries.add(imageEntryName to imgFile)

      val itemJson = JSONObject().apply {
        put("name", item.name)
        put("category", item.category)
        put("imageEntry", imageEntryName)
        put("defaultColorId", item.defaultColorId)
      }

      val audioPath = pronunciationMap[item.id] ?: item.customAudioPath
      val audioFile = audioPath?.let { File(it) }?.takeIf { it.exists() }
      if (audioFile != null) {
        val audioEntryName = "audio/item_${idx}.m4a"
        audioEntries.add(audioEntryName to audioFile)
        itemJson.put("audioEntry", audioEntryName)
      }
      itemsArray.put(itemJson)
    }
    manifest.put("items", itemsArray)

    // Also include custom voice clips recorded for built-in items
    val builtInVoiceArray = JSONArray()
    pronunciationMap.entries
      .filter { it.key.startsWith("builtin_") }
      .forEachIndexed { idx, (itemId, path) ->
        val file = File(path)
        if (file.exists()) {
          val entryName = "audio/builtin_${idx}.m4a"
          audioEntries.add(entryName to file)
          builtInVoiceArray.put(
            JSONObject().apply {
              put("itemId", itemId)
              put("audioEntry", entryName)
            }
          )
        }
      }
    manifest.put("pronunciations", builtInVoiceArray)

    ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
      zos.putNextEntry(ZipEntry("manifest.json"))
      zos.write(manifest.toString(2).toByteArray(Charsets.UTF_8))
      zos.closeEntry()

      (imageEntries + audioEntries).forEach { (entryName, file) ->
        zos.putNextEntry(ZipEntry(entryName))
        FileInputStream(file).use { fis ->
          fis.copyTo(zos)
        }
        zos.closeEntry()
      }
    }

    val uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      outFile,
    )
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = "application/zip"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(
        Intent.EXTRA_TEXT,
        "AR 2D Studio Pack (${categories.size} categories, ${itemsArray.length()} items). Import inside AR 2D Studio!",
      )
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(sendIntent, "Share Categories & Items Pack")
  }

  suspend fun importPackFromUri(
    context: Context,
    uri: Uri,
    repository: StudioRepository,
  ): Result<PackImportResult> = runCatching {
    val tempExtractDir = File(context.cacheDir, "pack_import_${System.currentTimeMillis()}").apply { mkdirs() }
    val canonicalRoot = tempExtractDir.canonicalPath + File.separator

    try {
      context.contentResolver.openInputStream(uri)?.use { rawStream ->
        ZipInputStream(BufferedInputStream(rawStream)).use { zis ->
          var entry = zis.nextEntry
          while (entry != null) {
            if (!entry.isDirectory) {
              val outFile = File(tempExtractDir, entry.name)
              if (!outFile.canonicalPath.startsWith(canonicalRoot)) {
                error("Invalid archive path")
              }
              outFile.parentFile?.mkdirs()
              FileOutputStream(outFile).use { fos ->
                zis.copyTo(fos)
              }
            }
            zis.closeEntry()
            entry = zis.nextEntry
          }
        }
      } ?: error("Could not read pack file")

      val manifestFile = File(tempExtractDir, "manifest.json")
      require(manifestFile.exists()) { "Not a valid AR 2D Studio pack" }
      val manifest = JSONObject(manifestFile.readText(Charsets.UTF_8))

      var categoriesAdded = 0
      val cats = manifest.optJSONArray("categories") ?: JSONArray()
      for (i in 0 until cats.length()) {
        val catName = cats.optString(i).trim()
        if (catName.isNotEmpty()) {
          repository.addCategory(catName)
          categoriesAdded++
        }
      }

      val stamp = System.currentTimeMillis()
      val itemsDir = File(context.filesDir, "custom_items").apply { mkdirs() }
      val audioDir = File(context.filesDir, "custom_audio").apply { mkdirs() }

      var itemsAdded = 0
      var voicesAdded = 0
      val items = manifest.optJSONArray("items") ?: JSONArray()
      for (i in 0 until items.length()) {
        val obj = items.optJSONObject(i) ?: continue
        val name = obj.optString("name").trim()
        val category = obj.optString("category").trim().ifEmpty { "Custom" }
        val imgEntry = obj.optString("imageEntry")
        val srcImg = File(tempExtractDir, imgEntry)
        if (name.isEmpty() || !srcImg.exists() || !srcImg.canonicalPath.startsWith(canonicalRoot)) continue

        val destImg = File(itemsDir, "imported_${stamp}_$i.png")
        srcImg.copyTo(destImg, overwrite = true)

        var destAudioPath: String? = null
        val audioEntry = obj.optString("audioEntry")
        if (audioEntry.isNotEmpty()) {
          val srcAudio = File(tempExtractDir, audioEntry)
          if (srcAudio.exists() && srcAudio.canonicalPath.startsWith(canonicalRoot)) {
            val destAudio = File(audioDir, "imported_voice_${stamp}_$i.m4a")
            srcAudio.copyTo(destAudio, overwrite = true)
            destAudioPath = destAudio.absolutePath
            voicesAdded++
          }
        }

        repository.addCustomItem(
          name = name,
          category = category,
          imagePath = destImg.absolutePath,
          audioPath = destAudioPath,
        )
        itemsAdded++
      }

      val pronunciations = manifest.optJSONArray("pronunciations") ?: JSONArray()
      for (i in 0 until pronunciations.length()) {
        val obj = pronunciations.optJSONObject(i) ?: continue
        val itemId = obj.optString("itemId")
        val audioEntry = obj.optString("audioEntry")
        if (itemId.isNotEmpty() && audioEntry.isNotEmpty()) {
          val srcAudio = File(tempExtractDir, audioEntry)
          if (srcAudio.exists() && srcAudio.canonicalPath.startsWith(canonicalRoot)) {
            val destAudio = File(audioDir, "imported_pron_${stamp}_$i.m4a")
            srcAudio.copyTo(destAudio, overwrite = true)
            repository.savePronunciation(itemId, destAudio.absolutePath)
            voicesAdded++
          }
        }
      }

      PackImportResult(
        categoriesAdded = categoriesAdded,
        itemsAdded = itemsAdded,
        voicesAdded = voicesAdded,
      )
    } finally {
      tempExtractDir.deleteRecursively()
    }
  }
}
