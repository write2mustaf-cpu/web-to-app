package com.webtoapp.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.webtoapp.core.appmodifier.AppCloner
import com.webtoapp.core.appmodifier.AppFilterType
import com.webtoapp.core.appmodifier.AppListProvider
import com.webtoapp.core.appmodifier.AppModifyResult
import com.webtoapp.core.appmodifier.CloneBuildStep
import com.webtoapp.core.appmodifier.CloneCompatWarning
import com.webtoapp.core.appmodifier.CloneCompatibility
import com.webtoapp.core.appmodifier.CloneCompatibilityPlan
import com.webtoapp.core.appmodifier.ClonePackageNames
import com.webtoapp.core.appmodifier.CloneSettingsStore
import com.webtoapp.core.appmodifier.CloneStepStatus
import com.webtoapp.core.appmodifier.InstalledAppInfo
import com.webtoapp.core.apkbuilder.ApkInstaller
import com.webtoapp.core.i18n.Strings
import com.webtoapp.core.logging.AppLogger
import com.webtoapp.data.model.SplashType
import com.webtoapp.util.SplashStorage
import com.webtoapp.ui.animation.CardCollapseTransition
import com.webtoapp.ui.animation.CardExpandTransition
import com.webtoapp.ui.components.ActivationCodeCard
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.layout.heightIn
import com.webtoapp.core.appmodifier.ClonePreset
import com.webtoapp.core.appmodifier.ClonePresetStore
import com.webtoapp.core.appmodifier.CloneSourceAnalysis
import com.webtoapp.core.appmodifier.CloneSourceAnalyzer
import com.webtoapp.ui.design.WtaAlertDialog
import com.webtoapp.ui.design.WtaButton
import com.webtoapp.ui.design.WtaButtonSize
import com.webtoapp.ui.design.WtaButtonVariant
import com.webtoapp.ui.design.WtaCard
import com.webtoapp.ui.design.WtaCardTone
import com.webtoapp.ui.design.WtaChoiceRow
import com.webtoapp.ui.design.WtaSectionDivider
import com.webtoapp.ui.design.WtaSettingCard
import com.webtoapp.ui.design.WtaSpacing
import com.webtoapp.ui.design.WtaTextField
import com.webtoapp.ui.design.WtaToggleRow
import com.webtoapp.ui.screens.create.WtaCreateFlowScaffold
import com.webtoapp.ui.screens.create.WtaCreateFlowSection
import com.webtoapp.ui.theme.ifDescriptionsShown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private enum class AppSortMode { NAME, SIZE, INSTALL_TIME }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppModifierScreen(
    onBack: () -> Unit,
    onModifyApp: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(AppSortMode.NAME) }
    var filterType by remember { mutableStateOf(AppFilterType.USER) }

    fun reload() {
        isLoading = true
        scope.launch {
            apps = withContext(Dispatchers.IO) {
                runCatching { AppListProvider(context).getInstalledApps(filterType, searchQuery) }
                    .onFailure { AppLogger.e("AppModifier", "Failed to load apps", it) }
                    .getOrDefault(emptyList())
            }
            isLoading = false
        }
    }

    LaunchedEffect(filterType, searchQuery) {
        delay(250)
        reload()
    }

    val filteredApps = remember(apps, sortMode) {
        apps
            .let { list ->
                when (sortMode) {
                    AppSortMode.NAME -> list.sortedBy { it.appName.lowercase(Locale.getDefault()) }
                    AppSortMode.SIZE -> list.sortedByDescending { it.apkSize }
                    AppSortMode.INSTALL_TIME -> list.sortedByDescending { it.installedTime }
                }
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(Strings.menuAppModifier) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = Strings.back)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            WtaTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WtaSpacing.ScreenHorizontal, vertical = 8.dp),
                placeholder = Strings.searchApp,
                leadingIcon = Icons.Outlined.Search,
                singleLine = true
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WtaSpacing.ScreenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppFilterType.entries.forEach { type ->
                    SortChip(
                        label = when (type) {
                            AppFilterType.USER -> Strings.userApps
                            AppFilterType.SYSTEM -> Strings.systemApps
                            AppFilterType.ALL -> Strings.allApps
                        },
                        selected = filterType == type,
                        onClick = { filterType = type }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WtaSpacing.ScreenHorizontal, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SortChip(
                    label = Strings.sortByName,
                    selected = sortMode == AppSortMode.NAME,
                    onClick = { sortMode = AppSortMode.NAME }
                )
                SortChip(
                    label = Strings.sortBySize,
                    selected = sortMode == AppSortMode.SIZE,
                    onClick = { sortMode = AppSortMode.SIZE }
                )
                SortChip(
                    label = Strings.sortByTime,
                    selected = sortMode == AppSortMode.INSTALL_TIME,
                    onClick = { sortMode = AppSortMode.INSTALL_TIME }
                )
            }

            when {
                isLoading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                filteredApps.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.Apps,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = Strings.noAppsFound,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                else -> LazyColumn(
                    contentPadding = PaddingValues(
                        horizontal = WtaSpacing.ScreenHorizontal,
                        vertical = 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(WtaSpacing.CardGap)
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        AppLibraryCard(app = app, onClick = { onModifyApp(app.packageName) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SortChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun AppLibraryCard(app: InstalledAppInfo, onClick: () -> Unit) {
    WtaCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                val icon = app.icon
                if (icon != null) {
                    val bitmap = remember(icon) { runCatching { toSafeBitmap(icon) }.getOrNull() }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(Icons.Outlined.Apps, contentDescription = null)
                    }
                } else {
                    Icon(Icons.Outlined.Apps, contentDescription = null)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = formatSize(app.apkSize),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TypeBadge(app.isSystemApp)
                    if (app.hasSplitApks) {
                        Text(
                            text = Strings.splitApkLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TypeBadge(isSystem: Boolean) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isSystem) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        }
    ) {
        Text(
            text = if (isSystem) Strings.systemApp else Strings.userApp,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "-"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.0f KB", kb)
    return String.format(Locale.US, "%.1f MB", kb / 1024.0)
}

private fun toSafeBitmap(drawable: Drawable): Bitmap? {
    if (drawable is BitmapDrawable) {
        drawable.bitmap?.let { return it }
    }
    val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 96
    val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 96
    if (width <= 0 || height <= 0) return null
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

private data class CloneBuildLogState(
    val steps: List<CloneBuildStep>,
    val notes: List<String>,
    val text: String,
    val failed: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppModifyFullScreen(
    packageName: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var app by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var pendingInstallPath by rememberSaveable { mutableStateOf<String?>(null) }
    var showInstallRetryDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(packageName) {
        app = withContext(Dispatchers.IO) {
            runCatching { AppListProvider(context).getAppInfo(packageName) }
                .onFailure { AppLogger.e("AppModifier", "Failed to load app info", it) }
                .getOrNull()
        }
        isLoading = false
    }

    val currentApp = app

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(Strings.menuAppModifier) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = Strings.back)
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                currentApp == null -> Text(
                    text = Strings.appNotFound,
                    modifier = Modifier.align(Alignment.Center)
                )
                else -> AppModifyContent(
                    app = currentApp,
                    snackbarHostState = snackbarHostState,
                    onBack = onBack,
                    onResult = { result ->
                        when (result) {
                            is AppModifyResult.CloneSuccess -> {
                                if (result.installerLaunched) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar(Strings.cloneInstall)
                                        onBack()
                                    }
                                } else {
                                    pendingInstallPath = result.apkPath
                                    showInstallRetryDialog = true
                                }
                            }
                            is AppModifyResult.Error -> Unit
                        }
                    }
                )
            }
        }
    }

    if (showInstallRetryDialog && pendingInstallPath != null) {
        WtaAlertDialog(
            onDismissRequest = { showInstallRetryDialog = false },
            title = Strings.cloneInstall,
            text = Strings.cloneStepInstallerManual,
            confirmButton = {
                TextButton(onClick = {
                    val path = pendingInstallPath ?: return@TextButton
                    showInstallRetryDialog = false
                    runCatching { ApkInstaller.install(context, File(path)) }
                }) { Text(Strings.retry) }
            },
            dismissButton = {
                TextButton(onClick = { showInstallRetryDialog = false }) { Text(Strings.close) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppModifyContent(
    app: InstalledAppInfo,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onResult: (AppModifyResult) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appCloner = remember(app.packageName) { AppCloner(context) }

    val defaultPackage = remember(app.packageName) { ClonePackageNames.generate(app.packageName) }

    val pristineState = remember(app.packageName) {
        AppModifierEditState(newAppName = app.appName, newPackageName = defaultPackage)
    }
    var editState by remember(app.packageName) { mutableStateOf(pristineState) }
    val latestState = rememberUpdatedState(editState)

    LaunchedEffect(app.packageName) {
        val restored = withContext(Dispatchers.IO) {
            CloneSettingsStore.load(context, app.packageName)
        } ?: return@LaunchedEffect
        if (editState == pristineState) {
            editState = AppModifierEditState.fromSnapshot(app, restored)
        }
    }
    var installCopyExpanded by rememberSaveable(app.packageName) { mutableStateOf(true) }
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var progressText by remember { mutableStateOf("") }
    var buildLog by remember { mutableStateOf<CloneBuildLogState?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            scope.launch {
                val path = withContext(Dispatchers.IO) {
                    runCatching {
                        val dir = File(context.filesDir, "app_modifier_icons").apply { mkdirs() }
                        val target = File(dir, "icon_${System.currentTimeMillis()}.png")
                        context.contentResolver.openInputStream(it)?.use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        }
                        target.absolutePath
                    }.getOrNull()
                }
                if (path != null) editState = editState.copy(newIconPath = path, newIconUri = it)
            }
        }
    }

    fun importSplash(uri: android.net.Uri, isVideo: Boolean) {
        scope.launch {
            val path = withContext(Dispatchers.IO) {
                runCatching { SplashStorage.saveMediaFromUri(context, uri, isVideo) }.getOrNull()
            }
            if (path != null) {
                editState = editState.copy(
                    splashMediaUri = uri,
                    splashConfig = editState.splashConfig.copy(
                        mediaPath = path,
                        type = if (isVideo) SplashType.VIDEO else SplashType.IMAGE
                    )
                )
            }
        }
    }

    val splashImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { importSplash(it, false) } }

    val splashVideoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { importSplash(it, true) } }

    DisposableEffect(app.packageName) {
        onDispose {
            runCatching {
                CloneSettingsStore.save(context, app.packageName, latestState.value.toSnapshot())
            }
        }
    }

    val packageError: String? = remember(editState.newPackageName, app.packageName) {
        val candidate = editState.newPackageName.trim()
        when {
            candidate.isBlank() -> null
            !ClonePackageNames.isValid(candidate) -> Strings.packageNameInvalidFormat
            candidate == app.packageName -> Strings.appModifierPackageInUse
            else -> null
        }
    }

    val blockedReason: String? = remember(app.hasSplitApks) {
        if (app.hasSplitApks) Strings.appModifierSplitApkUnsupported else null
    }

    var sourceAnalysis by remember { mutableStateOf<CloneSourceAnalysis?>(null) }
    var presets by remember { mutableStateOf<List<ClonePreset>>(emptyList()) }
    var showPresetNameDialog by remember { mutableStateOf(false) }
    var presetNameDraft by remember { mutableStateOf("") }
    var presetMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        presets = withContext(Dispatchers.IO) { ClonePresetStore.load(context) }
    }
    var showPermissionSheet by remember { mutableStateOf(false) }

    LaunchedEffect(app.packageName) {
        sourceAnalysis = null
        val info = app
        sourceAnalysis = withContext(Dispatchers.IO) {
            CloneSourceAnalyzer.analyze(context, info)
        }
    }

    val compatibilityPlan: CloneCompatibilityPlan = remember(
        editState.splashEnabled,
        editState.activationEnabled,
        editState.announcementEnabled,
        editState.ads.enabled
    ) {
        CloneCompatibility.plan(
            hasEnhancements = editState.splashEnabled || editState.activationEnabled ||
                editState.announcementEnabled || editState.ads.enabled,
            canInstallInApp = ApkInstaller.canInstallFromThisApp(context)
        )
    }

    fun runClone() {
        if (isProcessing) return
        if (blockedReason != null) return
        if (packageError != null) return
        val config = editState.toConfig(app).copy(
            newPackageName = editState.newPackageName.trim().ifBlank { defaultPackage }
        )
        isProcessing = true
        progress = 0
        progressText = Strings.cloneStepPreflight
        runCatching {
            CloneSettingsStore.save(context, app.packageName, editState.toSnapshot())
        }
        scope.launch {
            val result = runCatching {
                appCloner.cloneAndInstall(config) { value, label ->
                    progress = value
                    progressText = label
                }
            }.getOrElse { error ->
                AppLogger.e("AppModifier", "Clone failed", error)
                AppModifyResult.Error(error.message ?: Strings.failed)
            }
            isProcessing = false
            buildLog = when (result) {
                is AppModifyResult.CloneSuccess -> CloneBuildLogState(
                    steps = result.report.snapshot(),
                    notes = result.report.notesSnapshot(),
                    text = result.report.toText(),
                    failed = false
                )
                is AppModifyResult.Error -> CloneBuildLogState(
                    steps = result.report.snapshot(),
                    notes = result.report.notesSnapshot(),
                    text = (result.message + "\n" + result.report.toText()).trim(),
                    failed = true
                )
            }
            onResult(result)
        }
    }

    fun copyLog() {
        val log = buildLog ?: return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("clone log", log.text))
        scope.launch { snackbarHostState.showSnackbar(Strings.cloneLogCopied) }
    }

    WtaCreateFlowScaffold(
        title = Strings.menuAppModifier,
        onBack = onBack,
        bottomBar = {
            AppModifyBottomBar(
                isProcessing = isProcessing,
                progress = progress,
                progressText = progressText,
                blockedReason = blockedReason ?: packageError,
                onPrimary = { runClone() }
            )
        }
    ) {
        WtaCreateFlowSection(title = Strings.appModifierIdentitySection) {
            IdentityPreviewCard(
                original = app,
                newName = editState.newAppName,
                newPackageName = editState.newPackageName.trim().ifBlank { defaultPackage },
                hasCustomIcon = editState.newIconPath != null
            )

            InstallCopyCard(
                expanded = installCopyExpanded,
                onToggle = { installCopyExpanded = !installCopyExpanded },
                splashEnabled = editState.splashEnabled,
                activationEnabled = editState.activationEnabled,
                adEnabled = editState.ads.enabled,
                onSplashChange = { enabled ->
                    editState = editState.copy(splashEnabled = enabled)
                },
                onActivationChange = { enabled ->
                    editState = editState.copy(activationEnabled = enabled)
                },
                onAdChange = { enabled ->
                    editState = editState.copy(ads = editState.ads.copy(enabled = enabled))
                }
            )

            BasicInfoCard(
                editState = editState,
                packageError = packageError,
                onNameChange = { editState = editState.copy(newAppName = it) },
                onPackageChange = { editState = editState.copy(newPackageName = it) },
                onPickImage = {
                    imagePicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onResetIcon = {
                    editState = editState.copy(newIconPath = null, newIconUri = null)
                }
            )

            CloneCompatibilityCard(plan = compatibilityPlan)

            CloneSourceCard(
                analysis = sourceAnalysis,
                removedPermissions = editState.removedPermissions,
                outputFileName = editState.outputFileName,
                onOutputFileNameChange = {
                    editState = editState.copy(outputFileName = it)
                },
                onManagePermissions = { showPermissionSheet = true }
            )

            ClonePresetCard(
                presets = presets,
                message = presetMessage,
                onSave = {
                    presetNameDraft = editState.newAppName.ifBlank { app.appName }
                    showPresetNameDialog = true
                },
                onApply = { preset ->
                    editState = AppModifierEditState.fromSnapshot(app, preset.settings).copy(
                        removedPermissions = preset.removedPermissions,
                        outputFileName = preset.outputFileName.orEmpty()
                    )
                    presetMessage = preset.name
                },
                onDelete = { preset ->
                    presets = ClonePresetStore.remove(context, preset.id)
                },
                onExport = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(
                        ClipData.newPlainText("clone-presets", ClonePresetStore.encode(presets))
                    )
                    presetMessage = Strings.clonePresetExport
                },
                onImport = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    val raw = clipboard?.primaryClip
                        ?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)
                        ?.coerceToText(context)
                        ?.toString()
                    val imported = ClonePresetStore.decode(raw)
                    if (imported.isEmpty()) {
                        presetMessage = Strings.clonePresetInvalid
                    } else {
                        presets = ClonePresetStore.mergeImport(presets, imported)
                        ClonePresetStore.save(context, presets)
                        presetMessage = "${Strings.clonePresetImported} ${imported.size}"
                    }
                }
            )

            if (showPresetNameDialog) {
                WtaAlertDialog(
                    onDismissRequest = { showPresetNameDialog = false },
                    title = Strings.clonePresetSave,
                    confirmButton = {
                        WtaButton(
                            text = Strings.done,
                            onClick = {
                                val name = presetNameDraft.trim()
                                showPresetNameDialog = false
                                if (name.isNotEmpty()) {
                                    presets = ClonePresetStore.add(
                                        context,
                                        ClonePreset(
                                            name = name,
                                            settings = editState.toSnapshot(),
                                            removedPermissions = editState.removedPermissions,
                                            outputFileName = editState.outputFileName.trim().takeIf { it.isNotBlank() }
                                        )
                                    )
                                    presetMessage = name
                                }
                            },
                            variant = WtaButtonVariant.Primary,
                            size = WtaButtonSize.Small
                        )
                    },
                    dismissButton = {
                        WtaButton(
                            text = Strings.cancel,
                            onClick = { showPresetNameDialog = false },
                            variant = WtaButtonVariant.Text,
                            size = WtaButtonSize.Small
                        )
                    },
                    content = {
                        WtaTextField(
                            value = presetNameDraft,
                            onValueChange = { presetNameDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = Strings.clonePresetNameHint,
                            singleLine = true
                        )
                    }
                )
            }

            val analysis = sourceAnalysis
            if (showPermissionSheet && analysis != null) {
                ClonePermissionDialog(
                    permissions = analysis.permissions,
                    removed = editState.removedPermissions,
                    onToggle = { permission ->
                        val current = editState.removedPermissions
                        editState = editState.copy(
                            removedPermissions = if (permission in current) {
                                current - permission
                            } else {
                                current + permission
                            }
                        )
                    },
                    onDismiss = { showPermissionSheet = false }
                )
            }
        }

        WtaCreateFlowSection(title = Strings.appConfig) {
            ActivationCodeCard(
                enabled = editState.activationEnabled,
                activationCodes = editState.activationCodes,
                requireEveryTime = editState.activationRequireEveryTime,
                dialogConfig = editState.activationDialogConfig,
                remoteConfig = editState.activationRemoteConfig,
                onEnabledChange = { editState = editState.copy(activationEnabled = it) },
                onCodesChange = { editState = editState.copy(activationCodes = it) },
                onRequireEveryTimeChange = {
                    editState = editState.copy(activationRequireEveryTime = it)
                },
                onDialogConfigChange = {
                    editState = editState.copy(activationDialogConfig = it)
                },
                onRemoteConfigChange = {
                    editState = editState.copy(activationRemoteConfig = it)
                }
            )

            AnnouncementCard(
                enabled = editState.announcementEnabled,
                announcement = editState.announcement,
                onEnabledChange = { editState = editState.copy(announcementEnabled = it) },
                onAnnouncementChange = { editState = editState.copy(announcement = it) }
            )

            SplashScreenCard(
                enabled = editState.splashEnabled,
                splashConfig = editState.splashConfig,
                splashMediaUri = editState.splashMediaUri,
                savedSplashPath = editState.splashConfig.mediaPath,
                onEnabledChange = { editState = editState.copy(splashEnabled = it) },
                onSelectImage = { splashImagePicker.launch("image/*") },
                onSelectVideo = { splashVideoPicker.launch("video/*") },
                onDurationChange = {
                    editState = editState.copy(splashConfig = editState.splashConfig.copy(duration = it))
                },
                onClickToSkipChange = {
                    editState = editState.copy(
                        splashConfig = editState.splashConfig.copy(clickToSkip = it)
                    )
                },
                onShowCountdownChange = {
                    editState = editState.copy(
                        splashConfig = editState.splashConfig.copy(showCountdown = it)
                    )
                },
                onOrientationChange = {
                    editState = editState.copy(
                        splashConfig = editState.splashConfig.copy(orientation = it)
                    )
                },
                onFillScreenChange = {
                    editState = editState.copy(
                        splashConfig = editState.splashConfig.copy(fillScreen = it)
                    )
                },
                onEnableAudioChange = {
                    editState = editState.copy(
                        splashConfig = editState.splashConfig.copy(enableAudio = it)
                    )
                },
                onVideoTrimChange = { startMs, endMs, totalDurationMs ->
                    editState = editState.copy(
                        splashConfig = editState.splashConfig.copy(
                            videoStartMs = startMs,
                            videoEndMs = endMs,
                            videoDurationMs = totalDurationMs
                        )
                    )
                },
                onClearMedia = {
                    editState = editState.copy(
                        splashMediaUri = null,
                        splashConfig = editState.splashConfig.copy(mediaPath = null)
                    )
                }
            )

            CloneAdCard(
                ads = editState.ads,
                appName = editState.newAppName,
                onAdsChange = { editState = editState.copy(ads = it) }
            )

            buildLog?.let { log ->
                CloneBuildLogCard(
                    log = log,
                    onRetry = { runClone() },
                    onCopy = { copyLog() }
                )
            }
        }
    }
}

@Composable
private fun InstallCopyCard(
    expanded: Boolean,
    onToggle: () -> Unit,
    splashEnabled: Boolean,
    activationEnabled: Boolean,
    adEnabled: Boolean,
    onSplashChange: (Boolean) -> Unit,
    onActivationChange: (Boolean) -> Unit,
    onAdChange: (Boolean) -> Unit
) {
    WtaSettingCard {
        WtaChoiceRow(
            title = Strings.cloneInstall,
            icon = Icons.Outlined.ContentCopy,
            subtitle = Strings.cloneModeDesc.ifDescriptionsShown(),
            value = Strings.cloneStartupOptions,
            isExpanded = expanded,
            onClick = onToggle
        )
        AnimatedVisibility(
            visible = expanded,
            enter = CardExpandTransition,
            exit = CardCollapseTransition
        ) {
            Column {
                WtaSectionDivider()
                WtaToggleRow(
                    title = Strings.splashScreen,
                    checked = splashEnabled,
                    onCheckedChange = onSplashChange
                )
                WtaToggleRow(
                    title = Strings.activationCode,
                    checked = activationEnabled,
                    onCheckedChange = onActivationChange
                )
                WtaToggleRow(
                    title = Strings.cloneOptionAd,
                    subtitle = Strings.cloneOptionAdDesc.ifDescriptionsShown(),
                    checked = adEnabled,
                    onCheckedChange = onAdChange
                )
            }
        }
    }
}

@Composable
private fun CloneCompatibilityCard(plan: CloneCompatibilityPlan) {
    WtaCard(tone = WtaCardTone.Surface) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Storage,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = Strings.cloneCompatTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = Strings.cloneCompatDevice(
                    plan.environment.sdkInt,
                    plan.environment.manufacturer.ifBlank { plan.environment.brand }
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            plan.warnings.forEach { warning ->
                Text(
                    text = when (warning) {
                        CloneCompatWarning.UNKNOWN_SOURCES_REQUIRED -> Strings.cloneCompatUnknownSources
                        CloneCompatWarning.VENDOR_INSTALL_GUARD -> Strings.cloneCompatVendorGuard
                        CloneCompatWarning.RESTRICTED_SETTINGS -> Strings.cloneCompatRestrictedSettings
                        CloneCompatWarning.SIDELOAD_HARDENING -> Strings.cloneCompatSideloadHardening
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CloneBuildLogCard(
    log: CloneBuildLogState,
    onRetry: () -> Unit,
    onCopy: () -> Unit
) {
    WtaCard(tone = if (log.failed) WtaCardTone.Critical else WtaCardTone.Surface) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (log.failed) Icons.Filled.Error else Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (log.failed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = Strings.cloneBuildLogTitle,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (log.steps.isEmpty()) {
                Text(
                    text = Strings.cloneLogEmpty,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            log.steps.forEach { step ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = when (step.status) {
                            CloneStepStatus.DONE -> "✓"
                            CloneStepStatus.FAILED -> "✕"
                            CloneStepStatus.SKIPPED -> "–"
                            CloneStepStatus.RUNNING -> "…"
                            CloneStepStatus.PENDING -> "·"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when (step.status) {
                            CloneStepStatus.FAILED -> MaterialTheme.colorScheme.error
                            CloneStepStatus.DONE -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.width(16.dp)
                    )
                    Text(
                        text = step.label,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f)
                    )
                    if (!step.detail.isNullOrBlank()) {
                        Text(
                            text = step.detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                }
            }
            log.notes.forEach { note ->
                Text(
                    text = "• $note",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (log.failed) {
                    WtaButton(
                        onClick = onRetry,
                        text = Strings.retry,
                        variant = WtaButtonVariant.Tonal,
                        size = WtaButtonSize.Small,
                        leadingIcon = Icons.Outlined.Refresh
                    )
                }
                WtaButton(
                    onClick = onCopy,
                    text = Strings.cloneCopyLog,
                    variant = WtaButtonVariant.Text,
                    size = WtaButtonSize.Small
                )
            }
        }
    }
}

@Composable
private fun IdentityPreviewCard(
    original: InstalledAppInfo,
    newName: String,
    newPackageName: String,
    hasCustomIcon: Boolean
) {
    WtaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AppIconBox(original.icon)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Strings.originalApp,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "→",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (hasCustomIcon) {
                    Text(
                        text = Strings.newIcon,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = Strings.copy,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        IdentitySide(label = original.appName, value = original.packageName)
        Spacer(Modifier.height(6.dp))
        IdentitySide(
            label = newName.ifBlank { original.appName },
            value = newPackageName,
            accent = true
        )
    }
}

@Composable
private fun IdentitySide(label: String, value: String, accent: Boolean = false) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AppIconBox(icon: Drawable?) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            val bitmap = remember(icon) { runCatching { toSafeBitmap(icon) }.getOrNull() }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(Icons.Outlined.Apps, contentDescription = null)
            }
        } else {
            Icon(Icons.Outlined.Apps, contentDescription = null)
        }
    }
}

@Composable
private fun BasicInfoCard(
    editState: AppModifierEditState,
    packageError: String?,
    onNameChange: (String) -> Unit,
    onPackageChange: (String) -> Unit,
    onPickImage: () -> Unit,
    onResetIcon: () -> Unit
) {
    WtaCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WtaTextField(
                value = editState.newAppName,
                onValueChange = onNameChange,
                modifier = Modifier.fillMaxWidth(),
                label = Strings.newAppName,
                singleLine = true
            )
            WtaTextField(
                value = editState.newPackageName,
                onValueChange = onPackageChange,
                modifier = Modifier.fillMaxWidth(),
                label = Strings.newPackageName,
                singleLine = true,
                isError = packageError != null,
                supportingText = packageError
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                WtaButton(
                    onClick = onPickImage,
                    text = Strings.selectIcon,
                    variant = WtaButtonVariant.Tonal,
                    size = WtaButtonSize.Small,
                    leadingIcon = Icons.Outlined.Image
                )
                if (editState.newIconPath != null) {
                    Spacer(Modifier.width(8.dp))
                    WtaButton(
                        onClick = onResetIcon,
                        text = Strings.reset,
                        variant = WtaButtonVariant.Text,
                        size = WtaButtonSize.Small
                    )
                }
            }
        }
    }
}

@Composable
private fun AppModifyBottomBar(
    isProcessing: Boolean,
    progress: Int,
    progressText: String,
    blockedReason: String?,
    onPrimary: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = WtaSpacing.ScreenHorizontal,
                    vertical = WtaSpacing.ScreenVertical
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (blockedReason != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Error,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = blockedReason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            if (isProcessing) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "$progressText $progress%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            WtaButton(
                onClick = onPrimary,
                text = Strings.cloneInstall,
                modifier = Modifier.fillMaxWidth(),
                variant = WtaButtonVariant.Primary,
                size = WtaButtonSize.Large,
                enabled = !isProcessing && blockedReason == null,
                leadingIcon = Icons.Outlined.ContentCopy
            )
        }
    }
}


@Composable
private fun CloneSourceCard(
    analysis: CloneSourceAnalysis?,
    removedPermissions: List<String>,
    outputFileName: String,
    onOutputFileNameChange: (String) -> Unit,
    onManagePermissions: () -> Unit
) {
    WtaCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = Strings.cloneSourceTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (analysis == null) {
            Text(
                text = Strings.loading,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            CloneSourceRow(
                Strings.cloneSourceVersion,
                "${analysis.versionName} (${analysis.versionCode})"
            )
            CloneSourceRow(Strings.cloneSourceSize, CloneSourceAnalyzer.formatSize(analysis.apkSizeBytes))
            CloneSourceRow(Strings.cloneSourceSdk, "${analysis.minSdk} / ${analysis.targetSdk}")
            CloneSourceRow(
                Strings.cloneSourceArch,
                analysis.architectures.joinToString(", ").ifBlank { Strings.cloneSourceNone }
            )
            CloneSourceRow(
                Strings.cloneSourceComponents,
                "${analysis.activityCount} / ${analysis.serviceCount} / ${analysis.receiverCount}"
            )
            CloneSourceRow(
                Strings.cloneSourcePermissions,
                if (removedPermissions.isEmpty()) {
                    analysis.permissions.size.toString()
                } else {
                    "${analysis.permissions.size - removedPermissions.size} / ${analysis.permissions.size}"
                }
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        WtaButton(
            text = Strings.cloneSourceManagePermissions,
            onClick = onManagePermissions,
            variant = WtaButtonVariant.Outlined,
            size = WtaButtonSize.Small
        )
        Spacer(modifier = Modifier.height(12.dp))
        WtaTextField(
            value = outputFileName,
            onValueChange = onOutputFileNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = Strings.cloneSourceOutputName,
            placeholder = Strings.cloneSourceOutputNameHint,
            singleLine = true
        )
    }
}

@Composable
private fun CloneSourceRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ClonePermissionDialog(
    permissions: List<String>,
    removed: List<String>,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit
) {
    WtaAlertDialog(
        onDismissRequest = onDismiss,
        title = Strings.cloneSourceManagePermissions,
        confirmButton = {
            WtaButton(
                text = Strings.done,
                onClick = onDismiss,
                variant = WtaButtonVariant.Primary,
                size = WtaButtonSize.Small
            )
        },
        content = {
            Text(
                text = Strings.cloneSourceRemoveWarning,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                items(permissions) { permission ->
                    val isRemoved = permission in removed
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(permission) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = !isRemoved, onCheckedChange = { onToggle(permission) })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = permission.substringAfterLast('.'),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (CloneSourceAnalysis.isRisky(permission)) {
                                Text(
                                    text = Strings.cloneSourceRisky,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}


@Composable
private fun ClonePresetCard(
    presets: List<ClonePreset>,
    message: String?,
    onSave: () -> Unit,
    onApply: (ClonePreset) -> Unit,
    onDelete: (ClonePreset) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    WtaCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = Strings.clonePresetTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (presets.isEmpty()) {
            Text(
                text = Strings.clonePresetEmpty,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                items(presets) { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onApply(preset) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = preset.settings.packageName.ifBlank { preset.settings.appName },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = Strings.clonePresetDelete,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .clickable { onDelete(preset) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
        if (message != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WtaButton(
                text = Strings.clonePresetSave,
                onClick = onSave,
                variant = WtaButtonVariant.Outlined,
                size = WtaButtonSize.Small
            )
            WtaButton(
                text = Strings.clonePresetExport,
                onClick = onExport,
                variant = WtaButtonVariant.Text,
                size = WtaButtonSize.Small
            )
            WtaButton(
                text = Strings.clonePresetImport,
                onClick = onImport,
                variant = WtaButtonVariant.Text,
                size = WtaButtonSize.Small
            )
        }
    }
}
