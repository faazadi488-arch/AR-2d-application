package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.CatalogItem
import com.example.data.model.StageBackgroundMode
import com.example.ui.components.AddCustomItemSheet
import com.example.ui.components.BottomStudioDock
import com.example.ui.components.CameraPermissionOnboardingCard
import com.example.ui.components.CameraStageBackground
import com.example.ui.components.CustomPronunciationDialog
import com.example.ui.components.DefaultBackgroundsSheet
import com.example.ui.components.InteractiveStageLayer
import com.example.ui.components.ManageCategoriesDialog
import com.example.ui.components.NewCategoryDialog
import com.example.ui.components.OfflineGallerySheet
import com.example.ui.components.PhotoPreviewDialog
import com.example.ui.components.SelectedItemInspector
import com.example.ui.components.ShareCustomPackSheet
import com.example.ui.components.StageUtilityRail
import com.example.ui.components.TopVocabularyBanner
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ARStudioScreen(
  viewModel: StudioViewModel = viewModel(),
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  val categories by viewModel.categories.collectAsStateWithLifecycle()
  val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
  val catalogItems by viewModel.catalogItems.collectAsStateWithLifecycle()
  val pronunciationMap by viewModel.pronunciationMap.collectAsStateWithLifecycle()
  val placedItems by viewModel.placedItems.collectAsStateWithLifecycle()
  val selectedInstanceId by viewModel.selectedInstanceId.collectAsStateWithLifecycle()
  val selectedItem by viewModel.selectedPlacedItem.collectAsStateWithLifecycle()
  val stageMode by viewModel.stageBackgroundMode.collectAsStateWithLifecycle()
  val selectedDefaultBg by viewModel.selectedDefaultBackground.collectAsStateWithLifecycle()
  val customBackgroundBitmap by viewModel.customBackgroundBitmap.collectAsStateWithLifecycle()
  val useFrontCamera by viewModel.useFrontCamera.collectAsStateWithLifecycle()
  val zoomRatio by viewModel.zoomRatio.collectAsStateWithLifecycle()
  val hwMinZoom by viewModel.hardwareMinZoom.collectAsStateWithLifecycle()
  val hwMaxZoom by viewModel.hardwareMaxZoom.collectAsStateWithLifecycle()
  val viewportMode by viewModel.viewportMode.collectAsStateWithLifecycle()
  val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
  val lastCapturedPhoto by viewModel.lastCapturedPhoto.collectAsStateWithLifecycle()
  val isCapturing by viewModel.isCapturing.collectAsStateWithLifecycle()
  val galleryPhotos by viewModel.galleryPhotos.collectAsStateWithLifecycle()
  val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    )
  }
  var cameraUnavailable by remember { mutableStateOf(false) }
  var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
  var stageSize by remember { mutableStateOf(IntSize.Zero) }

  var showAddCustomSheet by remember { mutableStateOf(false) }
  var showGallerySheet by remember { mutableStateOf(false) }
  var showNewCategoryDialog by remember { mutableStateOf(false) }
  var showManageCategoriesDialog by remember { mutableStateOf(false) }
  var showSharePackSheet by remember { mutableStateOf(false) }
  var showBackgroundsSheet by remember { mutableStateOf(false) }
  var pronunciationTargetItem by remember { mutableStateOf<CatalogItem?>(null) }
  var showFlash by remember { mutableStateOf(false) }

  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(statusMessage) {
    statusMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearStatusMessage()
    }
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasCameraPermission = granted
    if (granted) {
      cameraUnavailable = false
      viewModel.setStageBackgroundMode(StageBackgroundMode.CAMERA)
    } else {
      viewModel.setStageBackgroundMode(StageBackgroundMode.DEMO)
    }
  }

  val backgroundPhotoLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      viewModel.loadBackgroundPhoto(uri)
    }
  }

  val importPackLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      viewModel.importPackFromUri(uri)
    }
  }

  BackHandler(
    enabled = showAddCustomSheet ||
      showGallerySheet ||
      showNewCategoryDialog ||
      showManageCategoriesDialog ||
      showSharePackSheet ||
      showBackgroundsSheet ||
      pronunciationTargetItem != null ||
      lastCapturedPhoto != null ||
      selectedInstanceId != null,
  ) {
    when {
      lastCapturedPhoto != null -> viewModel.dismissCapturedPreview()
      pronunciationTargetItem != null -> pronunciationTargetItem = null
      showBackgroundsSheet -> showBackgroundsSheet = false
      showSharePackSheet -> showSharePackSheet = false
      showManageCategoriesDialog -> showManageCategoriesDialog = false
      showAddCustomSheet -> showAddCustomSheet = false
      showGallerySheet -> showGallerySheet = false
      showNewCategoryDialog -> showNewCategoryDialog = false
      selectedInstanceId != null -> viewModel.selectPlacedItem(null, speak = false)
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFF12111A))
      .onSizeChanged { stageSize = it },
  ) {
    CameraStageBackground(
      mode = stageMode,
      hasCameraPermission = hasCameraPermission && !cameraUnavailable,
      useFrontCamera = useFrontCamera,
      zoomRatio = zoomRatio,
      viewportMode = viewportMode,
      defaultBackgroundResId = selectedDefaultBg.drawableResId,
      customBackgroundBitmap = customBackgroundBitmap,
      onHardwareZoomRangeChanged = viewModel::updateHardwareZoomRange,
      onPreviewViewReady = { previewViewRef = it },
      onCameraUnavailable = {
        cameraUnavailable = true
        viewModel.setStageBackgroundMode(StageBackgroundMode.DEMO)
      },
      modifier = Modifier.fillMaxSize(),
    )

    InteractiveStageLayer(
      placedItems = placedItems,
      selectedInstanceId = selectedInstanceId,
      stageSize = stageSize,
      onSelectItem = { id -> viewModel.selectPlacedItem(id, speak = true) },
      onTransformItem = viewModel::transformPlacedItem,
      modifier = Modifier.fillMaxSize(),
    )

    if (stageMode == StageBackgroundMode.CAMERA && (!hasCameraPermission || cameraUnavailable)) {
      CameraPermissionOnboardingCard(
        onEnableCamera = {
          cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        },
        onTryDemoMode = {
          showBackgroundsSheet = true
        },
        onUploadBackground = {
          backgroundPhotoLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        },
        modifier = Modifier.align(Alignment.Center),
      )
    }

    Column(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TopVocabularyBanner(
        selectedItem = selectedItem,
        placedItems = placedItems,
        isSpeaking = isSpeaking,
        onSpeakBanner = viewModel::speakBannerPhrase,
        onSpeakScene = viewModel::speakFullSceneSentence,
        onOpenPronunciation = { item -> pronunciationTargetItem = item },
      )

      Box(modifier = Modifier.fillMaxWidth()) {
        StageUtilityRail(
          stageMode = stageMode,
          viewportMode = viewportMode,
          zoomRatio = zoomRatio,
          hasPlacedItems = placedItems.isNotEmpty(),
          onToggleCameraFacing = viewModel::toggleCameraFacing,
          onToggleViewport = viewModel::toggleViewportMode,
          onZoomChange = viewModel::setZoomRatio,
          onSwitchToCamera = {
            if (hasCameraPermission) {
              cameraUnavailable = false
              viewModel.setStageBackgroundMode(StageBackgroundMode.CAMERA)
            } else {
              cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
          },
          onSwitchToDemo = { showBackgroundsSheet = true },
          onPickBackgroundPhoto = {
            backgroundPhotoLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          },
          onOpenSharePack = { showSharePackSheet = true },
          onClearStage = viewModel::clearStage,
          modifier = Modifier.align(Alignment.TopEnd),
        )
      }
    }

    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth(),
    ) {
      AnimatedVisibility(
        visible = selectedItem != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = Modifier.padding(horizontal = 12.dp),
      ) {
        selectedItem?.let { active ->
          SelectedItemInspector(
            item = active,
            onSelectColor = viewModel::setSelectedColor,
            onScaleDelta = viewModel::adjustSelectedScale,
            onRotate = { viewModel.rotateSelectedBy(15f) },
            onFlipHorizontal = viewModel::flipSelectedHorizontal,
            onDuplicate = viewModel::duplicateSelectedItem,
            onBringToFront = viewModel::bringSelectedToFront,
            onRecordPronunciation = { pronunciationTargetItem = active.catalogItem },
            onDelete = viewModel::deleteSelectedItem,
          )
        }
      }

      BottomStudioDock(
        categories = categories,
        selectedCategory = selectedCategory,
        catalogItems = catalogItems,
        galleryCount = galleryPhotos.size,
        isCapturing = isCapturing,
        onSelectCategory = viewModel::selectCategory,
        onCreateCategoryClick = { showNewCategoryDialog = true },
        onManageCategoriesClick = { showManageCategoriesDialog = true },
        onOpenSharePacks = { showSharePackSheet = true },
        onPlaceItem = viewModel::addItemToStage,
        onDeleteCustomItem = viewModel::deleteCustomItem,
        onOpenGallery = { showGallerySheet = true },
        onShutterCapture = {
          scope.launch {
            showFlash = true
            val camBmp = previewViewRef?.bitmap
            val clampedHw = zoomRatio.coerceIn(hwMinZoom, hwMaxZoom)
            val digitalFallback = (zoomRatio / clampedHw).coerceIn(0.5f, 3.0f)
            viewModel.capturePhotoBooth(
              cameraBitmap = camBmp,
              stageSize = stageSize,
              digitalZoomScale = digitalFallback,
            )
            delay(180)
            showFlash = false
          }
        },
        onOpenAddCustomItem = { showAddCustomSheet = true },
        modifier = Modifier.navigationBarsPadding(),
      )
    }

    AnimatedVisibility(
      visible = showFlash,
      enter = fadeIn(tween(60)),
      exit = fadeOut(tween(220)),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.White.copy(alpha = 0.88f))
      )
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier
        .align(Alignment.TopCenter)
        .statusBarsPadding()
        .padding(top = 74.dp, start = 16.dp, end = 16.dp),
    ) { data ->
      Snackbar(snackbarData = data)
    }
  }

  if (showAddCustomSheet) {
    AddCustomItemSheet(
      categories = categories,
      initialCategory = selectedCategory,
      onDismiss = { showAddCustomSheet = false },
      onAddCategory = viewModel::addCategory,
      onSaveItem = viewModel::saveCustomItem,
    )
  }

  if (showNewCategoryDialog) {
    NewCategoryDialog(
      onConfirm = viewModel::addCategory,
      onDismiss = { showNewCategoryDialog = false },
    )
  }

  if (showManageCategoriesDialog) {
    ManageCategoriesDialog(
      categories = categories,
      catalogItems = catalogItems,
      onDeleteCategory = viewModel::deleteCategory,
      onRestoreDefaults = viewModel::restoreDefaultCategories,
      onDismiss = { showManageCategoriesDialog = false },
    )
  }

  if (showBackgroundsSheet) {
    DefaultBackgroundsSheet(
      selectedBackgroundId = selectedDefaultBg.id,
      isDemoModeActive = stageMode == StageBackgroundMode.DEMO,
      onSelectBackground = viewModel::selectDefaultBackground,
      onUploadOwnPhoto = {
        backgroundPhotoLauncher.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      },
      onDismiss = { showBackgroundsSheet = false },
    )
  }

  val launchShareIntent: (android.content.Intent) -> Unit = { chooserIntent ->
    runCatching {
      context.startActivity(chooserIntent)
    }.onFailure {
      scope.launch {
        snackbarHostState.showSnackbar("No app available to share this file")
      }
    }
  }

  if (showSharePackSheet) {
    ShareCustomPackSheet(
      categories = categories,
      catalogItems = catalogItems,
      pronunciationMap = pronunciationMap,
      onSharePack = { selectedCats, selectedItems ->
        viewModel.exportAndSharePack(selectedCats, selectedItems, launchShareIntent)
      },
      onImportPackClick = {
        importPackLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
      },
      onDismiss = { showSharePackSheet = false },
    )
  }

  pronunciationTargetItem?.let { target ->
    CustomPronunciationDialog(
      item = target,
      onSaveRecording = { tempFile -> viewModel.saveItemPronunciation(target, tempFile) },
      onDeleteExisting = { viewModel.deleteItemPronunciation(target) },
      onSpeakDefaultTts = viewModel::speakSentence,
      onDismiss = { pronunciationTargetItem = null },
    )
  }

  if (showGallerySheet) {
    OfflineGallerySheet(
      photos = galleryPhotos,
      onSelectPhoto = { photo ->
        showGallerySheet = false
        viewModel.openPhotoPreview(photo)
      },
      onSpeakPhoto = viewModel::speakPhotoOutLoud,
      onSharePhoto = { photo ->
        viewModel.sharePhoto(photo, launchShareIntent)
      },
      onDownloadPhoto = viewModel::exportPhotoToDevice,
      onDeletePhoto = viewModel::deleteGalleryPhoto,
      onDismiss = { showGallerySheet = false },
    )
  }

  lastCapturedPhoto?.let { captured ->
    PhotoPreviewDialog(
      photo = captured,
      onSpeakOutLoud = viewModel::speakPhotoOutLoud,
      onSharePhoto = { photo ->
        viewModel.sharePhoto(photo, launchShareIntent)
      },
      onDownloadPng = viewModel::exportPhotoToDevice,
      onDelete = viewModel::deleteGalleryPhoto,
      onDismiss = viewModel::dismissCapturedPreview,
    )
  }
}
