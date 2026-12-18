package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.VoiceRecorderManager
import com.example.data.local.CategoryEntity
import com.example.graphics.BitmapUtils
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCustomItemSheet(
  categories: List<CategoryEntity>,
  initialCategory: String,
  onDismiss: () -> Unit,
  onAddCategory: (String) -> Unit,
  onSaveItem: (name: String, category: String, bitmap: Bitmap, recordedTempFile: File?) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var rawBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var processedBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var removeWhiteBg by remember { mutableStateOf(true) }
  var isProcessingImage by remember { mutableStateOf(false) }

  var itemName by remember { mutableStateOf("") }
  var selectedCategory by remember {
    mutableStateOf(
      if (initialCategory == "All" || initialCategory.isBlank()) {
        categories.firstOrNull()?.name ?: "Clothes"
      } else {
        initialCategory
      }
    )
  }
  var showInlineNewCategory by remember { mutableStateOf(false) }
  var newCategoryDraft by remember { mutableStateOf("") }

  // Voice recording state
  val recorderManager = remember { VoiceRecorderManager(context) }
  val isRecording by recorderManager.isRecording.collectAsStateWithLifecycle()
  val elapsedSeconds by recorderManager.elapsedSeconds.collectAsStateWithLifecycle()
  val isPlayingPreview by recorderManager.isPlayingPreview.collectAsStateWithLifecycle()
  var recordedFile by remember { mutableStateOf<File?>(null) }
  var savedSubmitted by remember { mutableStateOf(false) }
  var micPermissionDenied by remember { mutableStateOf(false) }

  DisposableEffect(Unit) {
    onDispose {
      recorderManager.release()
      if (!savedSubmitted) {
        recordedFile?.delete()
      }
    }
  }

  // Reprocess cutout whenever rawBitmap or toggle changes
  LaunchedEffect(rawBitmap, removeWhiteBg) {
    val src = rawBitmap ?: return@LaunchedEffect
    isProcessingImage = true
    processedBitmap = withContext(Dispatchers.Default) {
      if (removeWhiteBg) BitmapUtils.removeWhiteBackground(src) else src
    }
    isProcessingImage = false
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val loaded = withContext(Dispatchers.IO) {
          BitmapUtils.loadSampledBitmap(context, uri, maxDimension = 960)
        }
        rawBitmap = loaded
      }
    }
  }

  val startVoiceRecord = {
    val tempFile = File(context.cacheDir, "temp_voice_${System.currentTimeMillis()}.m4a")
    recordedFile?.delete()
    recordedFile = null
    val ok = recorderManager.startRecording(tempFile, maxSeconds = 10) {
      recordedFile = tempFile.takeIf { it.exists() && it.length() > 0L }
    }
    if (ok) {
      recordedFile = tempFile
    }
  }

  val micPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      micPermissionDenied = false
      startVoiceRecord()
    } else {
      micPermissionDenied = true
    }
  }

  ModalBottomSheet(
    onDismissRequest = {
      recorderManager.release()
      onDismiss()
    },
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = stringResource(R.string.add_image_title),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )

      // Image picker + checkerboard cutout preview
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .fillMaxWidth()
          .height(180.dp)
          .clip(RoundedCornerShape(20.dp))
          .drawBehind {
            val tile = 16.dp.toPx()
            val cols = (size.width / tile).toInt() + 1
            val rows = (size.height / tile).toInt() + 1
            for (r in 0..rows) {
              for (c in 0..cols) {
                val dark = (r + c) % 2 == 0
                drawRect(
                  color = if (dark) Color(0xFF232033) else Color(0xFF2D2A40),
                  topLeft = Offset(c * tile, r * tile),
                  size = Size(tile, tile),
                )
              }
            }
          }
          .clickable {
            photoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          }
          .testTag("pick_custom_image_area"),
      ) {
        val displayBmp = processedBitmap
        if (displayBmp != null) {
          Image(
            bitmap = displayBmp.asImageBitmap(),
            contentDescription = "Custom 2D item preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxSize()
              .padding(12.dp),
          )
        } else {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
              imageVector = Icons.Rounded.AddPhotoAlternate,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(40.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Tap to pick PNG, JPG, or WebP",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // White background removal toggle
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoFixHigh,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Remove Light Background",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = if (isProcessingImage) "Processing cutout..." else "Auto-clean white backgrounds",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = removeWhiteBg,
            onCheckedChange = { removeWhiteBg = it },
            modifier = Modifier.testTag("remove_bg_switch"),
          )
        }
      }

      // Editable English Name
      OutlinedTextField(
        value = itemName,
        onValueChange = { itemName = it },
        label = { Text("English Vocabulary Name") },
        placeholder = { Text("e.g. Winter Coat, Toy Robot") },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("custom_item_name_input"),
      )

      // Category Picker & Inline Category Creation
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Category",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(categories, key = { it.name }) { cat ->
            FilterChip(
              selected = selectedCategory == cat.name,
              onClick = { selectedCategory = cat.name },
              label = { Text(cat.name) },
            )
          }
          item {
            FilterChip(
              selected = showInlineNewCategory,
              onClick = { showInlineNewCategory = !showInlineNewCategory },
              label = { Text("New") },
              leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
          }
        }
        if (showInlineNewCategory) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = newCategoryDraft,
              onValueChange = { newCategoryDraft = it },
              label = { Text("New category name") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            Button(
              onClick = {
                val trimmed = newCategoryDraft.trim()
                if (trimmed.isNotEmpty()) {
                  onAddCategory(trimmed)
                  selectedCategory = trimmed
                  newCategoryDraft = ""
                  showInlineNewCategory = false
                }
              }
            ) {
              Text("Add")
            }
          }
        }
      }

      // Built-in Microphone Recorder (up to 10s)
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Custom Pronunciation (Optional)",
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = "Record up to 10s, or use built-in English voice",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (isRecording) {
              Text(
                text = "${String.format("%.1f", elapsedSeconds)}s / 10s",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }

          if (isRecording) {
            LinearProgressIndicator(
              progress = { (elapsedSeconds / 10f).coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth(),
              color = MaterialTheme.colorScheme.primary,
            )
          }

          if (micPermissionDenied) {
            Text(
              text = "Microphone permission is required to record custom voice clips.",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.error,
            )
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Button(
              onClick = {
                if (isRecording) {
                  recordedFile = recorderManager.stopRecording()
                } else {
                  val hasMic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                  ) == PackageManager.PERMISSION_GRANTED
                  if (hasMic) {
                    startVoiceRecord()
                  } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                  }
                }
              },
              colors = ButtonDefaults.buttonColors(
                containerColor = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
              ),
              modifier = Modifier.testTag("record_voice_button"),
            ) {
              Icon(
                imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(if (isRecording) "Stop" else if (recordedFile != null) "Re-record" else "Record")
            }

            val clip = recordedFile
            if (!isRecording && clip != null && clip.exists()) {
              OutlinedButton(
                onClick = {
                  if (isPlayingPreview) recorderManager.stopPreview() else recorderManager.playPreview(clip)
                },
                modifier = Modifier.testTag("play_voice_preview_button"),
              ) {
                Icon(
                  imageVector = if (isPlayingPreview) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isPlayingPreview) "Stop" else "Preview")
              }

              IconButton(
                onClick = {
                  recorderManager.stopPreview()
                  clip.delete()
                  recordedFile = null
                },
                modifier = Modifier.testTag("delete_voice_preview_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DeleteOutline,
                  contentDescription = "Delete voice recording",
                  tint = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }
      }

      // Save Action
      val canSave = processedBitmap != null && itemName.isNotBlank() && !isRecording && !isProcessingImage
      Button(
        onClick = {
          val bmp = processedBitmap ?: return@Button
          savedSubmitted = true
          onSaveItem(itemName.trim(), selectedCategory, bmp, recordedFile)
          onDismiss()
        },
        enabled = canSave,
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("save_custom_item_button"),
      ) {
        Icon(Icons.Rounded.Check, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Add to Stage", style = MaterialTheme.typography.titleMedium)
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}
