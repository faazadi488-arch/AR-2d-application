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

  suspend fun deleteCustomCategory(name: String) {
    dao.deleteCustomCategory(name)
  }

  suspend fun addCustomItem(
    name: String,
    category: String,
    imagePath: String,
    audioPath: String?,
  ): Long {
    dao.insertCategory(CategoryEntity(name = category.trim(), isDefault = category in BuiltInCatalog.defaultCategories))
    return dao.insertCustomItem(
      CustomItemEntity(
        name = name.trim(),
        category = category.trim(),
        imagePath = imagePath,
        audioPath = audioPath,
        defaultColorId = "natural",
      )
    )
  }

  suspend fun deleteCustomItem(item: CatalogItem) {
    val dbId = item.customDbId ?: return
    dao.deleteCustomItem(dbId)
    item.customImagePath?.let { path -> runCatching { File(path).delete() } }
    item.customAudioPath?.let { path -> runCatching { File(path).delete() } }
  }

  suspend fun saveGalleryPhoto(
    imagePath: String,
    sentence: String,
    itemSummary: String,
    itemCount: Int,
  ): Long {
    return dao.insertGalleryPhoto(
      GalleryPhotoEntity(
        imagePath = imagePath,
        sentence = sentence,
        itemSummary = itemSummary,
        itemCount = itemCount,
      )
    )
  }

  suspend fun deleteGalleryPhoto(photo: GalleryPhotoEntity) {
    dao.deleteGalleryPhoto(photo.id)
    runCatching { File(photo.imagePath).delete() }
  }
}
