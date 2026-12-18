package com.example.data.local

import com.example.data.model.BuiltInCatalog
import com.example.data.model.CatalogItem
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class StudioRepository(private val dao: StudioDao) {

  val categories: Flow<List<CategoryEntity>> = dao.observeCategories()

  val customCatalogItems: Flow<List<CatalogItem>> =
    dao.observeCustomItems().map { list ->
      list.map { entity ->
        CatalogItem(
          id = "custom_${entity.id}",
          name = entity.name,
          category = entity.category,
          customImagePath = entity.imagePath,
          customAudioPath = entity.audioPath,
          defaultColorId = entity.defaultColorId,
          customDbId = entity.id,
        )
      }
    }

  val galleryPhotos: Flow<List<GalleryPhotoEntity>> = dao.observeGalleryPhotos()

  val pronunciations: Flow<Map<String, String>> =
    dao.observePronunciations().map { list ->
      list.associate { it.itemId to it.audioPath }
    }

  suspend fun ensureDefaultCategories() {
    val defaults = BuiltInCatalog.defaultCategories.map {
      CategoryEntity(name = it, isDefault = true, createdAt = 0L)
    }
    dao.insertCategories(defaults)
  }

  suspend fun addCategory(name: String) {
    val trimmed = name.trim()
    if (trimmed.isNotEmpty()) {
      dao.insertCategory(CategoryEntity(name = trimmed, isDefault = false))
    }
  }

  suspend fun deleteCategory(name: String) {
    dao.deleteCategory(name)
  }

  suspend fun addCustomItem(
    name: String,
    category: String,
    imagePath: String,
    audioPath: String?,
  ): Long {
    dao.insertCategory(CategoryEntity(name = category.trim(), isDefault = category in BuiltInCatalog.defaultCategories))
    val id = dao.insertCustomItem(
      CustomItemEntity(
        name = name.trim(),
        category = category.trim(),
        imagePath = imagePath,
        audioPath = audioPath,
        defaultColorId = "natural",
      )
    )
    if (audioPath != null) {
      dao.upsertPronunciation(PronunciationEntity(itemId = "custom_$id", audioPath = audioPath))
    }
    return id
  }

  suspend fun deleteCustomItem(item: CatalogItem) {
    val dbId = item.customDbId ?: return
    dao.deleteCustomItem(dbId)
    dao.deletePronunciation(item.id)
    item.customImagePath?.let { path -> runCatching { File(path).delete() } }
    item.customAudioPath?.let { path -> runCatching { File(path).delete() } }
  }

  suspend fun savePronunciation(itemId: String, audioPath: String) {
    dao.upsertPronunciation(PronunciationEntity(itemId = itemId, audioPath = audioPath))
    itemId.removePrefix("custom_").takeIf { itemId.startsWith("custom_") }?.toLongOrNull()?.let { dbId ->
      dao.updateCustomItemAudioPath(dbId, audioPath)
    }
  }

  suspend fun deletePronunciation(itemId: String, existingPath: String?) {
    dao.deletePronunciation(itemId)
    itemId.removePrefix("custom_").takeIf { itemId.startsWith("custom_") }?.toLongOrNull()?.let { dbId ->
      dao.updateCustomItemAudioPath(dbId, null)
    }
    existingPath?.let { runCatching { File(it).delete() } }
  }

  suspend fun saveGalleryPhoto(
    imagePath: String,
    sentence: String,
    itemSummary: String,
    itemCount: Int,
    itemSequence: String = "",
  ): Long {
    return dao.insertGalleryPhoto(
      GalleryPhotoEntity(
        imagePath = imagePath,
        sentence = sentence,
        itemSummary = itemSummary,
        itemCount = itemCount,
        itemSequence = itemSequence,
      )
    )
  }

  suspend fun deleteGalleryPhoto(photo: GalleryPhotoEntity) {
    dao.deleteGalleryPhoto(photo.id)
    runCatching { File(photo.imagePath).delete() }
  }
}
