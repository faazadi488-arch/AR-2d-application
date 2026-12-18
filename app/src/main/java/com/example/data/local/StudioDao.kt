package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StudioDao {
  @Query("SELECT * FROM categories ORDER BY isDefault DESC, createdAt ASC")
  fun observeCategories(): Flow<List<CategoryEntity>>

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertCategory(category: CategoryEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertCategories(categories: List<CategoryEntity>)

  @Query("DELETE FROM categories WHERE name = :name")
  suspend fun deleteCategory(name: String)

  @Query("SELECT * FROM custom_items ORDER BY createdAt DESC")
  fun observeCustomItems(): Flow<List<CustomItemEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCustomItem(item: CustomItemEntity): Long

  @Query("DELETE FROM custom_items WHERE id = :id")
  suspend fun deleteCustomItem(id: Long)

  @Query("SELECT * FROM gallery_photos ORDER BY createdAt DESC")
  fun observeGalleryPhotos(): Flow<List<GalleryPhotoEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertGalleryPhoto(photo: GalleryPhotoEntity): Long

  @Query("DELETE FROM gallery_photos WHERE id = :id")
  suspend fun deleteGalleryPhoto(id: Long)

  @Query("SELECT * FROM item_pronunciations")
  fun observePronunciations(): Flow<List<PronunciationEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPronunciation(entity: PronunciationEntity)

  @Query("UPDATE custom_items SET audioPath = :audioPath WHERE id = :id")
  suspend fun updateCustomItemAudioPath(id: Long, audioPath: String?)

  @Query("DELETE FROM item_pronunciations WHERE itemId = :itemId")
  suspend fun deletePronunciation(itemId: String)
}
