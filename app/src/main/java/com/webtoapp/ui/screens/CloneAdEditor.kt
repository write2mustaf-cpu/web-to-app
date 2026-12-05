package com.webtoapp.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.webtoapp.util.BoundedBitmaps
import com.webtoapp.core.appmodifier.CloneAdAction
import com.webtoapp.core.appmodifier.CloneAdAnimation
import com.webtoapp.core.appmodifier.CloneAdBackgroundType
import com.webtoapp.core.appmodifier.CloneAdButton
import com.webtoapp.core.appmodifier.CloneAdButtonEvent
import com.webtoapp.core.appmodifier.CloneAdButtonStyle
import com.webtoapp.core.appmodifier.CloneAdConfig
import com.webtoapp.core.appmodifier.CloneAdFormat
import com.webtoapp.core.appmodifier.CloneAdItem
import com.webtoapp.core.appmodifier.CloneAdMediaStore
import com.webtoapp.core.appmodifier.CloneAdSlide
import com.webtoapp.core.appmodifier.CloneAdTemplate
import com.webtoapp.core.appmodifier.CloneAdTheme
import com.webtoapp.core.appmodifier.CloneAdTrigger
import com.webtoapp.core.appmodifier.newCloneAdId
import com.webtoapp.core.i18n.Strings
import com.webtoapp.ui.design.WtaAlertDialog
import com.webtoapp.ui.design.WtaButton
import com.webtoapp.ui.design.WtaButtonSize
import com.webtoapp.ui.design.WtaButtonVariant
import com.webtoapp.ui.design.WtaCard
import com.webtoapp.ui.design.WtaCardTone
import com.webtoapp.ui.design.WtaSectionDivider
import com.webtoapp.ui.design.WtaSegmentedRow
import com.webtoapp.ui.design.WtaSelectableRow
import com.webtoapp.ui.design.WtaSettingCard
import com.webtoapp.ui.design.WtaSpacing
import com.webtoapp.ui.design.WtaSwitch
import com.webtoapp.ui.design.WtaTextField
import com.webtoapp.ui.design.WtaToggleRow
import com.webtoapp.ui.theme.ifDescriptionsShown
import com.webtoapp.util.GsonProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CloneAdCard(
    ads: CloneAdConfig,
    appName: String,
    onAdsChange: (CloneAdConfig) -> Unit
) {
    var editingId by remember { mutableStateOf<String?>(null) }
    var previewItem by remember { mutableStateOf<CloneAdItem?>(null) }
    var templatePickerVisible by remember { mutableStateOf(false) }
    var jsonMode by remember { mutableStateOf<JsonMode?>(null) }
    var previewCount by remember { mutableIntStateOf(0) }

    val editing = ads.items.firstOrNull { it.id == editingId }

    fun updateItem(item: CloneAdItem) {
        onAdsChange(
            ads.copy(items = ads.items.map { if (it.id == item.id) item.sanitized() else it })
        )
    }

    WtaSettingCard {
        WtaToggleRow(
            title = Strings.cloneAdTitle,
            subtitle = Strings.cloneAdDesc.ifDescriptionsShown(),
            checked = ads.enabled,
            onCheckedChange = { onAdsChange(ads.copy(enabled = it)) }
        )
        AnimatedVisibility(visible = ads.enabled) {
            Column {
                WtaSectionDivider()
                Column(
                    modifier = Modifier.padding(
                        horizontal = WtaSpacing.RowHorizontal,
                        vertical = WtaSpacing.ContentGap
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (ads.items.isEmpty()) {
                        Text(
                            text = Strings.cloneAdEmpty,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        ads.items.forEach { item ->
                            AdItemRow(
                                item = item,
                                onToggle = { updateItem(item.copy(enabled = it)) },
                                onEdit = { editingId = item.id },
                                onDuplicate = {
                                    onAdsChange(
                                        ads.copy(
                                            items = ads.items + item.copy(
                                                id = newCloneAdId(),
                                                name = item.name + " *"
                                            )
                                        )
                                    )
                                },
                                onDelete = {
                                    onAdsChange(ads.copy(items = ads.items.filterNot { it.id == item.id }))
                                }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WtaButton(
                            onClick = {
                                val item = CloneAdItem(name = Strings.cloneAdTitle)
                                onAdsChange(ads.copy(items = ads.items + item, enabled = true))
                                editingId = item.id
                            },
                            text = Strings.cloneAdAdd,
                            variant = WtaButtonVariant.Tonal,
                            size = WtaButtonSize.Small,
                            leadingIcon = Icons.Outlined.Add
                        )
                        WtaButton(
                            onClick = { templatePickerVisible = true },
                            text = Strings.cloneAdTemplate,
                            variant = WtaButtonVariant.Text,
                            size = WtaButtonSize.Small
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WtaButton(
                            onClick = { jsonMode = JsonMode.EXPORT },
                            text = Strings.cloneAdExport,
                            variant = WtaButtonVariant.Text,
                            size = WtaButtonSize.Small
                        )
                        WtaButton(
                            onClick = { jsonMode = JsonMode.IMPORT },
                            text = Strings.cloneAdImport,
                            variant = WtaButtonVariant.Text,
                            size = WtaButtonSize.Small
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Strings.cloneAdPreviewShown(previewCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { previewCount = 0 }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(Strings.cloneAdResetState, style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    val first = ads.items.firstOrNull()
                    if (first != null) {
                        WtaButton(
                            onClick = {
                                previewCount++
                                previewItem = first
                            },
                            text = Strings.cloneAdTestShow,
                            variant = WtaButtonVariant.Outlined,
                            size = WtaButtonSize.Small,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    editing?.let { item ->
        CloneAdEditorDialog(
            item = item,
            onDismiss = { editingId = null },
            onSave = { updated ->
                updateItem(updated)
                editingId = null
            }
        )
    }

    previewItem?.let { item ->
        CloneAdPreviewDialog(item = item, appName = appName, onDismiss = { previewItem = null })
    }

    if (templatePickerVisible) {
        WtaAlertDialog(
            onDismissRequest = { templatePickerVisible = false },
            title = Strings.cloneAdAdd,
            confirmButton = {
                TextButton(onClick = { templatePickerVisible = false }) { Text(Strings.cancel) }
            },
            content = {
                CloneAdTemplate.entries.forEach { template ->
                    WtaSelectableRow(
                        title = Strings.cloneAdTemplateLabel(template.name),
                        selected = false,
                        onClick = {
                            val item = CloneAdConfig.preset(template, appName)
                            onAdsChange(
                                ads.copy(items = ads.items + item, enabled = true)
                            )
                            templatePickerVisible = false
                            editingId = item.id
                        }
                    )
                }
            }
        )
    }

    jsonMode?.let { mode ->
        CloneAdJsonDialog(
            mode = mode,
            ads = ads,
            onDismiss = { jsonMode = null },
            onImport = { imported ->
                onAdsChange(imported)
                jsonMode = null
            }
        )
    }
}

private enum class JsonMode { EXPORT, IMPORT }

@Composable
private fun AdItemRow(
    item: CloneAdItem,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name.ifBlank { item.title }.ifBlank { Strings.cloneAdTitle },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = Strings.cloneAdFormatLabel(item.format.name) + " · " +
                            Strings.cloneAdTriggerLabel(item.schedule.trigger.name) +
                            " · #" + item.priority,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                WtaSwitch(checked = item.enabled, onCheckedChange = onToggle)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(Strings.cloneAdEdit, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onDuplicate, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text(Strings.cloneAdDuplicate, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun CloneAdEditorDialog(
    item: CloneAdItem,
    onDismiss: () -> Unit,
    onSave: (CloneAdItem) -> Unit
) {
    var draft by remember(item.id) { mutableStateOf(item) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            scope.launch {
                val path = withContext(Dispatchers.IO) { CloneAdMediaStore.saveFromUri(context, it) }
                if (path != null) draft = draft.copy(mediaAsset = path, mediaIsVideo = false)
            }
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            scope.launch {
                val path = withContext(Dispatchers.IO) { CloneAdMediaStore.saveFromUri(context, it) }
                if (path != null) draft = draft.copy(mediaAsset = path, mediaIsVideo = true)
            }
        }
    }

    var slideMediaTarget by remember { mutableStateOf<String?>(null) }
    var slideMediaIsVideo by remember { mutableStateOf(false) }
    var stepsTarget by remember { mutableStateOf<CloneAdButton?>(null) }
    var showSimulator by remember { mutableStateOf(false) }

    val slideMediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val targetId = slideMediaTarget
        val isVideo = slideMediaIsVideo
        slideMediaTarget = null
        if (uri != null && targetId != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) { CloneAdMediaStore.saveFromUri(context, uri) }
                if (path != null) {
                    draft = draft.copy(
                        slides = draft.slides.map { slide ->
                            if (slide.id != targetId) {
                                slide
                            } else if (isVideo) {
                                slide.copy(videoAsset = path, imageAsset = null)
                            } else {
                                slide.copy(imageAsset = path, videoAsset = null)
                            }
                        }
                    )
                }
            }
        }
    }

    val backgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) { CloneAdMediaStore.saveFromUri(context, uri) }
                if (path != null) {
                    draft = draft.copy(background = draft.background.copy(imageAsset = path))
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Strings.cloneAdEdit,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = Strings.close)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FieldText(
                        label = Strings.cloneAdName,
                        value = draft.name,
                        onChange = { draft = draft.copy(name = it) }
                    )

                    EnumList(
                        label = Strings.cloneAdFormat,
                        options = CloneAdFormat.entries.map { it.name to Strings.cloneAdFormatLabel(it.name) },
                        selectedKey = draft.format.name,
                        onSelect = { key ->
                            draft = draft.copy(format = CloneAdFormat.valueOf(key))
                        }
                    )

                    EnumList(
                        label = Strings.cloneAdTemplate,
                        options = CloneAdTemplate.entries.map {
                            it.name to Strings.cloneAdTemplateLabel(it.name)
                        },
                        selectedKey = draft.template.name,
                        onSelect = { key ->
                            val template = CloneAdTemplate.valueOf(key)
                            val preset = CloneAdConfig.preset(template, draft.title)
                            draft = draft.copy(
                                template = template,
                                format = if (template == CloneAdTemplate.NONE) draft.format else preset.format,
                                schedule = if (template == CloneAdTemplate.NONE) draft.schedule else preset.schedule,
                                appearance = if (template == CloneAdTemplate.NONE) draft.appearance else preset.appearance,
                                activationInput = if (template == CloneAdTemplate.NONE) {
                                    draft.activationInput
                                } else {
                                    preset.activationInput
                                }
                            )
                        }
                    )

                    FieldInt(
                        label = Strings.cloneAdPriority,
                        value = draft.priority,
                        onChange = { draft = draft.copy(priority = it) }
                    )

                    FieldText(
                        label = Strings.cloneAdTitleField,
                        value = draft.title,
                        onChange = { draft = draft.copy(title = it) }
                    )
                    FieldText(
                        label = Strings.cloneAdBodyField,
                        value = draft.body,
                        onChange = { draft = draft.copy(body = it) },
                        singleLine = false,
                        maxLines = 5
                    )
                    FieldSwitch(
                        label = Strings.cloneAdRichText,
                        checked = draft.bodyIsHtml,
                        onChange = { draft = draft.copy(bodyIsHtml = it) }
                    )

                    SectionLabel(Strings.cloneAdMedia)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WtaButton(
                            onClick = { imagePicker.launch("image/*") },
                            text = Strings.cloneAdPickImage,
                            variant = WtaButtonVariant.Tonal,
                            size = WtaButtonSize.Small
                        )
                        WtaButton(
                            onClick = { videoPicker.launch("video/*") },
                            text = Strings.cloneAdPickVideo,
                            variant = WtaButtonVariant.Tonal,
                            size = WtaButtonSize.Small
                        )
                    }
                    if (draft.mediaAsset != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = File(draft.mediaAsset!!).name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            TextButton(onClick = {
                                CloneAdMediaStore.delete(draft.mediaAsset)
                                draft = draft.copy(mediaAsset = null)
                            }) { Text(Strings.cloneAdClearMedia, style = MaterialTheme.typography.labelSmall) }
                        }
                    }

                    SectionLabel(Strings.cloneAdButtons)
                    draft.buttons.forEachIndexed { index, button ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FieldText(
                                label = "${Strings.cloneAdButtonLabel} ${index + 1}",
                                value = button.label,
                                onChange = { value ->
                                    draft = draft.copy(
                                        buttons = draft.buttons.toMutableList().also {
                                            it[index] = it[index].copy(label = value)
                                        }
                                    )
                                }
                            )
                            EnumList(
                                label = Strings.cloneAdAction,
                                options = CloneAdAction.entries.map {
                                    it.name to Strings.cloneAdActionLabel(it.name)
                                },
                                selectedKey = button.action.name,
                                onSelect = { key ->
                                    draft = draft.copy(
                                        buttons = draft.buttons.toMutableList().also {
                                            it[index] = it[index].copy(action = CloneAdAction.valueOf(key))
                                        }
                                    )
                                }
                            )
                            if (button.action != CloneAdAction.CLOSE && button.action != CloneAdAction.CONTINUE) {
                                FieldText(
                                    label = Strings.cloneAdButtonValue,
                                    value = button.value,
                                    onChange = { value ->
                                        draft = draft.copy(
                                            buttons = draft.buttons.toMutableList().also {
                                                it[index] = it[index].copy(value = value)
                                            }
                                        )
                                    }
                                )
                            }
                            FieldText(
                                label = Strings.cloneLinkIcon,
                                value = button.icon,
                                onChange = { icon ->
                                    draft = draft.copy(
                                        buttons = draft.buttons.toMutableList().also {
                                            it[index] = it[index].copy(icon = icon)
                                        }
                                    )
                                }
                            )
                            EnumList(
                                label = Strings.cloneAdButtonStyle,
                                options = CloneAdButtonStyle.entries.map {
                                    it.name to it.name.lowercase().replaceFirstChar { c -> c.uppercase() }
                                },
                                selectedKey = button.style.name,
                                onSelect = { key ->
                                    draft = draft.copy(
                                        buttons = draft.buttons.toMutableList().also {
                                            it[index] = it[index].copy(style = CloneAdButtonStyle.valueOf(key))
                                        }
                                    )
                                }
                            )
                            EnumList(
                                label = Strings.cloneButtonEvent,
                                options = CloneAdButtonEvent.entries.map {
                                    it.name to it.name.lowercase().replace('_', ' ')
                                        .replaceFirstChar { c -> c.uppercase() }
                                },
                                selectedKey = button.event.name,
                                onSelect = { key ->
                                    draft = draft.copy(
                                        buttons = draft.buttons.toMutableList().also {
                                            it[index] = it[index].copy(event = CloneAdButtonEvent.valueOf(key))
                                        }
                                    )
                                }
                            )
                            if (button.event == CloneAdButtonEvent.TIMER) {
                                FieldLong(Strings.cloneAdDelay, button.eventDelayMs) { delay ->
                                    draft = draft.copy(
                                        buttons = draft.buttons.toMutableList().also {
                                            it[index] = it[index].copy(eventDelayMs = delay)
                                        }
                                    )
                                }
                            }
                            WtaButton(
                                onClick = { stepsTarget = button },
                                text = "${Strings.cloneButtonSteps} (${button.steps.size})",
                                variant = WtaButtonVariant.Text,
                                size = WtaButtonSize.Small
                            )
                        }
                    }
                    if (draft.buttons.size < CloneAdItem.MAX_BUTTONS) {
                        WtaButton(
                            onClick = {
                                draft = draft.copy(
                                    buttons = draft.buttons + CloneAdButton(
                                        label = Strings.cloneAdButtonLabel,
                                        action = CloneAdAction.CONTINUE
                                    )
                                )
                            },
                            text = Strings.add,
                            variant = WtaButtonVariant.Text,
                            size = WtaButtonSize.Small
                        )
                    }
                    if (draft.buttons.isNotEmpty()) {
                        WtaButton(
                            onClick = { draft = draft.copy(buttons = draft.buttons.dropLast(1)) },
                            text = Strings.delete,
                            variant = WtaButtonVariant.Text,
                            size = WtaButtonSize.Small
                        )
                    }

                    CloneStyleSelector(draft.style) { style -> draft = draft.copy(style = style) }

                    SectionLabel(Strings.cloneLinks)
                    CloneLinksSection(draft) { updated -> draft = updated }

                    SectionLabel(Strings.cloneVariables)
                    CloneVariablesSection(draft) { updated -> draft = updated }

                    WtaButton(
                        onClick = { showSimulator = true },
                        text = Strings.cloneTestRun,
                        variant = WtaButtonVariant.Text,
                        size = WtaButtonSize.Small
                    )

                    SectionLabel(Strings.cloneAdActivationField)
                    FieldSwitch(
                        label = Strings.cloneAdActivationField,
                        checked = draft.activationInput.enabled,
                        onChange = {
                            draft = draft.copy(activationInput = draft.activationInput.copy(enabled = it))
                        }
                    )
                    if (draft.activationInput.enabled) {
                        FieldText(
                            label = Strings.activationCode,
                            value = draft.activationInput.codes.joinToString("\n"),
                            onChange = { value ->
                                draft = draft.copy(
                                    activationInput = draft.activationInput.copy(
                                        codes = value.split('\n', ',').map { it.trim() }.filter { it.isNotEmpty() }
                                    )
                                )
                            },
                            singleLine = false,
                            maxLines = 4
                        )
                        FieldText(
                            label = Strings.cloneAdButtonValue,
                            value = draft.activationInput.placeholder,
                            onChange = {
                                draft = draft.copy(
                                    activationInput = draft.activationInput.copy(placeholder = it)
                                )
                            }
                        )
                        FieldText(
                            label = Strings.cloneAdActivationButton,
                            value = draft.activationInput.buttonLabel,
                            onChange = {
                                draft = draft.copy(
                                    activationInput = draft.activationInput.copy(buttonLabel = it)
                                )
                            }
                        )
                        FieldText(
                            label = Strings.cloneAdActivationSuccess,
                            value = draft.activationInput.successMessage,
                            onChange = {
                                draft = draft.copy(
                                    activationInput = draft.activationInput.copy(successMessage = it)
                                )
                            }
                        )
                        FieldText(
                            label = Strings.cloneAdActivationFailure,
                            value = draft.activationInput.failureMessage,
                            onChange = {
                                draft = draft.copy(
                                    activationInput = draft.activationInput.copy(failureMessage = it)
                                )
                            }
                        )
                    }

                    if (draft.format == CloneAdFormat.CAROUSEL) {
                        SectionLabel(Strings.cloneAdSlides)
                        draft.slides.forEachIndexed { index, slide ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                FieldText(
                                    label = "${Strings.cloneAdTitleField} ${index + 1}",
                                    value = slide.title,
                                    onChange = { value ->
                                        draft = draft.copy(
                                            slides = draft.slides.toMutableList().also {
                                                it[index] = it[index].copy(title = value)
                                            }
                                        )
                                    }
                                )
                                FieldText(
                                    label = "${Strings.cloneAdBodyField} ${index + 1}",
                                    value = slide.body,
                                    onChange = { value ->
                                        draft = draft.copy(
                                            slides = draft.slides.toMutableList().also {
                                                it[index] = it[index].copy(body = value)
                                            }
                                        )
                                    }
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WtaButton(
                                        onClick = {
                                            slideMediaTarget = slide.id
                                            slideMediaIsVideo = false
                                            slideMediaPicker.launch("image/*")
                                        },
                                        text = Strings.cloneAdPickImage,
                                        variant = WtaButtonVariant.Tonal,
                                        size = WtaButtonSize.Small
                                    )
                                    WtaButton(
                                        onClick = {
                                            slideMediaTarget = slide.id
                                            slideMediaIsVideo = true
                                            slideMediaPicker.launch("video/*")
                                        },
                                        text = Strings.cloneAdPickVideo,
                                        variant = WtaButtonVariant.Tonal,
                                        size = WtaButtonSize.Small
                                    )
                                }
                                val slideAsset = slide.imageAsset ?: slide.videoAsset
                                if (slideAsset != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = File(slideAsset).name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        TextButton(onClick = {
                                            CloneAdMediaStore.delete(slideAsset)
                                            draft = draft.copy(
                                                slides = draft.slides.map {
                                                    if (it.id == slide.id) {
                                                        it.copy(imageAsset = null, videoAsset = null)
                                                    } else {
                                                        it
                                                    }
                                                }
                                            )
                                        }) {
                                            Text(
                                                text = Strings.cloneAdClearMedia,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                                FieldColor(
                                    label = Strings.cloneAdSlideBackground,
                                    value = slide.backgroundColor,
                                    onChange = { color ->
                                        draft = draft.copy(
                                            slides = draft.slides.toMutableList().also {
                                                it[index] = it[index].copy(backgroundColor = color)
                                            }
                                        )
                                    }
                                )
                            }
                        }
                        WtaButton(
                            onClick = {
                                draft = draft.copy(slides = draft.slides + CloneAdSlide(id = newCloneAdId()))
                            },
                            text = Strings.cloneAdAddSlide,
                            variant = WtaButtonVariant.Text,
                            size = WtaButtonSize.Small
                        )
                    }

                    SectionLabel(Strings.cloneAdTiming)
                    EnumList(
                        label = Strings.cloneAdTrigger,
                        options = CloneAdTrigger.entries.map {
                            it.name to Strings.cloneAdTriggerLabel(it.name)
                        },
                        selectedKey = draft.schedule.trigger.name,
                        onSelect = { key ->
                            draft = draft.copy(
                                schedule = draft.schedule.copy(trigger = CloneAdTrigger.valueOf(key))
                            )
                        }
                    )
                    FieldInt(
                        label = Strings.cloneAdEveryN,
                        value = draft.schedule.everyNLaunches,
                        onChange = { draft = draft.copy(schedule = draft.schedule.copy(everyNLaunches = it)) }
                    )
                    FieldLong(
                        label = Strings.cloneAdDelay,
                        value = draft.schedule.delayMs,
                        onChange = { draft = draft.copy(schedule = draft.schedule.copy(delayMs = it)) }
                    )
                    FieldLong(
                        label = Strings.cloneAdAutoClose,
                        value = draft.schedule.displayDurationMs,
                        onChange = {
                            draft = draft.copy(schedule = draft.schedule.copy(displayDurationMs = it))
                        }
                    )
                    FieldInt(
                        label = Strings.cloneAdCountdown,
                        value = draft.schedule.countdownSeconds,
                        onChange = {
                            draft = draft.copy(schedule = draft.schedule.copy(countdownSeconds = it))
                        }
                    )
                    FieldLong(
                        label = Strings.cloneAdCloseDelay,
                        value = draft.schedule.closeDelayMs,
                        onChange = { draft = draft.copy(schedule = draft.schedule.copy(closeDelayMs = it)) }
                    )
                    FieldSwitch(
                        label = Strings.cloneAdNeverShow,
                        checked = draft.schedule.allowNeverShowAgain,
                        onChange = {
                            draft = draft.copy(schedule = draft.schedule.copy(allowNeverShowAgain = it))
                        }
                    )
                    SectionLabel(Strings.cloneAdScheduleWindow)
                    FieldText(
                        label = Strings.cloneAdWindowStart,
                        value = formatDate(draft.schedule.startAtMs),
                        onChange = { draft = draft.copy(schedule = draft.schedule.copy(startAtMs = parseDate(it))) }
                    )
                    FieldText(
                        label = Strings.cloneAdWindowEnd,
                        value = formatDate(draft.schedule.endAtMs),
                        onChange = { draft = draft.copy(schedule = draft.schedule.copy(endAtMs = parseDate(it))) }
                    )

                    SectionLabel(Strings.cloneAdTargeting)
                    FieldLong(
                        label = Strings.cloneAdMinVersion,
                        value = draft.targeting.minAppVersionCode,
                        onChange = {
                            draft = draft.copy(targeting = draft.targeting.copy(minAppVersionCode = it))
                        }
                    )
                    FieldLong(
                        label = Strings.cloneAdMaxVersion,
                        value = draft.targeting.maxAppVersionCode,
                        onChange = {
                            draft = draft.copy(targeting = draft.targeting.copy(maxAppVersionCode = it))
                        }
                    )
                    FieldInt(
                        label = Strings.cloneAdMinSdk,
                        value = draft.targeting.minAndroidSdk,
                        onChange = { draft = draft.copy(targeting = draft.targeting.copy(minAndroidSdk = it)) }
                    )
                    FieldInt(
                        label = Strings.cloneAdMaxSdk,
                        value = draft.targeting.maxAndroidSdk,
                        onChange = { draft = draft.copy(targeting = draft.targeting.copy(maxAndroidSdk = it)) }
                    )
                    FieldText(
                        label = Strings.cloneAdLanguages,
                        value = draft.targeting.languages.joinToString(","),
                        onChange = { value ->
                            draft = draft.copy(
                                targeting = draft.targeting.copy(
                                    languages = value.split(',')
                                        .map { it.trim().lowercase(Locale.US) }
                                        .filter { it.isNotEmpty() }
                                )
                            )
                        }
                    )

                    SectionLabel(Strings.cloneAdAppearance)
                    EnumList(
                        label = Strings.cloneAdTheme,
                        options = CloneAdTheme.entries.map { it.name to Strings.cloneAdThemeLabel(it.name) },
                        selectedKey = draft.appearance.theme.name,
                        onSelect = { key ->
                            draft = draft.copy(
                                appearance = draft.appearance.copy(theme = CloneAdTheme.valueOf(key))
                            )
                        }
                    )
                    EnumList(
                        label = Strings.cloneAdEnterAnimation,
                        options = CloneAdAnimation.entries.map {
                            it.name to Strings.cloneAdAnimationLabel(it.name)
                        },
                        selectedKey = draft.appearance.enterAnimation.name,
                        onSelect = { key ->
                            draft = draft.copy(
                                appearance = draft.appearance.copy(
                                    enterAnimation = CloneAdAnimation.valueOf(key)
                                )
                            )
                        }
                    )
                    EnumList(
                        label = Strings.cloneAdExitAnimation,
                        options = CloneAdAnimation.entries.map {
                            it.name to Strings.cloneAdAnimationLabel(it.name)
                        },
                        selectedKey = draft.appearance.exitAnimation.name,
                        onSelect = { key ->
                            draft = draft.copy(
                                appearance = draft.appearance.copy(
                                    exitAnimation = CloneAdAnimation.valueOf(key)
                                )
                            )
                        }
                    )
                    EnumList(
                        label = Strings.cloneAdBackground,
                        options = CloneAdBackgroundType.entries.map {
                            it.name to Strings.cloneAdBackgroundLabel(it.name)
                        },
                        selectedKey = draft.background.type.name,
                        onSelect = { key ->
                            draft = draft.copy(
                                background = draft.background.copy(
                                    type = CloneAdBackgroundType.valueOf(key)
                                )
                            )
                        }
                    )
                    when (draft.background.type) {
                        CloneAdBackgroundType.COLOR -> FieldColor(
                            label = Strings.cloneAdBackgroundColor,
                            value = draft.background.color,
                            onChange = {
                                draft = draft.copy(background = draft.background.copy(color = it))
                            }
                        )
                        CloneAdBackgroundType.GRADIENT -> {
                            FieldColor(
                                label = Strings.cloneAdGradientStart,
                                value = draft.background.gradientStart,
                                onChange = {
                                    draft = draft.copy(
                                        background = draft.background.copy(gradientStart = it)
                                    )
                                }
                            )
                            FieldColor(
                                label = Strings.cloneAdGradientEnd,
                                value = draft.background.gradientEnd,
                                onChange = {
                                    draft = draft.copy(
                                        background = draft.background.copy(gradientEnd = it)
                                    )
                                }
                            )
                        }
                        CloneAdBackgroundType.IMAGE -> {
                            SectionLabel(Strings.cloneAdBackgroundImage)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WtaButton(
                                    onClick = { backgroundPicker.launch("image/*") },
                                    text = Strings.cloneAdPickImage,
                                    variant = WtaButtonVariant.Tonal,
                                    size = WtaButtonSize.Small
                                )
                                if (draft.background.imageAsset != null) {
                                    WtaButton(
                                        onClick = {
                                            CloneAdMediaStore.delete(draft.background.imageAsset)
                                            draft = draft.copy(
                                                background = draft.background.copy(imageAsset = null)
                                            )
                                        },
                                        text = Strings.cloneAdClearMedia,
                                        variant = WtaButtonVariant.Text,
                                        size = WtaButtonSize.Small
                                    )
                                }
                            }
                            draft.background.imageAsset?.let { asset ->
                                Text(
                                    text = File(asset).name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    FieldInt(
                        label = Strings.cloneAdCornerRadius,
                        value = draft.appearance.cornerRadiusDp,
                        onChange = {
                            draft = draft.copy(appearance = draft.appearance.copy(cornerRadiusDp = it))
                        }
                    )
                    FieldInt(
                        label = Strings.cloneAdElevation,
                        value = draft.appearance.elevationDp,
                        onChange = {
                            draft = draft.copy(appearance = draft.appearance.copy(elevationDp = it))
                        }
                    )
                    FieldText(
                        label = Strings.cloneAdDim,
                        value = String.format(Locale.US, "%.2f", draft.appearance.dimAlpha),
                        onChange = { value ->
                            val parsed = value.replace(',', '.').toFloatOrNull()
                            if (parsed != null) {
                                draft = draft.copy(
                                    appearance = draft.appearance.copy(dimAlpha = parsed.coerceIn(0f, 0.9f))
                                )
                            }
                        }
                    )
                    FieldText(
                        label = Strings.cloneAdAccent,
                        value = draft.appearance.accentColor?.let {
                            String.format(Locale.US, "%08X", it)
                        } ?: "",
                        onChange = { value ->
                            val trimmed = value.trim().removePrefix("#")
                            val parsed = trimmed.takeIf { it.length == 8 }?.toLongOrNull(16)?.toInt()
                            draft = draft.copy(
                                appearance = draft.appearance.copy(accentColor = parsed)
                            )
                        }
                    )
                    FieldSwitch(
                        label = Strings.cloneAdShowClose,
                        checked = draft.appearance.showCloseButton,
                        onChange = {
                            draft = draft.copy(appearance = draft.appearance.copy(showCloseButton = it))
                        }
                    )

                    Spacer(Modifier.height(16.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WtaButton(
                        onClick = onDismiss,
                        text = Strings.cancel,
                        variant = WtaButtonVariant.Text,
                        modifier = Modifier.weight(1f)
                    )
                    WtaButton(
                        onClick = { onSave(draft.sanitized()) },
                        text = Strings.save,
                        variant = WtaButtonVariant.Primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    stepsTarget?.let { target ->
        val live = draft.buttons.firstOrNull { it.label == target.label } ?: target
        CloneStepsDialog(
            button = live,
            variables = draft.variables,
            onDismiss = { stepsTarget = null },
            onSave = { steps ->
                stepsTarget = null
                draft = draft.copy(
                    buttons = draft.buttons.map {
                        if (it.label == live.label) it.copy(steps = steps) else it
                    }
                )
            }
        )
    }

    if (showSimulator) {
        CloneAdSimulatorDialog(draft) { showSimulator = false }
    }
}

@Composable
private fun CloneAdPreviewDialog(
    item: CloneAdItem,
    appName: String,
    onDismiss: () -> Unit
) {
    val dark = item.appearance.theme == CloneAdTheme.DARK
    val surfaceColor = if (dark) Color(0xFF14161C) else Color.White
    val titleColor = if (dark) Color(0xFFF2F4F8) else Color(0xFF15171C)
    val bodyColor = if (dark) Color(0xFFB9BFCB) else Color(0xFF5C6270)
    val accent = item.appearance.accentColor?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    val media = remember(item.mediaAsset) {
        item.mediaAsset?.let { path ->
            BoundedBitmaps.decodeBoundedBitmapFile(path)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        WtaCard(tone = WtaCardTone.Highlighted, contentPadding = PaddingValues(0.dp)) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Strings.cloneAdPreview,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = Strings.close)
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(surfaceColor)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (media != null) {
                        Image(
                            bitmap = media.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp),
                            contentScale = ContentScale.Fit
                        )
                    } else if (item.mediaAsset != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .background(Color(0xFF1B1F2A)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                tint = Color.White
                            )
                        }
                    }
                    Text(
                        text = item.title.ifBlank { appName },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor
                    )
                    if (item.body.isNotBlank()) {
                        Text(
                            text = item.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = bodyColor
                        )
                    }
                    if (item.links.isNotEmpty()) {
                        val visibleLinks = item.links.sortedBy { it.order }.take(5)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            visibleLinks.forEach { link ->
                                val chipColor = link.color?.let { Color(it) } ?: accent
                                Surface(
                                    shape = RoundedCornerShape(
                                        if (link.shape == com.webtoapp.core.appmodifier.CloneAdLinkShape.CHIP) 18.dp else 10.dp
                                    ),
                                    color = when (link.shape) {
                                        com.webtoapp.core.appmodifier.CloneAdLinkShape.TEXT -> Color.Transparent
                                        com.webtoapp.core.appmodifier.CloneAdLinkShape.CHIP ->
                                            chipColor.copy(alpha = 0.18f)
                                        else -> chipColor
                                    }
                                ) {
                                    Text(
                                        text = buildString {
                                            if (link.icon.isNotBlank()) append(link.icon).append("  ")
                                            append(link.title.ifBlank { link.url })
                                            if (!link.isSecure()) append("  ⚠")
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = when (link.shape) {
                                            com.webtoapp.core.appmodifier.CloneAdLinkShape.TEXT,
                                            com.webtoapp.core.appmodifier.CloneAdLinkShape.CHIP -> chipColor
                                            else -> Color.White
                                        },
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (item.activationInput.enabled) {
                        WtaTextField(
                            value = "",
                            onValueChange = {},
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = item.activationInput.placeholder.ifBlank {
                                Strings.activationCode
                            },
                            singleLine = true
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item.buttons.forEach { button ->
                            Surface(shape = RoundedCornerShape(12.dp), color = accent) {
                                Text(
                                    text = button.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
private fun CloneAdJsonDialog(
    mode: JsonMode,
    ads: CloneAdConfig,
    onDismiss: () -> Unit,
    onImport: (CloneAdConfig) -> Unit
) {
    val context = LocalContext.current
    var text by remember {
        mutableStateOf(
            if (mode == JsonMode.EXPORT) GsonProvider.gson.toJson(ads) else ""
        )
    }
    var error by remember { mutableStateOf<String?>(null) }

    WtaAlertDialog(
        onDismissRequest = onDismiss,
        title = if (mode == JsonMode.EXPORT) Strings.cloneAdExport else Strings.cloneAdImport,
        confirmButton = {
            TextButton(onClick = {
                if (mode == JsonMode.EXPORT) {
                    val clipboard = context.getSystemService(
                        android.content.Context.CLIPBOARD_SERVICE
                    ) as? android.content.ClipboardManager
                    clipboard?.setPrimaryClip(
                        android.content.ClipData.newPlainText("clone ads", text)
                    )
                    onDismiss()
                } else {
                    val parsed = runCatching {
                        GsonProvider.gson.fromJson(text, CloneAdConfig::class.java)
                    }.getOrNull()
                    if (parsed == null) {
                        error = Strings.cloneAdInvalidJson
                    } else {
                        onImport(parsed.sanitized())
                    }
                }
            }) {
                Text(if (mode == JsonMode.EXPORT) Strings.copy else Strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(Strings.cancel) }
        },
        content = {
            WtaTextField(
                value = text,
                onValueChange = {
                    text = it
                    error = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 260.dp),
                singleLine = false,
                supportingText = error
            )
        }
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun FieldText(
    label: String,
    value: String,
    singleLine: Boolean = true,
    maxLines: Int = 1,
    onChange: (String) -> Unit
) {
    WtaTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = label,
        singleLine = singleLine,
        maxLines = maxLines
    )
}

@Composable
private fun FieldInt(label: String, value: Int, onChange: (Int) -> Unit) {
    WtaTextField(
        value = value.toString(),
        onValueChange = { raw -> raw.filter { it.isDigit() }.toIntOrNull()?.let(onChange) },
        modifier = Modifier.fillMaxWidth(),
        label = label,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

@Composable
private fun FieldLong(label: String, value: Long, onChange: (Long) -> Unit) {
    WtaTextField(
        value = value.toString(),
        onValueChange = { raw -> raw.filter { it.isDigit() }.toLongOrNull()?.let(onChange) },
        modifier = Modifier.fillMaxWidth(),
        label = label,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

@Composable
private fun FieldSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
        WtaSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun EnumList(
    label: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionLabel(label)
        if (options.size <= 4) {
            val index = options.indexOfFirst { it.first == selectedKey }.coerceAtLeast(0)
            WtaSegmentedRow(
                options = options.map { it.second },
                selectedIndex = index,
                onSelect = { onSelect(options[it].first) }
            )
        } else {
            options.forEach { (key, text) ->
                WtaSelectableRow(
                    title = text,
                    selected = key == selectedKey,
                    onClick = { onSelect(key) }
                )
            }
        }
    }
}

private const val DATE_PATTERN = "yyyy-MM-dd"

@Composable
private fun FieldColor(label: String, value: Int, onChange: (Int) -> Unit) {
    WtaTextField(
        value = String.format(Locale.US, "%08X", value),
        onValueChange = { raw ->
            val trimmed = raw.trim().removePrefix("#")
            val parsed = trimmed.takeIf { it.length == 8 }?.toLongOrNull(16)?.toInt()
            if (parsed != null) onChange(parsed)
        },
        modifier = Modifier.fillMaxWidth(),
        label = label,
        singleLine = true
    )
}

private fun formatDate(value: Long?): String {
    if (value == null || value <= 0L) return ""
    return runCatching {
        SimpleDateFormat(DATE_PATTERN, Locale.US).format(Date(value))
    }.getOrDefault("")
}

private fun parseDate(text: String): Long? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null
    return runCatching {
        SimpleDateFormat(DATE_PATTERN, Locale.US).apply { isLenient = false }
            .parse(trimmed)?.time
    }.getOrNull()
}
