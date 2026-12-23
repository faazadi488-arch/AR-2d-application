package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.SpeechAudioManager
import com.example.data.local.CategoryEntity
import com.example.data.local.GalleryPhotoEntity
import com.example.data.local.StudioDatabase
import com.example.data.local.StudioPackManager
import com.example.data.local.StudioRepository
import com.example.data.model.BuiltInBackgrounds
import com.example.data.model.BuiltInCatalog
import com.example.data.model.CatalogItem
import com.example.data.model.ColorSwatch
import com.example.data.model.DefaultBackground
import com.example.data.model.DetectedBodyPose
import com.example.data.model.PlacedItem
import com.example.data.model.StageBackgroundMode
import com.example.data.model.StudioColors
import com.example.data.model.ViewportMode
import com.example.data.model.VocabularySentenceBuilder
import com.example.graphics.BitmapUtils
import com.example.pose.BodyFitEngine
import com.example.pose.BodyPoseDetectorHelper
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class StudioViewModel(application: Application) : AndroidViewModel(application) {

  private val appContext = application.applicationContext
  private val repository = StudioRepository(StudioDatabase.getInstance(appContext).studioDao())
  val audioManager = SpeechAudioManager(appContext)

  val categories: StateFlow<List<CategoryEntity>> =
    repository.categories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val galleryPhotos: StateFlow<List<GalleryPhotoEntity>> =
    repository.galleryPhotos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val pronunciationMap: StateFlow<Map<String, String>> =
    repository.pronunciations.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

  val catalogItems: StateFlow<List<CatalogItem>> =
    combine(
      repository.customCatalogItems,
      MutableStateFlow(BuiltInCatalog.items),
      pronunciationMap,
    ) { custom, builtIn, pronMap ->
      (custom + builtIn).map { item ->
        val recordedPath = pronMap[item.id] ?: item.customAudioPath
        if (recordedPath != item.customAudioPath) item.copy(customAudioPath = recordedPath) else item
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BuiltInCatalog.items)

  private val _selectedCategory = MutableStateFlow("All")
  val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

  private val _placedItems = MutableStateFlow<List<PlacedItem>>(emptyList())
  val placedItems: StateFlow<List<PlacedItem>> = _placedItems.asStateFlow()

  private val _selectedInstanceId = MutableStateFlow<String?>(null)
  val selectedInstanceId: StateFlow<String?> = _selectedInstanceId.asStateFlow()

  val selectedPlacedItem: StateFlow<PlacedItem?> =
    combine(_placedItems, _selectedInstanceId, pronunciationMap) { items, selId, pronMap ->
      val found = items.firstOrNull { it.instanceId == selId } ?: return@combine null
      val recordedPath = pronMap[found.catalogItem.id] ?: found.catalogItem.customAudioPath
      if (recordedPath != found.catalogItem.customAudioPath) {
        found.copy(catalogItem = found.catalogItem.copy(customAudioPath = recordedPath))
      } else {
        found
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  private val _stageBackgroundMode = MutableStateFlow(StageBackgroundMode.CAMERA)
  val stageBackgroundMode: StateFlow<StageBackgroundMode> = _stageBackgroundMode.asStateFlow()

  private val _selectedDefaultBackground = MutableStateFlow(BuiltInBackgrounds.backgrounds.first())
  val selectedDefaultBackground: StateFlow<DefaultBackground> = _selectedDefaultBackground.asStateFlow()

  private val _customBackgroundBitmap = MutableStateFlow<Bitmap?>(null)
  val customBackgroundBitmap: StateFlow<Bitmap?> = _customBackgroundBitmap.asStateFlow()

  private val _useFrontCamera = MutableStateFlow(false)
  val useFrontCamera: StateFlow<Boolean> = _useFrontCamera.asStateFlow()

  private val _zoomRatio = MutableStateFlow(1.0f)
  val zoomRatio: StateFlow<Float> = _zoomRatio.asStateFlow()

  private val _hardwareMinZoom = MutableStateFlow(1.0f)
  val hardwareMinZoom: StateFlow<Float> = _hardwareMinZoom.asStateFlow()

  private val _hardwareMaxZoom = MutableStateFlow(3.0f)
  val hardwareMaxZoom: StateFlow<Float> = _hardwareMaxZoom.asStateFlow()

  private val _viewportMode = MutableStateFlow(ViewportMode.FILL)
  val viewportMode: StateFlow<ViewportMode> = _viewportMode.asStateFlow()

  private val _lastCapturedPhoto = MutableStateFlow<GalleryPhotoEntity?>(null)
  val lastCapturedPhoto: StateFlow<GalleryPhotoEntity?> = _lastCapturedPhoto.asStateFlow()

  private val _isCapturing = MutableStateFlow(false)
  val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

  private val _isMenusHidden = MutableStateFlow(false)
  val isMenusHidden: StateFlow<Boolean> = _isMenusHidden.asStateFlow()

  private val _autoFitEnabled = MutableStateFlow(false)
  val autoFitEnabled: StateFlow<Boolean> = _autoFitEnabled.asStateFlow()

  private val _detectedPose = MutableStateFlow<DetectedBodyPose?>(null)
  val detectedPose: StateFlow<DetectedBodyPose?> = _detectedPose.asStateFlow()

  private val _isPersonDetected = MutableStateFlow(false)
  val isPersonDetected: StateFlow<Boolean> = _isPersonDetected.asStateFlow()

  private val _isAnalyzingPhotoPose = MutableStateFlow(false)
  val isAnalyzingPhotoPose: StateFlow<Boolean> = _isAnalyzingPhotoPose.asStateFlow()

  private var lastPoseSourceWidth: Int = 1080
  private var lastPoseSourceHeight: Int = 1920
  private var lastPoseMirrorX: Boolean = false
  private var currentStageSize: IntSize = IntSize.Zero
  private var lastLostPoseTimestamp: Long = 0L

  private val photoPoseHelper by lazy { BodyPoseDetectorHelper() }

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  val isSpeaking: StateFlow<Boolean> = audioManager.isSpeaking

  private val demoBitmap: Bitmap by lazy {
    BitmapFactory.decodeResource(appContext.resources, R.drawable.img_demo_studio)
  }

  private val prefs = appContext.getSharedPreferences("ar_2d_studio_prefs", Context.MODE_PRIVATE)

  init {
    viewModelScope.launch {
      if (!prefs.getBoolean("defaults_seeded_v1", false)) {
        repository.ensureDefaultCategories()
        prefs.edit().putBoolean("defaults_seeded_v1", true).apply()
      }
    }
  }

  fun selectCategory(category: String) {
    _selectedCategory.value = category
  }

  fun setStageBackgroundMode(mode: StageBackgroundMode) {
    val changed = _stageBackgroundMode.value != mode
    _stageBackgroundMode.value = mode
    if (changed) {
      _detectedPose.value = null
      _isPersonDetected.value = false
      if (_autoFitEnabled.value && mode != StageBackgroundMode.CAMERA) {
        analyzeCurrentStaticBackgroundPose(autoSnapAll = true)
      }
    }
  }

  fun selectDefaultBackground(background: DefaultBackground) {
    _selectedDefaultBackground.value = background
    _stageBackgroundMode.value = StageBackgroundMode.DEMO
    _detectedPose.value = null
    _isPersonDetected.value = false
    _statusMessage.value = "Background: ${background.title}"
    if (_autoFitEnabled.value) {
      analyzeCurrentStaticBackgroundPose(autoSnapAll = true)
    }
  }

  fun updateStageSize(size: IntSize) {
    if (size.width <= 0 || size.height <= 0) return
    currentStageSize = size
    if (_autoFitEnabled.value && _detectedPose.value != null) {
      applyPoseToTrackedItems()
    }
  }

  fun toggleAutoFit() {
    val next = !_autoFitEnabled.value
    _autoFitEnabled.value = next
    if (next) {
      if (_stageBackgroundMode.value == StageBackgroundMode.CAMERA) {
        _statusMessage.value = "Auto-Fit ON — point camera at a person"
      } else {
        analyzeCurrentStaticBackgroundPose(autoSnapAll = true)
      }
    } else {
      _isPersonDetected.value = false
      _detectedPose.value = null
      _placedItems.update { list -> list.map { if (it.isBodyTracked) it.copy(isBodyTracked = false) else it } }
      _statusMessage.value = "Auto-Fit OFF — drag items freely"
    }
  }

  fun onPoseFrameDetected(
    pose: DetectedBodyPose?,
    uprightWidth: Int,
    uprightHeight: Int,
    mirrorX: Boolean,
  ) {
    if (!_autoFitEnabled.value || _stageBackgroundMode.value != StageBackgroundMode.CAMERA) return
    val now = System.currentTimeMillis()
    if (pose == null) {
      // Brief grace period prevents flickering when a landmark dips for 1-2 frames
      if (now - lastLostPoseTimestamp > 650L && _isPersonDetected.value) {
        _isPersonDetected.value = false
        _detectedPose.value = null
      }
      return
    }
    lastLostPoseTimestamp = now
    lastPoseSourceWidth = uprightWidth.coerceAtLeast(1)
    lastPoseSourceHeight = uprightHeight.coerceAtLeast(1)
    lastPoseMirrorX = mirrorX
    val smoothed = BodyFitEngine.smoothPose(_detectedPose.value, pose, alpha = 0.35f)
    _detectedPose.value = smoothed
    _isPersonDetected.value = true
    applyPoseToTrackedItems()
  }

  private fun currentDigitalZoomForFit(): Float {
    return if (_stageBackgroundMode.value == StageBackgroundMode.CAMERA) {
      val clampedHw = _zoomRatio.value.coerceIn(_hardwareMinZoom.value, _hardwareMaxZoom.value)
      (_zoomRatio.value / clampedHw).coerceIn(0.5f, 3.0f)
    } else {
      _zoomRatio.value
    }
  }

  private fun applyPoseToTrackedItems() {
    val pose = _detectedPose.value ?: return
    val size = currentStageSize
    if (size.width <= 0 || size.height <= 0) return
    val mode = _viewportMode.value
    val digitalZoom = currentDigitalZoomForFit()

    _placedItems.update { list ->
      list.map { item ->
        if (!item.isBodyTracked || !item.catalogItem.isWearable) {
          item
        } else {
          val fit = BodyFitEngine.computeFitTransform(
            item = item.catalogItem,
            pose = pose,
            stageSize = size,
            viewportMode = mode,
            digitalZoomScale = digitalZoom,
            sourceWidth = lastPoseSourceWidth,
            sourceHeight = lastPoseSourceHeight,
            mirrorX = lastPoseMirrorX,
          )
          if (fit != null) {
            item.copy(
              normX = fit.normX,
              normY = fit.normY,
              scale = fit.scale,
              rotationDeg = fit.rotationDeg,
            )
          } else {
            item
          }
        }
      }
    }
  }

  private fun analyzeCurrentStaticBackgroundPose(autoSnapAll: Boolean) {
    val bmp = when (_stageBackgroundMode.value) {
      StageBackgroundMode.CUSTOM_PHOTO -> _customBackgroundBitmap.value
      StageBackgroundMode.DEMO -> BitmapFactory.decodeResource(appContext.resources, _selectedDefaultBackground.value.drawableResId)
      StageBackgroundMode.CAMERA -> null
    } ?: return

    _isAnalyzingPhotoPose.value = true
    viewModelScope.launch {
      val pose = withContext(Dispatchers.Default) {
        photoPoseHelper.detectPoseInBitmap(bmp)
      }
      _isAnalyzingPhotoPose.value = false
      if (pose != null) {
        lastPoseSourceWidth = bmp.width.coerceAtLeast(1)
        lastPoseSourceHeight = bmp.height.coerceAtLeast(1)
        lastPoseMirrorX = false
        _detectedPose.value = pose
        _isPersonDetected.value = true
        if (autoSnapAll) {
          fitAllWearablesToBody(showToast = true)
        } else {
          applyPoseToTrackedItems()
        }
      } else {
        _detectedPose.value = null
        _isPersonDetected.value = false
        _statusMessage.value = "No person detected in this photo"
      }
    }
  }

  fun fitAllWearablesToBody(showToast: Boolean = false) {
    val pose = _detectedPose.value ?: return
    val size = currentStageSize
    if (size.width <= 0 || size.height <= 0) return
    val mode = _viewportMode.value
    val digitalZoom = currentDigitalZoomForFit()
    var fittedCount = 0

    _placedItems.update { list ->
      list.map { item ->
        if (!item.catalogItem.isWearable) {
          item
        } else {
          val fit = BodyFitEngine.computeFitTransform(
            item = item.catalogItem,
            pose = pose,
            stageSize = size,
            viewportMode = mode,
            digitalZoomScale = digitalZoom,
            sourceWidth = lastPoseSourceWidth,
            sourceHeight = lastPoseSourceHeight,
            mirrorX = lastPoseMirrorX,
          )
          if (fit != null) {
            fittedCount++
            item.copy(
              normX = fit.normX,
              normY = fit.normY,
              scale = fit.scale,
              rotationDeg = fit.rotationDeg,
              isBodyTracked = _autoFitEnabled.value,
            )
          } else {
            item
          }
        }
      }
    }
    if (showToast) {
      _statusMessage.value = if (fittedCount > 0) {
        "Fitted $fittedCount item(s) to person!"
      } else {
        "Person detected — tap clothes to auto-fit"
      }
    }
  }

  fun fitSelectedItemToBody() {
    val sel = selectedPlacedItem.value ?: return
    if (!sel.catalogItem.isWearable) return
    if (!_autoFitEnabled.value) {
      _autoFitEnabled.value = true
    }
    val pose = _detectedPose.value
    if (pose == null) {
      if (_stageBackgroundMode.value == StageBackgroundMode.CAMERA) {
        _placedItems.update { list ->
          list.map { if (it.instanceId == sel.instanceId) it.copy(isBodyTracked = true) else it }
        }
        _statusMessage.value = "Point camera at a person to fit ${sel.catalogItem.name}"
      } else {
        analyzeCurrentStaticBackgroundPose(autoSnapAll = false)
        _placedItems.update { list ->
          list.map { if (it.instanceId == sel.instanceId) it.copy(isBodyTracked = true) else it }
        }
      }
      return
    }
    val fit = BodyFitEngine.computeFitTransform(
      item = sel.catalogItem,
      pose = pose,
      stageSize = currentStageSize,
      viewportMode = _viewportMode.value,
      digitalZoomScale = currentDigitalZoomForFit(),
      sourceWidth = lastPoseSourceWidth,
      sourceHeight = lastPoseSourceHeight,
      mirrorX = lastPoseMirrorX,
    )
    if (fit != null) {
      _placedItems.update { list ->
        list.map {
          if (it.instanceId == sel.instanceId) {
            it.copy(
              normX = fit.normX,
              normY = fit.normY,
              scale = fit.scale,
              rotationDeg = fit.rotationDeg,
              isBodyTracked = true,
            )
          } else {
            it
          }
        }
      }
      _statusMessage.value = "Fitted ${sel.catalogItem.name} to person"
    } else {
      _statusMessage.value = "Move back so that body part is visible"
    }
  }

  fun setMenusHidden(hidden: Boolean) {
    _isMenusHidden.value = hidden
  }

  fun toggleMenusHidden() {
    _isMenusHidden.update { !it }
  }

  fun toggleCameraFacing() {
    _useFrontCamera.update { !it }
    _detectedPose.value = null
    _isPersonDetected.value = false
  }

  fun updateHardwareZoomRange(minZoom: Float, maxZoom: Float) {
    _hardwareMinZoom.value = minZoom.coerceAtLeast(0.5f)
    _hardwareMaxZoom.value = maxZoom.coerceAtLeast(minZoom)
  }

  fun setZoomRatio(zoom: Float) {
    _zoomRatio.value = zoom.coerceIn(0.5f, 3.0f)
    if (_autoFitEnabled.value && _detectedPose.value != null) {
      applyPoseToTrackedItems()
    }
  }

  fun toggleViewportMode() {
    _viewportMode.update {
      if (it == ViewportMode.FILL) ViewportMode.WIDE_FIT else ViewportMode.FILL
    }
    if (_autoFitEnabled.value && _detectedPose.value != null) {
      applyPoseToTrackedItems()
    }
  }

  fun loadBackgroundPhoto(uri: Uri) {
    viewModelScope.launch {
      val bmp = withContext(Dispatchers.IO) {
        BitmapUtils.loadSampledBitmap(appContext, uri, maxDimension = 1440)
      }
      if (bmp != null) {
        _customBackgroundBitmap.value = bmp
        _stageBackgroundMode.value = StageBackgroundMode.CUSTOM_PHOTO
        _detectedPose.value = null
        _isPersonDetected.value = false
        _statusMessage.value = "Background photo loaded"
        if (_autoFitEnabled.value) {
          analyzeCurrentStaticBackgroundPose(autoSnapAll = true)
        }
      } else {
        _statusMessage.value = "Could not load selected photo"
      }
    }
  }

  private fun speakItemRespectingRecording(item: PlacedItem) {
    val recorded = pronunciationMap.value[item.catalogItem.id] ?: item.catalogItem.customAudioPath
    audioManager.speakPlacedItem(item, recorded)
  }

  fun addItemToStage(item: CatalogItem) {
    val current = _placedItems.value
    val nextZ = (current.maxOfOrNull { it.zIndex } ?: 0) + 1
    val staggerIndex = current.size % 5
    val offsetX = (staggerIndex - 2) * 0.05f
    val offsetY = ((staggerIndex % 3) - 1) * 0.06f

    val shouldTrack = _autoFitEnabled.value && item.isWearable
    val activePose = if (shouldTrack) _detectedPose.value else null
    val initialFit = if (activePose != null && currentStageSize.width > 0 && currentStageSize.height > 0) {
      BodyFitEngine.computeFitTransform(
        item = item,
        pose = activePose,
        stageSize = currentStageSize,
        viewportMode = _viewportMode.value,
        digitalZoomScale = currentDigitalZoomForFit(),
        sourceWidth = lastPoseSourceWidth,
        sourceHeight = lastPoseSourceHeight,
        mirrorX = lastPoseMirrorX,
      )
    } else {
      null
    }

    val placed = PlacedItem(
      instanceId = UUID.randomUUID().toString(),
      catalogItem = item,
      normX = initialFit?.normX ?: offsetX,
      normY = initialFit?.normY ?: offsetY,
      scale = initialFit?.scale ?: 1.0f,
      rotationDeg = initialFit?.rotationDeg ?: 0f,
      isFlippedH = false,
      colorSwatch = StudioColors.findById(item.defaultColorId),
      zIndex = nextZ,
      isBodyTracked = shouldTrack,
    )
    _placedItems.value = current + placed
    _selectedInstanceId.value = placed.instanceId
    speakItemRespectingRecording(placed)
  }

  fun selectPlacedItem(instanceId: String?, speak: Boolean = true) {
    _selectedInstanceId.value = instanceId
    if (speak && instanceId != null) {
      _placedItems.value.firstOrNull { it.instanceId == instanceId }?.let {
        speakItemRespectingRecording(it)
      }
    }
  }

  fun transformPlacedItem(
    instanceId: String,
    deltaNormX: Float,
    deltaNormY: Float,
    zoomFactor: Float,
    rotationDelta: Float,
  ) {
    _placedItems.update { list ->
      list.map { item ->
        if (item.instanceId == instanceId) {
          item.copy(
            normX = (item.normX + deltaNormX).coerceIn(-0.48f, 0.48f),
            normY = (item.normY + deltaNormY).coerceIn(-0.48f, 0.48f),
            scale = (item.scale * zoomFactor).coerceIn(0.3f, 3.2f),
            rotationDeg = (item.rotationDeg + rotationDelta) % 360f,
            // Manual drag/pinch/rotate unlocks tracking so user fine-tuning persists
            isBodyTracked = false,
          )
        } else {
          item
        }
      }
    }
  }

  fun adjustSelectedScale(delta: Float) {
    val selId = _selectedInstanceId.value ?: return
    _placedItems.update { list ->
      list.map { item ->
        if (item.instanceId == selId) {
          item.copy(
            scale = (item.scale + delta).coerceIn(0.3f, 3.2f),
            isBodyTracked = false,
          )
        } else {
          item
        }
      }
    }
  }

  fun rotateSelectedBy(degrees: Float) {
    val selId = _selectedInstanceId.value ?: return
    _placedItems.update { list ->
      list.map { item ->
        if (item.instanceId == selId) {
          item.copy(
            rotationDeg = (item.rotationDeg + degrees) % 360f,
            isBodyTracked = false,
          )
        } else {
          item
        }
      }
    }
  }

  fun flipSelectedHorizontal() {
    val selId = _selectedInstanceId.value ?: return
    _placedItems.update { list ->
      list.map { item ->
        if (item.instanceId == selId) item.copy(isFlippedH = !item.isFlippedH) else item
      }
    }
  }

  fun duplicateSelectedItem() {
    val sel = selectedPlacedItem.value ?: return
    val nextZ = (_placedItems.value.maxOfOrNull { it.zIndex } ?: 0) + 1
    val copy = sel.copy(
      instanceId = UUID.randomUUID().toString(),
      normX = (sel.normX + 0.08f).coerceIn(-0.42f, 0.42f),
      normY = (sel.normY + 0.06f).coerceIn(-0.42f, 0.42f),
      zIndex = nextZ,
    )
    _placedItems.update { it + copy }
    _selectedInstanceId.value = copy.instanceId
    speakItemRespectingRecording(copy)
  }

  fun bringSelectedToFront() {
    val selId = _selectedInstanceId.value ?: return
    _placedItems.update { list ->
      val maxZ = (list.maxOfOrNull { it.zIndex } ?: 0) + 1
      list.map { item ->
        if (item.instanceId == selId) item.copy(zIndex = maxZ) else item
      }
    }
  }

  private var lastRemovedSnapshot: List<PlacedItem>? = null
  private var lastRemovedSelectedId: String? = null

  private val _canUndoStageRemoval = MutableStateFlow(false)
  val canUndoStageRemoval: StateFlow<Boolean> = _canUndoStageRemoval.asStateFlow()

  fun removeItemById(instanceId: String) {
    val current = _placedItems.value
    val target = current.firstOrNull { it.instanceId == instanceId } ?: return
    lastRemovedSnapshot = current
    lastRemovedSelectedId = _selectedInstanceId.value
    _canUndoStageRemoval.value = true

    val remaining = current.filterNot { it.instanceId == instanceId }
    _placedItems.value = remaining
    if (_selectedInstanceId.value == instanceId) {
      _selectedInstanceId.value = remaining.maxByOrNull { it.zIndex }?.instanceId
    }
    _statusMessage.value = "Removed ${target.catalogItem.name}"
  }

  fun deleteSelectedItem() {
    val selId = _selectedInstanceId.value ?: return
    removeItemById(selId)
  }

  fun clearStage() {
    val current = _placedItems.value
    if (current.isEmpty()) return
    lastRemovedSnapshot = current
    lastRemovedSelectedId = _selectedInstanceId.value
    _canUndoStageRemoval.value = true
    _placedItems.value = emptyList()
    _selectedInstanceId.value = null
    _statusMessage.value = "Cleared ${current.size} item(s) from stage"
  }

  fun undoLastRemoval() {
    val snapshot = lastRemovedSnapshot ?: return
    _placedItems.value = snapshot
    _selectedInstanceId.value = lastRemovedSelectedId ?: snapshot.maxByOrNull { it.zIndex }?.instanceId
    lastRemovedSnapshot = null
    lastRemovedSelectedId = null
    _canUndoStageRemoval.value = false
  }

  fun dismissUndoSnapshot() {
    lastRemovedSnapshot = null
    lastRemovedSelectedId = null
    _canUndoStageRemoval.value = false
  }

  fun setSelectedColor(swatch: ColorSwatch) {
    val selId = _selectedInstanceId.value ?: return
    var updatedItem: PlacedItem? = null
    _placedItems.update { list ->
      list.map { item ->
        if (item.instanceId == selId) {
          item.copy(colorSwatch = swatch).also { updatedItem = it }
        } else {
          item
        }
      }
    }
    updatedItem?.let { audioManager.speakText(it.vocabularyPhrase()) }
  }

  fun speakBannerPhrase() {
    val sel = selectedPlacedItem.value
    if (sel != null) {
      speakItemRespectingRecording(sel)
    } else {
      speakFullSceneSentence()
    }
  }

  fun speakFullSceneSentence() {
    val sentence = VocabularySentenceBuilder.buildSceneSentence(_placedItems.value)
    audioManager.speakText(sentence)
  }

  fun speakPhotoOutLoud(photo: GalleryPhotoEntity) {
    audioManager.speakText(photo.sentence)
  }

  fun speakSentence(sentence: String) {
    audioManager.speakText(sentence)
  }

  fun saveItemPronunciation(item: CatalogItem, tempAudioFile: File) {
    viewModelScope.launch {
      val destPath = withContext(Dispatchers.IO) {
        val audioDir = File(appContext.filesDir, "custom_audio").apply { mkdirs() }
        val safeId = item.id.replace(Regex("[^a-zA-Z0-9_]"), "_")
        val dest = File(audioDir, "pron_${safeId}_${System.currentTimeMillis()}.m4a")
        tempAudioFile.copyTo(dest, overwrite = true)
        tempAudioFile.delete()
        val oldPath = pronunciationMap.value[item.id]
        if (oldPath != null && oldPath != dest.absolutePath) {
          runCatching { File(oldPath).delete() }
        }
        repository.savePronunciation(item.id, dest.absolutePath)
        dest.absolutePath
      }
      _placedItems.update { list ->
        list.map { placed ->
          if (placed.catalogItem.id == item.id) {
            placed.copy(catalogItem = placed.catalogItem.copy(customAudioPath = destPath))
          } else {
            placed
          }
        }
      }
      _statusMessage.value = "Saved custom pronunciation for ${item.name}"
    }
  }

  fun deleteItemPronunciation(item: CatalogItem) {
    viewModelScope.launch {
      val existing = pronunciationMap.value[item.id] ?: item.customAudioPath
      repository.deletePronunciation(item.id, existing)
      _placedItems.update { list ->
        list.map { placed ->
          if (placed.catalogItem.id == item.id) {
            placed.copy(catalogItem = placed.catalogItem.copy(customAudioPath = null))
          } else {
            placed
          }
        }
      }
      _statusMessage.value = "Reverted ${item.name} to English voice"
    }
  }

  fun capturePhotoBooth(
    cameraBitmap: Bitmap?,
    stageSize: IntSize,
    digitalZoomScale: Float,
    rawOnly: Boolean = false,
  ) {
    if (_isCapturing.value) return
    val itemsSnapshot = if (rawOnly) emptyList() else _placedItems.value.sortedBy { it.zIndex }
    val activeDefaultResId = _selectedDefaultBackground.value.drawableResId
    val bgBitmap = when (_stageBackgroundMode.value) {
      StageBackgroundMode.CAMERA -> cameraBitmap ?: BitmapFactory.decodeResource(appContext.resources, activeDefaultResId) ?: demoBitmap
      StageBackgroundMode.DEMO -> BitmapFactory.decodeResource(appContext.resources, activeDefaultResId) ?: demoBitmap
      StageBackgroundMode.CUSTOM_PHOTO -> _customBackgroundBitmap.value ?: demoBitmap
    }
    val modeSnapshot = _viewportMode.value
    val effectiveDigitalZoom = if (_stageBackgroundMode.value == StageBackgroundMode.CAMERA) {
      digitalZoomScale
    } else {
      _zoomRatio.value
    }

    _isCapturing.value = true
    viewModelScope.launch {
      val savedPhoto = withContext(Dispatchers.Default) {
        val composited = if (rawOnly && _stageBackgroundMode.value == StageBackgroundMode.CAMERA && cameraBitmap != null) {
          cameraBitmap
        } else {
          BitmapUtils.compositeScene(
            context = appContext,
            background = bgBitmap,
            stageSize = stageSize,
            viewportMode = modeSnapshot,
            digitalZoomScale = effectiveDigitalZoom,
            placedItems = itemsSnapshot,
          )
        }
        val filename = if (rawOnly) "ar2d_person_${System.currentTimeMillis()}.png" else "ar2d_${System.currentTimeMillis()}.png"
        val path = BitmapUtils.savePngToAppFiles(appContext, composited, "gallery", filename)
        val sentence = if (itemsSnapshot.isEmpty()) {
          "Clean photo — tap Fit Clothes to try on outfits!"
        } else {
          VocabularySentenceBuilder.buildSceneSentence(itemsSnapshot)
        }
        val summary = if (itemsSnapshot.isEmpty()) {
          "Ready to dress up"
        } else {
          itemsSnapshot.joinToString(" • ") { it.vocabularyPhrase() }
        }
        val itemSequence = itemsSnapshot.joinToString(";;") { item ->
          val colorLabel = if (!item.colorSwatch.isNatural) item.colorSwatch.label else ""
          "${item.catalogItem.id}|$colorLabel|${item.spokenArticlePhrase()}"
        }
        val id = repository.saveGalleryPhoto(
          imagePath = path,
          sentence = sentence,
          itemSummary = summary,
          itemCount = itemsSnapshot.size,
          itemSequence = itemSequence,
        )
        GalleryPhotoEntity(
          id = id,
          imagePath = path,
          sentence = sentence,
          itemSummary = summary,
          itemCount = itemsSnapshot.size,
          itemSequence = itemSequence,
        )
      }
      _lastCapturedPhoto.value = savedPhoto
      _isCapturing.value = false
    }
  }

  fun loadGalleryPhotoForDressUp(photo: GalleryPhotoEntity) {
    viewModelScope.launch {
      val bmp = withContext(Dispatchers.IO) {
        BitmapUtils.loadBitmapFromFile(photo.imagePath)
      }
      if (bmp != null) {
        _lastCapturedPhoto.value = null
        _customBackgroundBitmap.value = bmp
        _stageBackgroundMode.value = StageBackgroundMode.CUSTOM_PHOTO
        _zoomRatio.value = 1.0f
        _viewportMode.value = ViewportMode.FILL
        _placedItems.value = emptyList()
        _selectedInstanceId.value = null
        _detectedPose.value = null
        _isPersonDetected.value = false
        _autoFitEnabled.value = true
        _selectedCategory.value = if (categories.value.any { it.name == "Clothes" }) "Clothes" else "All"
        _statusMessage.value = "Photo ready! Pick an outfit to fit."
        analyzeCurrentStaticBackgroundPose(autoSnapAll = false)
      } else {
        _statusMessage.value = "Could not open that photo"
      }
    }
  }

  fun openPhotoPreview(photo: GalleryPhotoEntity) {
    _lastCapturedPhoto.value = photo
  }

  fun dismissCapturedPreview() {
    _lastCapturedPhoto.value = null
  }

  fun sharePhoto(photo: GalleryPhotoEntity, onLaunchChooser: (Intent) -> Unit) {
    val intent = StudioPackManager.createSharePhotoIntent(appContext, photo)
    if (intent != null) {
      onLaunchChooser(intent)
    } else {
      _statusMessage.value = "Photo file is unavailable to share"
    }
  }

  fun shareCurrentStageScene(
    cameraBitmap: Bitmap?,
    stageSize: IntSize,
    digitalZoomScale: Float,
    onLaunchChooser: (Intent) -> Unit,
  ) {
    val itemsSnapshot = _placedItems.value.sortedBy { it.zIndex }
    val activeDefaultResId = _selectedDefaultBackground.value.drawableResId
    val bgBitmap = when (_stageBackgroundMode.value) {
      StageBackgroundMode.CAMERA -> cameraBitmap ?: BitmapFactory.decodeResource(appContext.resources, activeDefaultResId) ?: demoBitmap
      StageBackgroundMode.DEMO -> BitmapFactory.decodeResource(appContext.resources, activeDefaultResId) ?: demoBitmap
      StageBackgroundMode.CUSTOM_PHOTO -> _customBackgroundBitmap.value ?: demoBitmap
    }
    val modeSnapshot = _viewportMode.value
    val effectiveDigitalZoom = if (_stageBackgroundMode.value == StageBackgroundMode.CAMERA) {
      digitalZoomScale
    } else {
      _zoomRatio.value
    }

    viewModelScope.launch {
      val intent = withContext(Dispatchers.Default) {
        val composited = BitmapUtils.compositeScene(
          context = appContext,
          background = bgBitmap,
          stageSize = stageSize,
          viewportMode = modeSnapshot,
          digitalZoomScale = effectiveDigitalZoom,
          placedItems = itemsSnapshot,
        )
        val filename = "ar2d_share_${System.currentTimeMillis()}.png"
        val path = BitmapUtils.savePngToAppFiles(appContext, composited, "shared_scenes", filename)
        val caption = VocabularySentenceBuilder.buildSceneSentence(itemsSnapshot)
        StudioPackManager.createShareImageFileIntent(appContext, File(path), caption)
      }
      if (intent != null) {
        onLaunchChooser(intent)
      } else {
        _statusMessage.value = "Could not share scene image"
      }
    }
  }

  fun exportAndSharePack(
    selectedCategories: List<CategoryEntity>,
    selectedItems: List<CatalogItem>,
    onLaunchChooser: (Intent) -> Unit,
  ) {
    viewModelScope.launch {
      val intent = withContext(Dispatchers.IO) {
        StudioPackManager.exportPackAndBuildShareIntent(
          context = appContext,
          categories = selectedCategories,
          items = selectedItems,
          pronunciationMap = pronunciationMap.value,
        )
      }
      if (intent != null) {
        onLaunchChooser(intent)
      } else {
        _statusMessage.value = "Could not create shareable pack"
      }
    }
  }

  fun importPackFromUri(uri: Uri) {
    viewModelScope.launch {
      val result = withContext(Dispatchers.IO) {
        StudioPackManager.importPackFromUri(appContext, uri, repository)
      }
      result.onSuccess { stats ->
        _statusMessage.value =
          "Imported ${stats.itemsAdded} items, ${stats.categoriesAdded} categories, ${stats.voicesAdded} voice clips"
      }.onFailure { err ->
        _statusMessage.value = err.message ?: "Failed to import pack"
      }
    }
  }

  fun exportPhotoToDevice(photo: GalleryPhotoEntity) {
    viewModelScope.launch {
      val result = withContext(Dispatchers.IO) {
        val name = "AR2DStudio_${photo.createdAt}.png"
        BitmapUtils.exportPngToMediaStore(appContext, photo.imagePath, name)
      }
      _statusMessage.value = if (result.isSuccess) {
        "Saved to Pictures/AR 2D Studio"
      } else {
        "Unable to save photo to device gallery"
      }
    }
  }

  fun deleteGalleryPhoto(photo: GalleryPhotoEntity) {
    viewModelScope.launch {
      repository.deleteGalleryPhoto(photo)
      if (_lastCapturedPhoto.value?.id == photo.id) {
        _lastCapturedPhoto.value = null
      }
      _statusMessage.value = "Photo removed from gallery"
    }
  }

  fun addCategory(name: String) {
    viewModelScope.launch {
      repository.addCategory(name)
      _selectedCategory.value = name.trim()
    }
  }

  fun deleteCategory(name: String) {
    viewModelScope.launch {
      repository.deleteCategory(name)
      if (_selectedCategory.value == name) {
        _selectedCategory.value = "All"
      }
      _statusMessage.value = "Removed \"$name\" category"
    }
  }

  fun restoreDefaultCategories() {
    viewModelScope.launch {
      repository.ensureDefaultCategories()
      _statusMessage.value = "Default categories restored"
    }
  }

  fun saveCustomItem(
    name: String,
    category: String,
    bitmap: Bitmap,
    recordedTempFile: File?,
  ) {
    viewModelScope.launch {
      val newCatalogItem = withContext(Dispatchers.IO) {
        val stamp = System.currentTimeMillis()
        val imagePath = BitmapUtils.savePngToAppFiles(
          appContext,
          bitmap,
          "custom_items",
          "item_$stamp.png",
        )
        var finalAudioPath: String? = null
        if (recordedTempFile != null && recordedTempFile.exists() && recordedTempFile.length() > 0L) {
          val audioDir = File(appContext.filesDir, "custom_audio").apply { mkdirs() }
          val dest = File(audioDir, "voice_$stamp.m4a")
          recordedTempFile.copyTo(dest, overwrite = true)
          recordedTempFile.delete()
          finalAudioPath = dest.absolutePath
        }
        val dbId = repository.addCustomItem(
          name = name,
          category = category,
          imagePath = imagePath,
          audioPath = finalAudioPath,
        )
        CatalogItem(
          id = "custom_$dbId",
          name = name.trim(),
          category = category.trim(),
          customImagePath = imagePath,
          customAudioPath = finalAudioPath,
          defaultColorId = "natural",
          customDbId = dbId,
        )
      }
      _selectedCategory.value = category.trim()
      addItemToStage(newCatalogItem)
      _statusMessage.value = "Added \"${name.trim()}\" to $category"
    }
  }

  fun deleteCustomItem(item: CatalogItem) {
    viewModelScope.launch {
      repository.deleteCustomItem(item)
      _placedItems.update { list -> list.filterNot { it.catalogItem.id == item.id } }
      _statusMessage.value = "Deleted ${item.name}"
    }
  }

  fun clearStatusMessage() {
    _statusMessage.value = null
  }

  override fun onCleared() {
    super.onCleared()
    audioManager.release()
    photoPoseHelper.close()
  }
}
