package com.spilol2.vanish.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spilol2.vanish.engine.InpaintModelId
import com.spilol2.vanish.engine.ModelFormat
import com.spilol2.vanish.engine.ModelStore
import com.spilol2.vanish.ui.AppLanguage
import com.spilol2.vanish.ui.AppState
import com.spilol2.vanish.ui.L10n
import com.spilol2.vanish.util.Haptics
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: AppState,
    onBack: () -> Unit,
    onModelDeleted: (InpaintModelId) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val haptics = remember { Haptics(context) }
    var importProgress by remember { mutableStateOf<Float?>(null) }

    // 待导入的文件 + 格式选择弹窗
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var pendingFormat by remember { mutableStateOf(ModelFormat.LAMA) }
    var pendingName by remember { mutableStateOf("") }
    var confirmingDelete by remember { mutableStateOf<InpaintModelId?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingUri = uri
            pendingName = "My Model"
            pendingFormat = ModelFormat.LAMA
        }
    }

    fun selectModel(m: InpaintModelId) {
        if (ModelStore.isReady(context, m)) {
            state.inpaintModel = m
            if (state.hapticsOnRemove) haptics.tick()
        } else {
            scope.launch { snackbar.showSnackbar(L10n.t("Model file missing")) }
        }
    }

    fun deleteModel(m: InpaintModelId) {
        if (ModelStore.delete(context, m)) {
            onModelDeleted(m)
            state.refreshModels()
            if (state.hapticsOnRemove) haptics.warning()
            scope.launch { snackbar.showSnackbar("${m.display} " + L10n.t("deleted")) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(L10n.t("Settings")) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = L10n.t("Back"))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(inner)
                .padding(horizontal = 8.dp),
        ) {
            GroupLabel(L10n.t("Inpainting model"))
            state.models.forEach { m ->
                ModelRow(
                    title = m.display,
                    subtitle = "${L10n.t(m.tagline)} · ${L10n.t(m.sizeLabel)}",
                    selected = state.inpaintModel.id == m.id,
                    ready = ModelStore.isReady(context, m),
                    custom = m.custom,
                    progress = null,
                    onClick = { selectModel(m) },
                    onDelete = { confirmingDelete = m },
                )
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { importLauncher.launch("application/octet-stream") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                enabled = importProgress == null,
            ) {
                Text(L10n.t("Import model"))
            }
            importProgress?.let { p ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(progress = { p }, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(8.dp))
                    Text("${(p * 100).toInt()}%")
                }
            }
            Text(
                L10n.t("Import hint"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            Divider()
            GroupLabel(L10n.t("Language"))
            AppLanguage.entries.forEach { lang ->
                val label = when (lang) {
                    AppLanguage.SYSTEM -> L10n.t("Follow system")
                    AppLanguage.ENGLISH -> L10n.t("English")
                    AppLanguage.CHINESE -> L10n.t("Chinese")
                }
                Row(
                    Modifier.fillMaxWidth().clickable {
                        if (state.hapticsOnRemove) haptics.tick()
                        L10n.setLanguage(lang)
                    }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = L10n.language == lang,
                        onClick = {
                            if (state.hapticsOnRemove) haptics.tick()
                            L10n.setLanguage(lang)
                        },
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                }
            }

            Divider()
            GroupLabel(L10n.t("Appearance"))
            SwitchRow(
                L10n.t("Dynamic color"), L10n.t("Match your wallpaper"),
                state.dynamicColor,
            ) {
                if (state.hapticsOnRemove) haptics.tick()
                state.dynamicColor = it
            }

            Divider()
            GroupLabel(L10n.t("Behavior"))
            SwitchRow(
                L10n.t("Haptics on remove"), L10n.t("Feel every tap, snap, and vanish"),
                state.hapticsOnRemove,
            ) {
                if (state.hapticsOnRemove) haptics.tick()
                state.hapticsOnRemove = it
                if (it) haptics.tick()
            }
            SwitchRow(
                L10n.t("Keep original photo"), L10n.t("Edits are always saved as a copy"),
                state.keepOriginal,
            ) {
                if (state.hapticsOnRemove) haptics.tick()
                state.keepOriginal = it
            }

            Divider()
            GroupLabel(L10n.t("About"))
            Row(Modifier.fillMaxWidth().padding(16.dp)) {
                Column {
                    Text("Vanish v0.1", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        L10n.t("Built on WatermarkRemover-AI-Revamped"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    // 导入对话框：名称 + 格式
    pendingUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingUri = null },
            title = { Text(L10n.t("Import model")) },
            text = {
                Column {
                    Text(L10n.t("Model format hint"))
                    Spacer(Modifier.height(8.dp))
                    listOf(ModelFormat.LAMA, ModelFormat.MIGAN).forEach { fmt ->
                        Row(
                            Modifier.fillMaxWidth().clickable { pendingFormat = fmt }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = pendingFormat == fmt, onClick = { pendingFormat = fmt })
                            Spacer(Modifier.size(8.dp))
                            Text(
                                when (fmt) {
                                    ModelFormat.LAMA -> L10n.t("Format LaMa")
                                    ModelFormat.MIGAN -> L10n.t("Format MI-GAN")
                                },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingUri = null
                    scope.launch {
                        importProgress = 0f
                        val result = ModelStore.import(context, uri, pendingName.trim().ifEmpty { "My Model" }, pendingFormat) {
                            importProgress = it
                        }
                        importProgress = null
                        if (result.isSuccess) {
                            state.refreshModels()
                            state.inpaintModel = result.getOrThrow()
                            if (state.hapticsOnRemove) haptics.success()
                            snackbar.showSnackbar(L10n.t("Import success"))
                        } else {
                            if (state.hapticsOnRemove) haptics.warning()
                            snackbar.showSnackbar(
                                L10n.t("Import failed") + ": " + (result.exceptionOrNull()?.message ?: "")
                            )
                        }
                    }
                }) { Text(L10n.t("Import")) }
            },
            dismissButton = { TextButton(onClick = { pendingUri = null }) { Text(L10n.t("Cancel")) } },
        )
    }

    // 删除确认
    confirmingDelete?.let { m ->
        AlertDialog(
            onDismissRequest = { confirmingDelete = null },
            title = { Text(L10n.t("Delete model")) },
            text = { Text(L10n.t("Delete confirm") + " ${m.display}?") },
            confirmButton = {
                TextButton(onClick = { confirmingDelete = null; deleteModel(m) }) {
                    Text(L10n.t("Delete"))
                }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = null }) { Text(L10n.t("Cancel")) } },
        )
    }
}

@Composable
private fun ModelRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    ready: Boolean,
    custom: Boolean,
    progress: Float?,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = progress == null && ready) { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick, enabled = progress == null && ready)
        Spacer(Modifier.size(8.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when {
            progress != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(progress = { progress }, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(8.dp))
                Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
            }
            !ready -> Text(L10n.t("Model file missing"), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error)
            custom -> TextButton(onClick = onDelete) { Text(L10n.t("Delete")) }
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun Divider() = HorizontalDivider(
    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
)

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
