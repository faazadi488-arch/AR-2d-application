package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
  @PrimaryKey val name: String,
  val isDefault: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "custom_items")
data class CustomItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val category: String,
  val imagePath: String,
  val audioPath: String? = null,
  val defaultColorId: String = "natural",
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "gallery_photos")
data class GalleryPhotoEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val imagePath: String,
  val sentence: String,
  val itemSummary: String,
  val itemCount: Int,
  val itemSequence: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "item_pronunciations")
data class PronunciationEntity(
  @PrimaryKey val itemId: String,
  val audioPath: String,
  val updatedAt: Long = System.currentTimeMillis(),
)
