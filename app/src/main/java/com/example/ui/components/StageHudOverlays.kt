package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.model.CatalogItem
import com.example.data.model.ColorSwatch
import com.example.data.model.PlacedItem
import com.example.data.model.StageBackgroundMode
import com.example.data.model.StudioColors
import com.example.data.model.ViewportMode
import com.example.data.model.VocabularySentenceBuilder
import com.example.graphics.ItemArtworkRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun TopVocabularyBanner(
  selectedItem: PlacedItem?,
  placedItems: List<PlacedItem>,
  isSpeaking: Boolean,
  onSpeakBanner: () -> Unit,
  onSpeakScene: () -> Unit,
  onOpenPronunciation: (CatalogItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val pulseTransition = rememberInfiniteTransition(label = "speakPulse")
  val pulseScale by pulseTransition.animateFloat(
    initialValue = 1f,
    targetValue = if (isSpeaking) 1.15f else 1f,
    animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
    label = "pulseScale",
  )

  val primaryText = selectedItem?.vocabularyPhrase()
    ?: if (placedItems.isEmpty()) "Tap an item below to place" else "${placedItems.size} items on stage"
  val subtitleText = if (placedItems.isNotEmpty()) {
    VocabularySentenceBuilder.buildSceneSentence(placedItems)
  } else {
    "${stringResource(R.string.app_name)} • ${stringResource(R.string.studio_byline)}"
  }

  Surface(
    color = Color(0xCC161422),
    shape = RoundedCornerShape(22.dp),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
    tonalElevation = 6.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
    ) {
      FilledIconButton(
        onClick = onSpeakBanner,
        colors = IconButtonDefaults.filledIconButtonColors(
          containerColor = if (isSpeaking) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
          contentColor = Color.White,
        ),
        modifier = Modifier
          .scale(pulseScale)
          .testTag("speak_banner_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
          contentDescription = "Speak vocabulary phrase",
        )
      }

      Spacer(modifier = Modifier.width(10.dp))

      Column(
        modifier = Modifier
          .weight(1f)
          .clickable(onClick = onSpeakBanner),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = primaryText,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (selectedItem?.catalogItem?.customAudioPath != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
              imageVector = Icons.Rounded.Mic,
              contentDescription = "Custom voice clip",
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(16.dp),
            )
          }
        }
        Text(
          text = subtitleText,
          style = MaterialTheme.typography.labelMedium,
          color = Color(0xFFCBC8DE),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (selectedItem != null) {
        IconButton(
          onClick = { onOpenPronunciation(selectedItem.catalogItem) },
          modifier = Modifier.testTag("banner_record_pronunciation_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Mic,
            contentDescription = "Record custom pronunciation",
            tint = if (selectedItem.catalogItem.customAudioPath != null) {
              MaterialTheme.colorScheme.secondary
            } else {
              Color.White
            },
          )
        }
      }

      if (placedItems.isNotEmpty()) {
        Surface(
          onClick = onSpeakScene,
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("read_scene_button"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.RecordVoiceOver,
              contentDescription = "Read full sentence",
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = stringResource(R.string.speak_sentence_label),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
      }
    }
  }
}

@Composable
fun StageUtilityRail(
  stageMode: StageBackgroundMode,
  viewportMode: ViewportMode,
  zoomRatio: Float,
  hasPlacedItems: Boolean,
  autoFitEnabled: Boolean = false,
  isPersonDetected: Boolean = false,
  isAnalyzingPhotoPose: Boolean = false,
  onToggleAutoFit: () -> Unit = {},
  onFitAllWearables: () -> Unit = {},
  onCaptureRawPhoto: () -> Unit = {},
  onHideMenus: () -> Unit,
  onToggleCameraFacing: () -> Unit,
  onToggleViewport: () -> Unit,
  onZoomChange: (Float) -> Unit,
  onSwitchToCamera: () -> Unit,
  onSwitchToDemo: () -> Unit,
  onPickBackgroundPhoto: () -> Unit,
  onOpenSharePack: () -> Unit,
  onClearStage: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showStageTools by remember { mutableStateOf(false) }

  Column(
    horizontalAlignment = Alignment.End,
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      // Left compact capsule: Stage background source
      Surface(
        color = Color(0xCC161422),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 2.dp),
        ) {
          IconButton(
            onClick = onSwitchToCamera,
            modifier = Modifier.testTag("mode_camera_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.CameraAlt,
              contentDescription = "Live Camera Mode",
              tint = if (stageMode == StageBackgroundMode.CAMERA) MaterialTheme.colorScheme.primary else Color(0xFFA09DB8),
            )
          }
          IconButton(
            onClick = onSwitchToDemo,
            modifier = Modifier.testTag("mode_demo_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = "Scene Backgrounds",
              tint = if (stageMode == StageBackgroundMode.DEMO) MaterialTheme.colorScheme.tertiary else Color(0xFFA09DB8),
            )
          }
          IconButton(
            onClick = onPickBackgroundPhoto,
            modifier = Modifier.testTag("mode_bg_photo_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.AddPhotoAlternate,
              contentDescription = "Upload Background Photo",
              tint = if (stageMode == StageBackgroundMode.CUSTOM_PHOTO) MaterialTheme.colorScheme.secondary else Color(0xFFA09DB8),
            )
          }
        }
      }

      // Right compact capsule: Flip, Zoom/Stage tools, Share, Hide menus
      Surface(
        color = Color(0xCC161422),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 2.dp),
        ) {
          if (stageMode == StageBackgroundMode.CAMERA) {
            IconButton(
              onClick = onToggleCameraFacing,
              modifier = Modifier.testTag("flip_camera_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.FlipCameraAndroid,
                contentDescription = "Flip front or back camera",
                tint = Color.White,
              )
            }
          }

          IconButton(
            onClick = onToggleAutoFit,
            modifier = Modifier.testTag("auto_fit_toggle_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.AccessibilityNew,
              contentDescription = if (autoFitEnabled) "Turn off Auto-Fit to body" else "Turn on Auto-Fit to body",
              tint = if (autoFitEnabled) MaterialTheme.colorScheme.secondary else Color.White,
            )
          }

          IconButton(
            onClick = { showStageTools = !showStageTools },
            modifier = Modifier.testTag("zoom_toggle_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Tune,
              contentDescription = "Stage zoom, fit, and clear controls",
              tint = if (showStageTools || zoomRatio != 1.0f || viewportMode == ViewportMode.WIDE_FIT) {
                MaterialTheme.colorScheme.secondary
              } else {
                Color.White
              },
            )
          }

          IconButton(
            onClick = onOpenSharePack,
            modifier = Modifier.testTag("share_pack_rail_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Share,
              contentDescription = "Share creations or import packs",
              tint = MaterialTheme.colorScheme.tertiary,
            )
          }

          IconButton(
            onClick = onHideMenus,
            modifier = Modifier.testTag("hide_menus_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.VisibilityOff,
              contentDescription = "Hide menus",
              tint = Color.White,
            )
          }
        }
      }
    }

    AnimatedVisibility(visible = autoFitEnabled) {
      val pillText = when {
        isAnalyzingPhotoPose -> "Scanning person…"
        isPersonDetected -> "Body detected • Tap to re-fit"
        else -> "Point at a person to fit clothes"
      }
      val pillTint = if (isPersonDetected) {
        MaterialTheme.colorScheme.secondary
      } else {
        Color(0xFFCBC8DE)
      }
      Surface(
        onClick = onFitAllWearables,
        enabled = isPersonDetected,
        color = Color(0xCC161422),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, pillTint.copy(alpha = 0.45f)),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("auto_fit_status_pill"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
          Box(
            modifier = Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(if (isPersonDetected) MaterialTheme.colorScheme.secondary else Color(0xFF94A3B8)),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = pillText,
            style = MaterialTheme.typography.labelMedium,
            color = pillTint,
          )
        }
      }
    }

    AnimatedVisibility(visible = showStageTools) {
      Surface(
        color = Color(0xE6161422),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier.width(264.dp),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Camera Zoom", style = MaterialTheme.typography.labelLarge, color = Color.White)
            Text(
              "${String.format("%.1f", zoomRatio)}x",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.secondary,
            )
          }
          Slider(
            value = zoomRatio,
            onValueChange = onZoomChange,
            valueRange = 0.5f..3.0f,
            colors = SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.secondary,
              activeTrackColor = MaterialTheme.colorScheme.secondary,
            ),
          )
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            listOf(0.5f, 1.0f, 2.0f, 3.0f).forEach { preset ->
              Surface(
                onClick = { onZoomChange(preset) },
                color = if (kotlin.math.abs(zoomRatio - preset) < 0.1f) {
                  MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                } else {
                  Color.White.copy(alpha = 0.08f)
                },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Text(
                  text = "${preset}x",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
              }
            }
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Surface(
              onClick = onToggleViewport,
              color = Color.White.copy(alpha = 0.09f),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("viewport_toggle_button"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.AspectRatio,
                  contentDescription = null,
                  tint = if (viewportMode == ViewportMode.WIDE_FIT) MaterialTheme.colorScheme.tertiary else Color.White,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (viewportMode == ViewportMode.FILL) "Fill" else "Wide Fit",
                  style = MaterialTheme.typography.labelLarge,
                  color = Color.White,
                )
              }
            }

            if (hasPlacedItems) {
              Surface(
                onClick = {
                  showStageTools = false
                  onClearStage()
                },
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.2f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("clear_stage_button"),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = null,
                    tint = Color(0xFFFF8A9B),
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "Clear",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFFF8A9B),
                  )
                }
              }
            }
          }

          if (stageMode == StageBackgroundMode.CAMERA) {
            Surface(
              onClick = {
                showStageTools = false
                onCaptureRawPhoto()
              },
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("capture_raw_photo_button"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.CameraAlt,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Snap Clean Photo (Fit Later)",
                  style = MaterialTheme.typography.labelLarge,
                  color = Color.White,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun SelectedItemInspector(
  item: PlacedItem,
  onSelectColor: (ColorSwatch) -> Unit,
  onScaleDelta: (Float) -> Unit,
  onRotate: () -> Unit,
  onFlipHorizontal: () -> Unit,
  onDuplicate: () -> Unit,
  onBringToFront: () -> Unit,
  onFitToBody: () -> Unit = {},
  onRecordPronunciation: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val swatches = StudioColors.palette

  Surface(
    color = Color(0xDC181625),
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(10.dp),
        ) {
          Text(
            text = item.colorSwatch.label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(2.dp),
          modifier = Modifier.weight(1f),
        ) {
          items(swatches, key = { it.id }) { swatch ->
            val isActive = swatch.id == item.colorSwatch.id
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable { onSelectColor(swatch) }
                .padding(5.dp)
                .testTag("color_swatch_${swatch.id}"),
            ) {
              Box(
                modifier = Modifier
                  .size(26.dp)
                  .clip(CircleShape)
                  .background(
                    if (swatch.isNatural) {
                      Brush.linearGradient(
                        listOf(Color(0xFFFF6B4A), Color(0xFFFACC15), Color(0xFF2DD4BF))
                      )
                    } else {
                      Brush.linearGradient(listOf(swatch.composeColor, swatch.composeColor))
                    }
                  )
                  .border(
                    width = if (isActive) 2.5.dp else 1.dp,
                    color = if (isActive) Color.White else Color.White.copy(alpha = 0.35f),
                    shape = CircleShape,
                  ),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(2.dp))

      // Single slim row: scrollable transform & voice actions + pinned Delete button on the right
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(2.dp),
          modifier = Modifier.weight(1f),
        ) {
          if (item.catalogItem.isWearable) {
            item {
              IconButton(
                onClick = onFitToBody,
                modifier = Modifier.testTag("fit_item_to_body_button"),
              ) {
                Icon(
                  Icons.Rounded.AccessibilityNew,
                  contentDescription = "Auto-fit item to person",
                  tint = if (item.isBodyTracked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                )
              }
            }
          }
          item {
            IconButton(
              onClick = { onScaleDelta(-0.15f) },
              modifier = Modifier.testTag("scale_down_button"),
            ) {
              Icon(Icons.Rounded.Remove, contentDescription = "Shrink item", tint = Color.White)
            }
          }
          item {
            IconButton(
              onClick = { onScaleDelta(0.15f) },
              modifier = Modifier.testTag("scale_up_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "Enlarge item", tint = Color.White)
            }
          }
          item {
            IconButton(
              onClick = onRotate,
              modifier = Modifier.testTag("rotate_button"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = "Rotate item 15 degrees", tint = Color.White)
            }
          }
          item {
            IconButton(
              onClick = onFlipHorizontal,
              modifier = Modifier.testTag("flip_h_button"),
            ) {
              Icon(
                Icons.Rounded.Flip,
                contentDescription = "Flip horizontally",
                tint = if (item.isFlippedH) MaterialTheme.colorScheme.secondary else Color.White,
              )
            }
          }
          item {
            IconButton(
              onClick = onBringToFront,
              modifier = Modifier.testTag("bring_front_button"),
            ) {
              Icon(Icons.Rounded.Layers, contentDescription = "Bring to front", tint = Color.White)
            }
          }
          item {
            IconButton(
              onClick = onDuplicate,
              modifier = Modifier.testTag("duplicate_item_button"),
            ) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate item", tint = Color.White)
            }
          }
          item {
            IconButton(
              onClick = onRecordPronunciation,
              modifier = Modifier.testTag("inspector_record_voice_button"),
            ) {
              Icon(
                Icons.Rounded.Mic,
                contentDescription = "Record custom pronunciation",
                tint = if (item.catalogItem.customAudioPath != null) {
                  MaterialTheme.colorScheme.secondary
                } else {
                  MaterialTheme.colorScheme.tertiary
                },
              )
            }
          }
        }

        Spacer(modifier = Modifier.width(6.dp))

        IconButton(
          onClick = onDelete,
          colors = IconButtonDefaults.iconButtonColors(
            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.22f),
            contentColor = Color(0xFFFF8A9B),
          ),
          modifier = Modifier.testTag("delete_item_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Remove item from picture",
            modifier = Modifier.size(22.dp),
          )
        }
      }
    }
  }
}

@Composable
fun BottomStudioDock(
  categories: List<CategoryEntity>,
  selectedCategory: String,
  catalogItems: List<CatalogItem>,
  galleryCount: Int,
  isCapturing: Boolean,
  onSelectCategory: (String) -> Unit,
  onCreateCategoryClick: () -> Unit,
  onManageCategoriesClick: () -> Unit,
  onOpenSharePacks: () -> Unit,
  onPlaceItem: (CatalogItem) -> Unit,
  onDeleteCustomItem: (CatalogItem) -> Unit,
  onOpenGallery: () -> Unit,
  onShutterCapture: () -> Unit,
  onOpenAddCustomItem: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val activeCategoryNames = remember(categories) { categories.map { it.name }.toSet() }
  val filteredItems = remember(catalogItems, selectedCategory, activeCategoryNames) {
    if (selectedCategory == "All") {
      if (activeCategoryNames.isEmpty()) catalogItems else catalogItems.filter { it.category in activeCategoryNames }
    } else {
      catalogItems.filter { it.category == selectedCategory }
    }
  }
  val shutterScale by animateFloatAsState(
    targetValue = if (isCapturing) 0.86f else 1f,
    animationSpec = spring(),
    label = "shutterScale",
  )

  Surface(
    color = Color(0xE014121E),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = 10.dp, bottom = 12.dp),
    ) {
      LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        item(key = "cat_All") {
          FilterChip(
            selected = selectedCategory == "All",
            onClick = { onSelectCategory("All") },
            label = { Text("All") },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primary,
              selectedLabelColor = Color.White,
            ),
          )
        }
        items(categories, key = { it.name }) { cat ->
          FilterChip(
            selected = selectedCategory == cat.name,
            onClick = { onSelectCategory(cat.name) },
            label = { Text(cat.name) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primary,
              selectedLabelColor = Color.White,
            ),
          )
        }
        item(key = "cat_add") {
          FilterChip(
            selected = false,
            onClick = onCreateCategoryClick,
            label = { Text("+ Category") },
            leadingIcon = {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            },
          )
        }
        item(key = "cat_manage") {
          FilterChip(
            selected = false,
            onClick = onManageCategoriesClick,
            label = { Text("Manage") },
            leadingIcon = {
              Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            modifier = Modifier.testTag("manage_categories_chip"),
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(filteredItems, key = { it.id }) { item ->
          CatalogItemTile(
            item = item,
            onClick = { onPlaceItem(item) },
            onDeleteCustom = if (item.isCustom) { { onDeleteCustomItem(item) } } else null,
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp),
      ) {
        Surface(
          onClick = onOpenGallery,
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("open_gallery_button"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          ) {
            BadgedBox(
              badge = {
                if (galleryCount > 0) {
                  Badge(containerColor = MaterialTheme.colorScheme.primary) {
                    Text(galleryCount.toString())
                  }
                }
              }
            ) {
              Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = "Photo Gallery",
                tint = Color.White,
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text("Gallery", style = MaterialTheme.typography.labelLarge, color = Color.White)
          }
        }

        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(68.dp)
            .scale(shutterScale)
            .clip(CircleShape)
            .border(3.5.dp, Color.White, CircleShape)
            .padding(5.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .clickable(enabled = !isCapturing, onClick = onShutterCapture)
            .testTag("shutter_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.CameraAlt,
            contentDescription = "Take AR Photo",
            tint = Color.White,
            modifier = Modifier.size(28.dp),
          )
        }

        Surface(
          onClick = onOpenAddCustomItem,
          color = MaterialTheme.colorScheme.secondaryContainer,
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("add_image_button"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.AddPhotoAlternate,
              contentDescription = "Add Custom 2D Item",
              tint = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Add Item",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CatalogItemTile(
  item: CatalogItem,
  onClick: () -> Unit,
  onDeleteCustom: (() -> Unit)?,
) {
  val context = LocalContext.current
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

  Surface(
    onClick = onClick,
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)),
    modifier = Modifier
      .width(80.dp)
      .testTag("catalog_item_${item.id}"),
  ) {
    Box {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 6.dp, vertical = 8.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.size(48.dp),
        ) {
          val bmp = thumb
          if (bmp != null) {
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = item.name,
              contentScale = ContentScale.Fit,
              modifier = Modifier.size(46.dp),
            )
          }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = item.name,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (item.customAudioPath != null) {
        Icon(
          imageVector = Icons.Rounded.Mic,
          contentDescription = "Has custom voice clip",
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(5.dp)
            .size(13.dp),
        )
      }

      if (onDeleteCustom != null) {
        Box(
          contentAlignment = Alignment.TopEnd,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onDeleteCustom)
            .padding(5.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Delete custom item",
            tint = Color(0xFFFF8A9B),
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
  }
}
