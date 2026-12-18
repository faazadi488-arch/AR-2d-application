package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.zIndex
import com.example.data.model.PlacedItem
import com.example.graphics.ItemArtworkRenderer
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun InteractiveStageLayer(
  placedItems: List<PlacedItem>,
  selectedInstanceId: String?,
  stageSize: IntSize,
  onSelectItem: (String?) -> Unit,
  onTransformItem: (instanceId: String, deltaNormX: Float, deltaNormY: Float, zoomFactor: Float, rotationDelta: Float) -> Unit,
  onRemoveItem: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val baseSizeDp = remember(stageSize, density) {
    if (stageSize.width > 0) {
      with(density) { (stageSize.width * 0.38f).toDp() }
    } else {
      148.dp
    }
  }

  val currentSelectedId by rememberUpdatedState(selectedInstanceId)
  val currentStageSize by rememberUpdatedState(stageSize)
  val onTransformState by rememberUpdatedState(onTransformItem)

  Box(
    modifier = modifier
      .fillMaxSize()
      .pointerInput(Unit) {
        detectTapGestures { onSelectItem(null) }
      }
      .pointerInput(Unit) {
        awaitEachGesture {
          awaitFirstDown(requireUnconsumed = false)
          var pastTouchSlop = false
          val touchSlop = viewConfiguration.touchSlop
          var zoomAccum = 1f
          var rotationAccum = 0f

          do {
            val event = awaitPointerEvent()
            val activePointers = event.changes.count { it.pressed }
            val selId = currentSelectedId
            if (activePointers >= 2 && selId != null) {
              val zoomChange = event.calculateZoom()
              val rotationChange = event.calculateRotation()
              val panChange = event.calculatePan()

              if (!pastTouchSlop) {
                zoomAccum *= zoomChange
                rotationAccum += rotationChange
                val centroidSize = event.calculateCentroidSize(useCurrent = false)
                val zoomMotion = abs(1 - zoomAccum) * centroidSize
                val rotationMotion = abs(rotationAccum) * kotlin.math.PI.toFloat() * centroidSize / 180f
                if (zoomMotion > touchSlop || rotationMotion > touchSlop || panChange.getDistance() > touchSlop) {
                  pastTouchSlop = true
                }
              }

              if (pastTouchSlop) {
                val w = currentStageSize.width.coerceAtLeast(1).toFloat()
                val h = currentStageSize.height.coerceAtLeast(1).toFloat()
                onTransformState(
                  selId,
                  panChange.x / w,
                  panChange.y / h,
                  zoomChange,
                  rotationChange,
                )
                event.changes.forEach { if (it.positionChanged()) it.consume() }
              }
            }
          } while (event.changes.any { it.pressed })
        }
      }
  ) {
    placedItems.sortedBy { it.zIndex }.forEach { item ->
      val isSelected = item.instanceId == selectedInstanceId
      val onSelect by rememberUpdatedState(onSelectItem)

      val itemBitmap by produceState<android.graphics.Bitmap?>(
        initialValue = null,
        key1 = item.catalogItem.id,
        key2 = item.colorSwatch.id,
      ) {
        value = withContext(Dispatchers.Default) {
          ItemArtworkRenderer.resolveItemBitmap(
            context = context,
            item = item.catalogItem,
            swatch = item.colorSwatch,
            sizePx = 480,
          )
        }
      }

      val centerOffsetX = (item.normX * stageSize.width).roundToInt()
      val centerOffsetY = (item.normY * stageSize.height).roundToInt()
      val touchBoxDp = max(baseSizeDp * item.scale + 48.dp, 188.dp)

      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .align(Alignment.Center)
          .zIndex(item.zIndex.toFloat())
          .offset { IntOffset(centerOffsetX, centerOffsetY) }
          .size(touchBoxDp)
          .pointerInput(item.instanceId) {
            awaitEachGesture {
              awaitFirstDown(requireUnconsumed = false)
              var moved = false
              var zoomAccum = 1f
              var rotationAccum = 0f
              var panAccumX = 0f
              var panAccumY = 0f
              val touchSlop = viewConfiguration.touchSlop
              var selectedThisGesture = false
              var canceled = false

              do {
                val event = awaitPointerEvent()
                canceled = event.changes.any { it.isConsumed }
                if (!canceled) {
                  val zoomChange = event.calculateZoom()
                  val rotationChange = event.calculateRotation()
                  val panChange = event.calculatePan()

                  if (!moved) {
                    zoomAccum *= zoomChange
                    rotationAccum += rotationChange
                    panAccumX += panChange.x
                    panAccumY += panChange.y
                    val centroidSize = event.calculateCentroidSize(useCurrent = false)
                    val zoomMotion = abs(1 - zoomAccum) * centroidSize
                    val rotMotion = abs(rotationAccum) * kotlin.math.PI.toFloat() * centroidSize / 180f
                    val panDist = kotlin.math.hypot(panAccumX, panAccumY)
                    if (zoomMotion > touchSlop || rotMotion > touchSlop || panDist > touchSlop) {
                      moved = true
                      if (!selectedThisGesture) {
                        onSelect(item.instanceId)
                        selectedThisGesture = true
                      }
                    }
                  }

                  if (moved) {
                    val w = currentStageSize.width.coerceAtLeast(1).toFloat()
                    val h = currentStageSize.height.coerceAtLeast(1).toFloat()
                    if (rotationChange != 0f || zoomChange != 1f || panChange != androidx.compose.ui.geometry.Offset.Zero) {
                      onTransformState(
                        item.instanceId,
                        panChange.x / w,
                        panChange.y / h,
                        zoomChange,
                        rotationChange,
                      )
                    }
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                  } else if (!event.changes.any { it.pressed }) {
                    event.changes.forEach { it.consume() }
                    onSelect(item.instanceId)
                  }
                }
              } while (!canceled && event.changes.any { it.pressed })
            }
          }
          .testTag("placed_item_${item.catalogItem.id}"),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(baseSizeDp)
            .graphicsLayer {
              scaleX = item.scale * (if (item.isFlippedH) -1f else 1f)
              scaleY = item.scale
              rotationZ = item.rotationDeg
            }
            .then(
              if (isSelected) {
                Modifier.border(
                  width = (2.dp / item.scale.coerceAtLeast(0.5f)),
                  color = MaterialTheme.colorScheme.tertiary,
                  shape = RoundedCornerShape(16.dp),
                )
              } else {
                Modifier
              }
            ),
        ) {
          val bmp = itemBitmap
          if (bmp != null) {
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = item.vocabularyPhrase(),
              contentScale = ContentScale.Fit,
              modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            )
          }
        }
      }

      if (isSelected) {
        // Vocabulary label pill
        Surface(
          color = Color(0xD9161422),
          shape = RoundedCornerShape(50),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)),
          modifier = Modifier
            .align(Alignment.Center)
            .zIndex(item.zIndex + 0.5f)
            .offset {
              val halfH = with(density) { (baseSizeDp.toPx() * item.scale) / 2f }
              IntOffset(centerOffsetX, (centerOffsetY - halfH - 28f).roundToInt())
            },
        ) {
          Text(
            text = "${item.vocabularyPhrase()} • ${String.format("%.1f", item.scale)}x",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }

        // Large, prominent 48dp touch-target Remove button at the top-right corner of the item
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .align(Alignment.Center)
            .zIndex(item.zIndex + 0.8f)
            .offset {
              val halfW = with(density) { (baseSizeDp.toPx() * item.scale) / 2f }
              val halfH = with(density) { (baseSizeDp.toPx() * item.scale) / 2f }
              IntOffset((centerOffsetX + halfW).roundToInt(), (centerOffsetY - halfH).roundToInt())
            }
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable { onRemoveItem(item.instanceId) }
            .padding(6.dp)
            .testTag("stage_remove_item_button"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.error)
              .border(2.dp, Color.White, CircleShape),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Remove ${item.catalogItem.name} from picture",
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}
