package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.local.GalleryPhotoEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PhotoPreviewDialog(
  photo: GalleryPhotoEntity,
  onSpeakOutLoud: (String) -> Unit,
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
            onClick = { onSpeakOutLoud(photo.sentence) },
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
            onClick = { onDownloadPng(photo) },
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("preview_download_button"),
          ) {
            Icon(Icons.Rounded.Download, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.save_to_device),
              maxLines = 1,
            )
          }
        }

        Row(
          horizontalArrangement = Arrangement.End,
          modifier = Modifier.fillMaxWidth(),
        ) {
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
  onSpeakPhoto: (GalleryPhotoEntity) -> Unit,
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
          Text("Demo Mode", maxLines = 1)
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
