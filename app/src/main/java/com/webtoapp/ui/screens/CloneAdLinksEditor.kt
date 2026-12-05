package com.webtoapp.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.webtoapp.core.appmodifier.CloneAdButton
import com.webtoapp.core.appmodifier.CloneAdButtonStyle
import com.webtoapp.core.appmodifier.CloneAdCondition
import com.webtoapp.core.appmodifier.CloneAdConditionOp
import com.webtoapp.core.appmodifier.CloneAdItem
import com.webtoapp.core.appmodifier.CloneAdLink
import com.webtoapp.core.appmodifier.CloneAdLinkKind
import com.webtoapp.core.appmodifier.CloneAdLinkLayout
import com.webtoapp.core.appmodifier.CloneAdLinkOpenMode
import com.webtoapp.core.appmodifier.CloneAdLinkShape
import com.webtoapp.core.appmodifier.CloneAdStep
import com.webtoapp.core.appmodifier.CloneAdStepType
import com.webtoapp.core.appmodifier.CloneAdVariable
import com.webtoapp.core.appmodifier.CloneAdVariableType
import com.webtoapp.core.appmodifier.CloneAdStyle
import com.webtoapp.core.i18n.Strings
import com.webtoapp.ui.design.WtaButton
import com.webtoapp.ui.design.WtaButtonSize
import com.webtoapp.ui.design.WtaButtonVariant
import com.webtoapp.ui.design.WtaCard
import com.webtoapp.ui.design.WtaSegmentedRow
import com.webtoapp.ui.design.WtaSelectableRow
import com.webtoapp.ui.design.WtaTextField
import com.webtoapp.ui.design.WtaSwitch
import com.webtoapp.ui.design.WtaSpacing

@Composable
internal fun CloneStyleSelector(style: CloneAdStyle, onChange: (CloneAdStyle) -> Unit) {
    LinkEnumList(
        label = Strings.cloneStyle,
        options = CloneAdStyle.entries.map { it.name to it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
        selectedKey = style.name,
        onSelect = { onChange(CloneAdStyle.valueOf(it)) }
    )
}

@Composable
internal fun CloneLinksSection(item: CloneAdItem, onChange: (CloneAdItem) -> Unit) {
    var editing by remember { mutableStateOf<CloneAdLink?>(null) }
    var creating by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(WtaSpacing.ContentGap)) {
        LinkEnumList(
            label = Strings.cloneLinkLayout,
            options = CloneAdLinkLayout.entries.map { it.name to it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
            selectedKey = item.linkLayout.name,
            onSelect = { onChange(item.copy(linkLayout = CloneAdLinkLayout.valueOf(it))) }
        )

        item.links.sortedBy { it.order }.forEach { link ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { editing = link }
                    .padding(vertical = WtaSpacing.Tiny),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = listOfNotNull(
                            link.icon.takeIf { it.isNotBlank() },
                            link.title.ifBlank { link.url }
                        ).joinToString("  "),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(link.resolvedKind().name)
                            append(" · ")
                            append(link.openMode.name)
                            if (!link.isSecure()) append(" · ⚠")
                            if (!link.enabled) append(" · off")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (link.isSecure()) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }
                WtaButton(
                    onClick = {
                        onChange(item.moveLink(link, -1))
                    },
                    text = "\u2191",
                    variant = WtaButtonVariant.Text,
                    size = WtaButtonSize.Small,
                    enabled = item.links.sortedBy { it.order }.firstOrNull()?.id != link.id
                )
                WtaButton(
                    onClick = {
                        onChange(item.moveLink(link, 1))
                    },
                    text = "\u2193",
                    variant = WtaButtonVariant.Text,
                    size = WtaButtonSize.Small,
                    enabled = item.links.sortedBy { it.order }.lastOrNull()?.id != link.id
                )
                WtaButton(
                    onClick = {
                        onChange(
                            item.copy(
                                links = item.links.filter { it.id != link.id }
                                    .mapIndexed { index, value -> value.copy(order = index) }
                            )
                        )
                    },
                    text = Strings.delete,
                    variant = WtaButtonVariant.Text,
                    size = WtaButtonSize.Small
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WtaButton(
                onClick = { creating = true },
                text = Strings.cloneLinkAdd,
                variant = WtaButtonVariant.Text,
                size = WtaButtonSize.Small,
                enabled = item.links.size < CloneAdLink.MAX_LINKS
            )
            WtaButton(
                onClick = { importing = true },
                text = Strings.cloneLinkImport,
                variant = WtaButtonVariant.Text,
                size = WtaButtonSize.Small,
                enabled = item.links.size < CloneAdLink.MAX_LINKS
            )
        }
    }

    if (creating) {
        CloneLinkEditDialog(
            link = CloneAdLink(order = item.links.size),
            onDismiss = { creating = false },
            onSave = { link ->
                creating = false
                onChange(
                    item.copy(
                        links = (item.links + link.copy(order = item.links.size))
                            .mapIndexed { index, value -> value.copy(order = index) }
                    )
                )
            }
        )
    }

    editing?.let { current ->
        CloneLinkEditDialog(
            link = current,
            onDismiss = { editing = null },
            onSave = { link ->
                editing = null
                onChange(
                    item.copy(
                        links = item.links.map { if (it.id == link.id) link else it }
                    )
                )
            }
        )
    }

    if (importing) {
        CloneLinkImportDialog(
            onDismiss = { importing = false },
            onImport = { text ->
                importing = false
                val parsed = CloneAdLink.parseBatch(text)
                if (parsed.isNotEmpty()) {
                    val merged = (item.links + parsed.map { it.copy(order = item.links.size + it.order) })
                        .take(CloneAdLink.MAX_LINKS)
                        .mapIndexed { index, value -> value.copy(order = index) }
                    onChange(item.copy(links = merged))
                }
            }
        )
    }
}

@Composable
private fun CloneLinkEditDialog(
    link: CloneAdLink,
    onDismiss: () -> Unit,
    onSave: (CloneAdLink) -> Unit
) {
    var draft by remember { mutableStateOf(link) }
    val usable = draft.url.isNotBlank() && draft.isUsable()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.cloneLinks) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LinkFieldText(Strings.cloneLinkTitle, draft.title) { draft = draft.copy(title = it) }
                LinkFieldText(Strings.cloneLinkUrl, draft.url) {
                    draft = draft.copy(url = it, kind = CloneAdLinkKind.AUTO)
                }
                LinkFieldText(
                    Strings.cloneLinkDescription,
                    draft.description,
                    singleLine = false,
                    maxLines = 3
                ) { draft = draft.copy(description = it) }
                LinkFieldText(Strings.cloneLinkIcon, draft.icon) { draft = draft.copy(icon = it) }
                if (!draft.url.isBlank() && !draft.isUsable()) {
                    Text(
                        Strings.cloneLinkInvalid,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (draft.isUsable() && !draft.isSecure()) {
                    Text(
                        Strings.cloneLinkInsecure,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                LinkEnumList(
                    label = Strings.cloneLinkKind,
                    options = CloneAdLinkKind.entries.map { it.name to it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                    selectedKey = draft.kind.name,
                    onSelect = { draft = draft.copy(kind = CloneAdLinkKind.valueOf(it)) }
                )
                LinkEnumList(
                    label = Strings.cloneLinkShape,
                    options = CloneAdLinkShape.entries.map { it.name to it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                    selectedKey = draft.shape.name,
                    onSelect = { draft = draft.copy(shape = CloneAdLinkShape.valueOf(it)) }
                )
                LinkEnumList(
                    label = Strings.cloneLinkOpenMode,
                    options = CloneAdLinkOpenMode.entries.map { it.name to it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                    selectedKey = draft.openMode.name,
                    onSelect = { draft = draft.copy(openMode = CloneAdLinkOpenMode.valueOf(it)) }
                )
                if (draft.openMode == CloneAdLinkOpenMode.APP) {
                    LinkFieldText(Strings.cloneLinkPackage, draft.appPackage) {
                        draft = draft.copy(appPackage = it)
                    }
                }
                LinkFieldText(Strings.cloneLinkFallback, draft.fallbackUrl) {
                    draft = draft.copy(fallbackUrl = it)
                }
                LinkFieldSwitch(Strings.enabled, draft.enabled) { draft = draft.copy(enabled = it) }

                LinkSectionLabel(Strings.cloneLinkConditions)
                LinkFieldText(
                    Strings.cloneLinkLanguage,
                    draft.languages.joinToString(",")
                ) { raw ->
                    draft = draft.copy(
                        languages = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                    )
                }
                LinkFieldLong(Strings.cloneAdMinVersionCode, draft.minAppVersionCode) {
                    draft = draft.copy(minAppVersionCode = it)
                }
                LinkFieldInt(Strings.cloneAdMinSdk, draft.minSdk) { draft = draft.copy(minSdk = it) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft.sanitized()) }, enabled = usable) {
                Text(Strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(Strings.cancel) }
        }
    )
}

@Composable
private fun CloneLinkImportDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.cloneLinkImport) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(Strings.cloneLinkImportHint, style = MaterialTheme.typography.labelSmall)
                LinkFieldText("", text, singleLine = false, maxLines = 8) { text = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onImport(text) }, enabled = text.isNotBlank()) {
                Text(Strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(Strings.cancel) }
        }
    )
}

@Composable
internal fun CloneVariablesSection(item: CloneAdItem, onChange: (CloneAdItem) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(WtaSpacing.ContentGap)) {
        item.variables.forEach { variable ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(variable.name, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${variable.type.name} = ${variable.defaultValue}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = {
                        onChange(item.copy(variables = item.variables.filter { it.name != variable.name }))
                    }
                ) { Text(Strings.delete) }
            }
        }
        var name by remember { mutableStateOf("") }
        var defaultValue by remember { mutableStateOf("") }
        LinkFieldText(Strings.cloneVariableName, name) { name = it }
        LinkFieldText(Strings.cloneVariableDefault, defaultValue) { defaultValue = it }
        WtaButton(
            onClick = {
                val trimmed = name.trim()
                if (trimmed.isNotEmpty()) {
                    onChange(
                        item.copy(
                            variables = (item.variables + CloneAdVariable(
                                name = trimmed,
                                type = CloneAdVariableType.STRING,
                                defaultValue = defaultValue
                            )).distinctBy { it.name }.take(CloneAdItem.MAX_VARIABLES)
                        )
                    )
                    name = ""
                    defaultValue = ""
                }
            },
            text = Strings.add,
            variant = WtaButtonVariant.Text,
            size = WtaButtonSize.Small,
            enabled = name.isNotBlank() && item.variables.size < CloneAdItem.MAX_VARIABLES
        )
    }
}

@Composable
internal fun CloneStepsDialog(
    button: CloneAdButton,
    variables: List<CloneAdVariable>,
    onDismiss: () -> Unit,
    onSave: (List<CloneAdStep>) -> Unit
) {
    var steps by remember { mutableStateOf(button.steps) }
    var adding by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${Strings.cloneButtonSteps} · ${button.label}") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                steps.forEachIndexed { index, step ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${index + 1}. ${step.type.name}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            val detail = listOf(step.target, step.value)
                                .filter { it.isNotBlank() }.joinToString(" → ")
                            if (detail.isNotBlank()) {
                                Text(
                                    detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                if (index > 0) {
                                    steps = steps.toMutableList().also {
                                        val moved = it.removeAt(index)
                                        it.add(index - 1, moved)
                                    }
                                }
                            }
                        ) { Text("↑") }
                        TextButton(
                            onClick = {
                                steps = steps.toMutableList().also { it.removeAt(index) }
                            }
                        ) { Text(Strings.delete) }
                    }
                }
                if (adding) {
                    CloneStepEditor(
                        variables = variables,
                        onCancel = { adding = false },
                        onAdd = { step ->
                            steps = (steps + step).take(CloneAdButton.MAX_STEPS)
                            adding = false
                        }
                    )
                } else {
                    WtaButton(
                        onClick = { adding = true },
                        text = Strings.cloneStepAdd,
                        variant = WtaButtonVariant.Text,
                        size = WtaButtonSize.Small,
                        enabled = steps.size < CloneAdButton.MAX_STEPS
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(steps) }) { Text(Strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(Strings.cancel) }
        }
    )
}

@Composable
private fun CloneStepEditor(
    variables: List<CloneAdVariable>,
    onCancel: () -> Unit,
    onAdd: (CloneAdStep) -> Unit
) {
    var type by remember { mutableStateOf(CloneAdStepType.OPEN_LINK) }
    var target by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    var delay by remember { mutableStateOf(0L) }
    var retries by remember { mutableStateOf(0) }
    var conditionVariable by remember { mutableStateOf("") }
    var conditionOp by remember { mutableStateOf(CloneAdConditionOp.EQUALS) }
    var conditionValue by remember { mutableStateOf("") }

    WtaCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LinkEnumList(
                label = Strings.cloneStepType,
                options = CloneAdStepType.entries.map { it.name to it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                selectedKey = type.name,
                onSelect = { type = CloneAdStepType.valueOf(it) }
            )
            LinkFieldText(Strings.cloneStepTarget, target) { target = it }
            LinkFieldText(Strings.cloneStepValue, value) { value = it }
            LinkFieldLong(Strings.cloneAdDelay, delay) { delay = it }
            LinkFieldInt(Strings.cloneAdRetries, retries) { retries = it }
            LinkSectionLabel(Strings.cloneStepCondition)
            LinkEnumList(
                label = Strings.cloneVariableName,
                options = (listOf("" to "—") + variables.map { it.name to it.name }),
                selectedKey = conditionVariable,
                onSelect = { conditionVariable = it }
            )
            if (conditionVariable.isNotBlank()) {
                LinkEnumList(
                    label = Strings.cloneStepCondition,
                    options = CloneAdConditionOp.entries.map { it.name to it.name },
                    selectedKey = conditionOp.name,
                    onSelect = { conditionOp = CloneAdConditionOp.valueOf(it) }
                )
                LinkFieldText(Strings.cloneStepValue, conditionValue) { conditionValue = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onCancel) { Text(Strings.cancel) }
                TextButton(
                    onClick = {
                        onAdd(
                            CloneAdStep(
                                type = type,
                                target = target,
                                value = value,
                                delayMs = delay,
                                retries = retries,
                                condition = CloneAdCondition(
                                    variable = conditionVariable,
                                    op = conditionOp,
                                    value = conditionValue
                                )
                            ).sanitized()
                        )
                    }
                ) { Text(Strings.add) }
            }
        }
    }
}

@Composable
internal fun CloneAdSimulatorDialog(
    item: CloneAdItem,
    onDismiss: () -> Unit
) {
    var trace by remember { mutableStateOf<List<String>>(emptyList()) }
    val engine = remember(item) { CloneAdSimulation(item) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.cloneTestRun) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    Strings.cloneTestSimulated,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                item.buttons.filter { it.steps.isNotEmpty() }.forEach { button ->
                    WtaButton(
                        onClick = { trace = engine.run(button.steps) },
                        text = "${Strings.cloneTestRun}: ${button.label}",
                        variant = WtaButtonVariant.Tonal,
                        size = WtaButtonSize.Small
                    )
                }
                item.links.take(3).forEach { link ->
                    WtaButton(
                        onClick = {
                            trace = listOf(
                                "${link.resolvedKind().name}: ${link.url}",
                                if (link.isSecure()) "secure" else "insecure ⚠",
                                "${link.openMode.name}${if (link.fallbackUrl.isNotBlank()) " → fallback" else ""}"
                            )
                        },
                        text = "${Strings.cloneTestRun}: ${link.title.ifBlank { link.url }}",
                        variant = WtaButtonVariant.Tonal,
                        size = WtaButtonSize.Small
                    )
                }
                if (trace.isNotEmpty()) {
                    LinkSectionLabel(Strings.cloneBuildLogTitle)
                    trace.forEach { line ->
                        Text(line, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(Strings.close) }
        },
        dismissButton = {
            TextButton(onClick = { trace = emptyList() }) { Text(Strings.reset) }
        }
    )
}

internal class CloneAdSimulation(private val item: CloneAdItem) {

    fun run(steps: List<CloneAdStep>): List<String> {
        val variables = item.variables.associate { it.name to it.defaultValue }.toMutableMap()
        val trace = mutableListOf<String>()
        execute(steps, variables, trace, 0)
        return trace
    }

    private fun execute(
        steps: List<CloneAdStep>,
        variables: MutableMap<String, String>,
        trace: MutableList<String>,
        depth: Int
    ) {
        if (depth > 8 || trace.size > 200) return
        var index = 0
        while (index < steps.size) {
            val step = steps[index]
            if (!conditionHolds(step, variables)) {
                trace += "skip ${step.type.name} (condition)"
                index++
                continue
            }
            when (step.type) {
                CloneAdStepType.IF_VARIABLE -> {
                    val elseIndex = steps.indexOfFirst { it.type == CloneAdStepType.ELSE }
                    val endIndex = steps.indexOfFirst { it.type == CloneAdStepType.END_IF }
                    val matched = conditionHolds(step, variables)
                    trace += "IF ${step.condition.variable} → $matched"
                    if (matched) {
                        val end = if (elseIndex >= 0) elseIndex else if (endIndex >= 0) endIndex else steps.size
                        execute(steps.subList(index + 1, end), variables, trace, depth + 1)
                    } else if (elseIndex >= 0) {
                        val end = if (endIndex >= 0) endIndex else steps.size
                        execute(steps.subList(elseIndex + 1, end), variables, trace, depth + 1)
                    }
                    index = if (endIndex >= 0) endIndex + 1 else steps.size
                    continue
                }
                CloneAdStepType.ELSE, CloneAdStepType.END_IF -> {
                    index++
                    continue
                }
                CloneAdStepType.CLOSE, CloneAdStepType.CONTINUE, CloneAdStepType.NEXT_STAGE -> {
                    trace += "${step.type.name} → control returns to the app"
                    return
                }
                CloneAdStepType.STOP -> {
                    trace += "STOP"
                    return
                }
                CloneAdStepType.RETURN_RESULT -> {
                    trace += "RETURN_RESULT ${step.value}"
                    return
                }
                CloneAdStepType.SET_VARIABLE -> {
                    variables[step.target] = step.value
                    trace += "SET ${step.target} = ${step.value}"
                }
                CloneAdStepType.SHOW_LINKS -> trace += "SHOW_LINKS"
                CloneAdStepType.HIDE_LINKS -> trace += "HIDE_LINKS"
                CloneAdStepType.WAIT -> trace += "WAIT ${step.delayMs}ms"
                CloneAdStepType.VALIDATE_ACTIVATION -> {
                    val code = step.value.ifBlank { step.target }
                    val accepted = item.activationInput.codes.any { it.equals(code, ignoreCase = true) }
                    variables["activation_valid"] = if (accepted) "1" else "0"
                    trace += "VALIDATE $code → $accepted"
                }
                CloneAdStepType.OPEN_LINK -> {
                    val link = item.links.firstOrNull { it.id == step.target || it.url == step.value }
                    trace += if (link != null) {
                        "OPEN_LINK ${link.title.ifBlank { link.url }} (${link.openMode.name})"
                    } else {
                        "OPEN_LINK ${step.target.ifBlank { step.value }} (not configured)"
                    }
                }
                CloneAdStepType.OPEN_URL -> trace += "OPEN_URL ${step.value.ifBlank { step.target }}"
                CloneAdStepType.OPEN_APP -> trace += "OPEN_APP ${step.target.ifBlank { step.value }}"
                CloneAdStepType.OPEN_STORE -> trace += "OPEN_STORE ${step.target.ifBlank { step.value }}"
                CloneAdStepType.DIAL -> trace += "DIAL ${step.target.ifBlank { step.value }}"
                CloneAdStepType.SEND_SMS -> trace += "SEND_SMS ${step.target.ifBlank { step.value }}"
                CloneAdStepType.SEND_EMAIL -> trace += "SEND_EMAIL ${step.target.ifBlank { step.value }}"
                CloneAdStepType.SHOW_TOAST -> trace += "TOAST ${step.value.ifBlank { step.target }}"
                CloneAdStepType.COPY_TEXT -> trace += "COPY ${step.value}"
                CloneAdStepType.SHARE -> trace += "SHARE ${step.value}"
            }
            index++
        }
    }

    private fun conditionHolds(step: CloneAdStep, variables: Map<String, String>): Boolean {
        val condition = step.condition
        if (condition.variable.isBlank()) return true
        val actual = variables[condition.variable].orEmpty()
        return when (condition.op) {
            CloneAdConditionOp.EQUALS -> actual == condition.value
            CloneAdConditionOp.NOT_EQUALS -> actual != condition.value
            CloneAdConditionOp.CONTAINS -> actual.contains(condition.value)
            CloneAdConditionOp.GREATER -> (actual.toDoubleOrNull() ?: 0.0) > (condition.value.toDoubleOrNull() ?: 0.0)
            CloneAdConditionOp.LESS -> (actual.toDoubleOrNull() ?: 0.0) < (condition.value.toDoubleOrNull() ?: 0.0)
            CloneAdConditionOp.IS_EMPTY -> actual.isEmpty()
            CloneAdConditionOp.IS_NOT_EMPTY -> actual.isNotEmpty()
        }
    }
}


@Composable
private fun LinkSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun LinkFieldText(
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
private fun LinkFieldInt(label: String, value: Int, onChange: (Int) -> Unit) {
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
private fun LinkFieldLong(label: String, value: Long, onChange: (Long) -> Unit) {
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
private fun LinkFieldSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        WtaSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LinkEnumList(
    label: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        LinkSectionLabel(label)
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

internal fun CloneAdItem.moveLink(link: CloneAdLink, delta: Int): CloneAdItem {
    val ordered = links.sortedBy { it.order }.toMutableList()
    val index = ordered.indexOfFirst { it.id == link.id }
    val target = index + delta
    if (index < 0 || target !in ordered.indices) return this
    val moved = ordered.removeAt(index)
    ordered.add(target, moved)
    return copy(links = ordered.mapIndexed { position, value -> value.copy(order = position) })
}
