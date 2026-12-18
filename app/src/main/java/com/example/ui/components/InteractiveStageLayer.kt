package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.model.PlacedItem
import com.example.graphics.BitmapUtils
import com.example.graphics.ItemArtworkRenderer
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
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val baseSizeDp = remember(stageSize, density) {
    if (stageSize.width > 0) {
      with(density) { (stageSize.width * 0.36f).toDp() }
    } else {
      140.dp
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .pointerInput(Unit) {
        detectTapGestures { onSelectItem(null) }
      }
  ) {
    placedItems.sortedBy { it.zIndex }.forEach { item ->
      val isSelected = item.instanceId == selectedInstanceId
      val currentStageSize by rememberUpdatedState(stageSize)
      val onTransform by rememberUpdatedState(onTransformItem)
      val onSelect by rememberUpdatedState(onSelectItem)

      val itemBitmap by produceState<android.graphics.Bitmap?>(
        initialValue = null,
        key1 = item.catalogItem.id,
        key2 = item.colorSwatch.colorHex,
      ) {
        value = withContext(Dispatchers.Default) {
          if (item.catalogItem.builtInKey != null) {
            ItemArtworkRenderer.getBuiltInBitmap(
              key = item.catalogItem.builtInKey,
              colorHex = item.colorSwatch.colorHex,
              sizePx = 480,
            )
          } else if (item.catalogItem.customImagePath != null) {
            BitmapUtils.loadBitmapFromFile(item.catalogItem.customImagePath)
          } else {
            null
          }
        }
      }

      val centerOffsetX = (item.normX * stageSize.width).roundToInt()
      val centerOffsetY = (item.normY * stageSize.height).roundToInt()

      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .align(Alignment.Center)
          .zIndex(item.zIndex.toFloat())
          .offset { IntOffset(centerOffsetX, centerOffsetY) }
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
          )
          .pointerInput(item.instanceId) {
            detectTapGestures {
              onSelect(item.instanceId)
            }
          }
          .pointerInput(item.instanceId) {
            detectTransformGestures(panZoomLock = false) { _, pan, zoom, rotation ->
              val w = currentStageSize.width.coerceAtLeast(1).toFloat()
              val h = currentStageSize.height.coerceAtLeast(1).toFloat()
              onSelect(item.instanceId)
              onTransform(
                item.instanceId,
                pan.x / w,
                pan.y / h,
                zoom,
                rotation,
              )
            }
          }
          .testTag("placed_item_${item.catalogItem.id}"),
      ) {
        val bmp = itemBitmap
        if (bmp != null) {
          val colorFilter = if (item.catalogItem.isCustom && !item.colorSwatch.isNatural) {
            ColorFilter.tint(item.colorSwatch.composeColor, BlendMode.Modulate)
          } else {
            null
          }
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = item.vocabularyPhrase(),
            contentScale = ContentScale.Fit,
            colorFilter = colorFilter,
            modifier = Modifier
              .fillMaxSize()
              .padding(6.dp),
          )
        }
      }

      // Non-flipped selection badge anchored near the top of the item
      if (isSelected) {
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
            text = item.vocabularyPhrase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }
    }
  }
}
