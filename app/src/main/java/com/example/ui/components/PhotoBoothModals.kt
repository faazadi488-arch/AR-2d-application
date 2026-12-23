package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.audio.VoiceRecorderManager
import com.example.data.local.CategoryEntity
import com.example.data.local.GalleryPhotoEntity
import com.example.data.model.BuiltInBackgrounds
import com.example.data.model.CatalogItem
import com.example.data.model.DefaultBackground
import com.example.data.model.StudioColors
import com.example.graphics.ItemArtworkRenderer
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareCustomPackSheet(
  categories: List<CategoryEntity>,
  catalogItems: List<CatalogItem>,
  pronunciationMap: Map<String, String>,
  placedItemCount: Int,
  stageSentence: String,
  onShareCurrentScene: () -> Unit,
  onSharePack: (List<CategoryEntity>, List<CatalogItem>) -> Unit,
  onImportPackClick: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val customCategories = remember(categories) { categories.filter { !it.isDefault } }
  val customItems = remember(catalogItems) { catalogItems.filter { it.isCustom } }
  val customVoiceCount = remember(pronunciationMap) { pronunciationMap.size }

  val selectedCatMap = remember(customCategories) {
    mutableStateMapOf<String, Boolean>().apply {
      customCategories.forEach { put(it.name, true) }
    }
  }
  val selectedItemMap = remember(customItems) {
    mutableStateMapOf<String, Boolean>().apply {
      customItems.forEach { put(it.id, true) }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Share Your Creations",
            style = MaterialTheme.typography.headlineSmall,
          )
          Text(
            text = "Share your current AR scene as a picture, or export custom categories, items, and voices.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close share sheet")
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(14.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.PhotoLibrary,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.tertiary,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (placedItemCount > 0) "Current Stage Scene ($placedItemCount items)" else "Current Stage Background",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = stageSentence,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Button(
            onClick = {
              onDismiss()
              onShareCurrentScene()
            },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("share_current_scene_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Share,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onTertiary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Share Scene Image (PNG)",
              color = MaterialTheme.colorScheme.onTertiary,
            )
          }
        }
      }

      OutlinedButton(
        onClick = {
          onDismiss()
          onImportPackClick()
        },
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("import_shared_pack_button"),
      ) {
        Icon(Icons.Rounded.FileUpload, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Import Shared Pack (.zip)")
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

      if (customCategories.isEmpty() && customItems.isEmpty() && customVoiceCount == 0) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Want to share a reusable pack? Create custom categories, add items via Add Item, or record your own pronunciations to bundle them into an .ar2d.zip pack.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp),
          )
        }
      } else {
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(190.dp),
        ) {
          if (customCategories.isNotEmpty()) {
            item {
              Text(
                text = "Custom Categories (${customCategories.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.tertiary,
              )
            }
            items(customCategories, key = { "pack_cat_${it.name}" }) { cat ->
              val checked = selectedCatMap[cat.name] ?: false
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { selectedCatMap[cat.name] = !checked }
                  .padding(horizontal = 6.dp, vertical = 4.dp),
              ) {
                Checkbox(
                  checked = checked,
                  onCheckedChange = { selectedCatMap[cat.name] = it },
                )
                Text(cat.name, style = MaterialTheme.typography.bodyLarge)
              }
            }
          }

          if (customItems.isNotEmpty()) {
            item {
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = "Custom Items (${customItems.size})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
              )
            }
            items(customItems, key = { "pack_item_${it.id}" }) { item ->
              val checked = selectedItemMap[item.id] ?: false
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { selectedItemMap[item.id] = !checked }
                  .padding(horizontal = 6.dp, vertical = 4.dp),
              ) {
                Checkbox(
                  checked = checked,
                  onCheckedChange = { selectedItemMap[item.id] = it },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(item.name, style = MaterialTheme.typography.bodyLarge)
                  Text(
                    text = if (item.customAudioPath != null) "${item.category} • Includes voice clip" else item.category,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }

          if (customVoiceCount > 0) {
            item {
              Text(
                text = "+ $customVoiceCount custom recorded pronunciation(s) will be bundled automatically.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = 6.dp),
              )
            }
          }
        }

        val chosenCats = customCategories.filter { selectedCatMap[it.name] == true }
        val chosenItems = customItems.filter { selectedItemMap[it.id] == true }
        val canShare = chosenCats.isNotEmpty() || chosenItems.isNotEmpty() || customVoiceCount > 0

        Button(
          onClick = {
            onSharePack(chosenCats, chosenItems)
            onDismiss()
          },
          enabled = canShare,
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("export_share_pack_button"),
        ) {
          Icon(Icons.Rounded.Share, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Share Custom Pack (.zip)")
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@Composable
fun CustomPronunciationDialog(
  item: CatalogItem,
  onSaveRecording: (File) -> Unit,
  onDeleteExisting: () -> Unit,
  onSpeakDefaultTts: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val recorderManager = remember { VoiceRecorderManager(context) }
  val isRecording by recorderManager.isRecording.collectAsStateWithLifecycle()
  val elapsedSeconds by recorderManager.elapsedSeconds.collectAsStateWithLifecycle()
  val isPlayingPreview by recorderManager.isPlayingPreview.collectAsStateWithLifecycle()

  var newRecordedFile by remember { mutableStateOf<File?>(null) }
  var micDenied by remember { mutableStateOf(false) }

  val existingFile = remember(item.customAudioPath) {
    item.customAudioPath?.let { File(it) }?.takeIf { it.exists() }
  }

  val thumb by produceState<android.graphics.Bitmap?>(initialValue = null, key1 = item.id) {
    value = withContext(Dispatchers.Default) {
      ItemArtworkRenderer.resolveItemBitmap(
        context = context,
        item = item,
        swatch = StudioColors.findById(item.defaultColorId),
        sizePx = 180,
      )
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      recorderManager.release()
    }
  }

  val startRec = {
    val tempFile = File(context.cacheDir, "pron_temp_${System.currentTimeMillis()}.m4a")
    newRecordedFile?.delete()
    newRecordedFile = null
    val ok = recorderManager.startRecording(tempFile, maxSeconds = 10) {
      newRecordedFile = tempFile.takeIf { it.exists() && it.length() > 0L }
    }
    if (ok) newRecordedFile = tempFile
  }

  val micLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      micDenied = false
      startRec()
    } else {
      micDenied = true
    }
  }

  Dialog(onDismissRequest = {
    recorderManager.release()
    onDismiss()
  }) {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(26.dp),
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(20.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Pronunciation: ${item.name}",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          IconButton(onClick = {
            recorderManager.release()
            onDismiss()
          }) {
            Icon(Icons.Rounded.Close, contentDescription = "Close pronunciation dialog")
          }
        }

        thumb?.let { bmp ->
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .size(90.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .padding(8.dp),
          )
        }

        Text(
          text = "Record your own voice (up to 10s) for \"${item.name}\". Read Scene will use your recording by default!",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        if (isRecording) {
          Text(
            text = "Recording ${String.format("%.1f", elapsedSeconds)}s / 10s",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          LinearProgressIndicator(
            progress = { (elapsedSeconds / 10f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
          )
        }

        if (micDenied) {
          Text(
            text = "Microphone permission is needed to record your voice.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
          )
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Button(
            onClick = {
              if (isRecording) {
                newRecordedFile = recorderManager.stopRecording()
              } else {
                val hasMic = ContextCompat.checkSelfPermission(
                  context,
                  Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                if (hasMic) startRec() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
              }
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("pron_record_button"),
          ) {
            Icon(
              imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
              contentDescription = null,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isRecording) "Stop" else "Record")
          }

          OutlinedButton(
            onClick = { onSpeakDefaultTts(item.name) },
            modifier = Modifier
              .weight(1f)
              .height(48.dp),
          ) {
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("English TTS")
          }
        }

        val activeClip = newRecordedFile ?: existingFile
        if (!isRecording && activeClip != null && activeClip.exists()) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedButton(
              onClick = {
                if (isPlayingPreview) recorderManager.stopPreview() else recorderManager.playPreview(activeClip)
              },
              modifier = Modifier
                .weight(1f)
                .height(48.dp),
            ) {
              Icon(
                imageVector = if (isPlayingPreview) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = null,
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(if (isPlayingPreview) "Stop" else "Play Voice")
            }

            IconButton(
              onClick = {
                recorderManager.stopPreview()
                if (newRecordedFile != null) {
                  newRecordedFile?.delete()
                  newRecordedFile = null
                } else {
                  onDeleteExisting()
                  onDismiss()
                }
              },
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete custom pronunciation",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        }

        val saveReady = newRecordedFile?.takeIf { !isRecording && it.exists() && it.length() > 0L }
        if (saveReady != null) {
          Button(
            onClick = {
              onSaveRecording(saveReady)
              recorderManager.release()
              onDismiss()
            },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("pron_save_button"),
          ) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondary)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Save Custom Pronunciation", color = MaterialTheme.colorScheme.onSecondary)
          }
        }
      }
    }
  }
}

@Composable
fun PhotoPreviewDialog(
  photo: GalleryPhotoEntity,
  onSpeakOutLoud: (GalleryPhotoEntity) -> Unit,
  onSharePhoto: (GalleryPhotoEntity) -> Unit,
  onDressUpPhoto: (GalleryPhotoEntity) -> Unit = {},
  onDownloadPng: (GalleryPhotoEntity) -> Unit,
  onDelete: (GalleryPhotoEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(28.dp),
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = stringResource(R.string.photo_preview_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = "Close preview")
          }
        }

        Image(
          painter = rememberAsyncImagePainter(model = File(photo.imagePath)),
          contentDescription = photo.sentence,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF12111A)),
        )

        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = photo.sentence,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(14.dp),
          )
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Button(
            onClick = { onSpeakOutLoud(photo) },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("preview_speak_button"),
          ) {
            Icon(
              Icons.AutoMirrored.Rounded.VolumeUp,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSecondary,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.speak_out_loud),
              color = MaterialTheme.colorScheme.onSecondary,
              maxLines = 1,
            )
          }

          Button(
            onClick = { onSharePhoto(photo) },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("preview_share_button"),
          ) {
            Icon(
              Icons.Rounded.Share,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onTertiary,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Share",
              color = MaterialTheme.colorScheme.onTertiary,
              maxLines = 1,
            )
          }
        }

        Button(
          onClick = { onDressUpPhoto(photo) },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("dress_up_photo_button"),
        ) {
          Icon(
            Icons.Rounded.Checkroom,
            contentDescription = null,
            tint = Color.White,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Fit Clothes on This Photo",
            color = Color.White,
            maxLines = 1,
          )
        }

        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedButton(
            onClick = { onDownloadPng(photo) },
            modifier = Modifier
              .height(48.dp)
              .testTag("preview_download_button"),
          ) {
            Icon(Icons.Rounded.Download, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.save_to_device))
          }

          TextButton(onClick = { onDelete(photo) }) {
            Icon(
              Icons.Rounded.DeleteOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Delete", color = MaterialTheme.colorScheme.error)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineGallerySheet(
  photos: List<GalleryPhotoEntity>,
  onSelectPhoto: (GalleryPhotoEntity) -> Unit,
  onDressUpPhoto: (GalleryPhotoEntity) -> Unit = {},
  onSpeakPhoto: (GalleryPhotoEntity) -> Unit,
  onSharePhoto: (GalleryPhotoEntity) -> Unit,
  onDownloadPhoto: (GalleryPhotoEntity) -> Unit,
  onDeletePhoto: (GalleryPhotoEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val formatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 18.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 12.dp),
      ) {
        Column {
          Text(
            text = stringResource(R.string.gallery_title),
            style = MaterialTheme.typography.headlineSmall,
          )
          Text(
            text = "${photos.size} saved offline • ${stringResource(R.string.studio_byline)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close gallery")
        }
      }

      if (photos.isEmpty()) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .fillMaxWidth()
            .height(240.dp),
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
              imageVector = Icons.Rounded.PhotoLibrary,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(48.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = "No AR photos yet",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "Place 2D items on stage and tap the shutter button!",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      } else {
        LazyVerticalGrid(
          columns = GridCells.Fixed(2),
          contentPadding = PaddingValues(bottom = 20.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(440.dp),
        ) {
          items(photos, key = { it.id }) { photo ->
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(18.dp),
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
              modifier = Modifier.clickable { onSelectPhoto(photo) },
            ) {
              Column {
                Image(
                  painter = rememberAsyncImagePainter(model = File(photo.imagePath)),
                  contentDescription = photo.sentence,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
                )
                Column(modifier = Modifier.padding(10.dp)) {
                  Text(
                    text = photo.sentence,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = formatter.format(Date(photo.createdAt)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  OutlinedButton(
                    onClick = { onDressUpPhoto(photo) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(48.dp)
                      .testTag("gallery_dress_up_${photo.id}"),
                  ) {
                    Icon(
                      Icons.Rounded.Checkroom,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Fit Clothes", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                  }
                  Spacer(modifier = Modifier.height(2.dp))
                  Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    IconButton(onClick = { onSpeakPhoto(photo) }) {
                      Icon(
                        Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Speak description",
                        tint = MaterialTheme.colorScheme.secondary,
                      )
                    }
                    IconButton(onClick = { onSharePhoto(photo) }) {
                      Icon(
                        Icons.Rounded.Share,
                        contentDescription = "Share photo",
                        tint = MaterialTheme.colorScheme.tertiary,
                      )
                    }
                    IconButton(onClick = { onDownloadPhoto(photo) }) {
                      Icon(
                        Icons.Rounded.Download,
                        contentDescription = "Download PNG",
                        tint = Color.White,
                      )
                    }
                    IconButton(onClick = { onDeletePhoto(photo) }) {
                      Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete photo",
                        tint = MaterialTheme.colorScheme.error,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun NewCategoryDialog(
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var name by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Create Category") },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Category Name") },
        placeholder = { Text("e.g. Toys, Food, Sports") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.isNotBlank()) {
            onConfirm(name.trim())
            onDismiss()
          }
        },
        enabled = name.isNotBlank(),
      ) {
        Text("Create")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
fun ManageCategoriesDialog(
  categories: List<CategoryEntity>,
  catalogItems: List<CatalogItem>,
  onDeleteCategory: (String) -> Unit,
  onRestoreDefaults: () -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(24.dp),
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(20.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Manage Categories",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = "Close category manager")
          }
        }

        if (categories.isEmpty()) {
          Text(
            text = "No categories present. Add a new one or restore defaults.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(260.dp),
          ) {
            items(categories, key = { it.name }) { cat ->
              val count = catalogItems.count { it.category == cat.name }
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(cat.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                      text = "$count item(s)",
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(
                    onClick = { onDeleteCategory(cat.name) },
                    modifier = Modifier.testTag("delete_category_${cat.name}"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.DeleteOutline,
                      contentDescription = "Remove ${cat.name} category",
                      tint = MaterialTheme.colorScheme.error,
                    )
                  }
                }
              }
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          TextButton(
            onClick = onRestoreDefaults,
            modifier = Modifier.testTag("restore_default_categories_button"),
          ) {
            Text("Restore Defaults")
          }
          Button(onClick = onDismiss) {
            Text("Done")
          }
        }
      }
    }
  }
}

@Composable
fun CameraPermissionOnboardingCard(
  onEnableCamera: () -> Unit,
  onTryDemoMode: () -> Unit,
  onUploadBackground: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = Color(0xE8161422),
    shape = RoundedCornerShape(24.dp),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 24.dp),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.padding(22.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.CameraAlt,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(40.dp),
      )
      Text(
        text = stringResource(R.string.camera_permission_title),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
        color = Color.White,
      )
      Text(
        text = stringResource(R.string.camera_permission_body),
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        color = Color(0xFFCBC8DE),
      )
      Button(
        onClick = onEnableCamera,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("enable_camera_button"),
      ) {
        Icon(Icons.Rounded.CameraAlt, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.enable_camera_cta))
      }
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = onTryDemoMode,
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("try_demo_mode_button"),
        ) {
          Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Scenes", maxLines = 1)
        }
        OutlinedButton(
          onClick = onUploadBackground,
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("upload_bg_photo_button"),
        ) {
          Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Photo", maxLines = 1)
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DefaultBackgroundsSheet(
  selectedBackgroundId: String,
  isDemoModeActive: Boolean,
  onSelectBackground: (DefaultBackground) -> Unit,
  onUploadOwnPhoto: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val backgrounds = BuiltInBackgrounds.backgrounds

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 18.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Scene Backgrounds",
            style = MaterialTheme.typography.headlineSmall,
          )
          Text(
            text = "Choose a built-in stage scene or upload your own photo",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close backgrounds picker")
        }
      }

      LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 8.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(360.dp),
      ) {
        items(backgrounds, key = { it.id }) { bg ->
          val isSelected = isDemoModeActive && bg.id == selectedBackgroundId
          Surface(
            onClick = {
              onSelectBackground(bg)
              onDismiss()
            },
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
              width = if (isSelected) 2.5.dp else 1.dp,
              color = if (isSelected) MaterialTheme.colorScheme.tertiary else Color.White.copy(alpha = 0.1f),
            ),
            modifier = Modifier.testTag("default_bg_${bg.id}"),
          ) {
            Box {
              Column {
                Image(
                  painter = painterResource(id = bg.drawableResId),
                  contentDescription = bg.title,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
                )
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                  Text(
                    text = bg.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = bg.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              if (isSelected) {
                Surface(
                  color = MaterialTheme.colorScheme.tertiary,
                  shape = RoundedCornerShape(50),
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Active background",
                    tint = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier
                      .padding(4.dp)
                      .size(16.dp),
                  )
                }
              }
            }
          }
        }
      }

      OutlinedButton(
        onClick = {
          onDismiss()
          onUploadOwnPhoto()
        },
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("backgrounds_upload_custom_button"),
      ) {
        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Upload Own Background Photo")
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}
