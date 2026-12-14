package com.ks.jaiplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ks.jaiplayer.resources.Res
import com.ks.jaiplayer.resources.common_close
import com.ks.jaiplayer.resources.common_language
import com.ks.jaiplayer.resources.common_language_english
import com.ks.jaiplayer.resources.common_language_hindi
import com.ks.jaiplayer.resources.common_language_system
import com.ks.jaiplayer.resources.common_settings
import com.ks.jaiplayer.resources.common_theme_dark
import com.ks.jaiplayer.resources.common_theme_light
import com.ks.jaiplayer.resources.common_theme_system
import com.ks.jaiplayer.resources.common_theme_title
import com.ks.jaiplayer.resources.settings_appearance
import com.ks.jaiplayer.resources.settings_playback
import com.ks.jaiplayer.resources.settings_rotation_follow
import com.ks.jaiplayer.resources.settings_rotation_hint
import com.ks.jaiplayer.resources.settings_rotation_landscape
import com.ks.jaiplayer.resources.settings_rotation_title
import com.ks.jaiplayer.resources.settings_rotation_upright
import com.ks.jaiplayer.settings.ScreenRotationSetting
import com.ks.jaiplayer.settings.ThemeSetting
import com.ks.utility.playbackui.rotation.ScreenRotation
import com.ks.jaiplayer.settings.LanguageChoice
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ks.jaiplayer.resources.settings_this_device
import com.ks.jaiplayer.resources.settings_plugin_folder
import com.ks.jaiplayer.resources.settings_plugin_restart
import com.ks.jaiplayer.resources.settings_plugin_warning
import com.ks.jaiplayer.resources.settings_plugin_unreadable
import com.ks.jaiplayer.resources.settings_plugin_wrong_version
import com.ks.jaiplayer.resources.settings_plugin_added
import com.ks.jaiplayer.resources.settings_plugin_built_in
import com.ks.jaiplayer.resources.settings_plugins
import org.jetbrains.compose.resources.stringResource

@Composable
fun SettingsDialog(app: JaiPlayerState) {
    val updatesInView = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    var highlightUpdates by remember { mutableStateOf(false) }
    // Opened from the Help menu's "Check for updates": scroll to the section and mark it.
    androidx.compose.runtime.LaunchedEffect(app.showUpdatesInSettings) {
        if (app.showUpdatesInSettings) {
            highlightUpdates = true
            androidx.compose.runtime.withFrameNanos { }
            updatesInView.bringIntoView()
            app.showUpdatesInSettings = false
        }
    }
    AlertDialog(
        onDismissRequest = { app.showSettings = false },
        modifier = Modifier.tvSafeArea(),
        title = { Text(stringResource(Res.string.common_settings)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(Res.string.common_language),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                LanguageChoice.entries.forEach { choice ->
                    val label = when (choice) {
                        LanguageChoice.System -> Res.string.common_language_system
                        LanguageChoice.English -> Res.string.common_language_english
                        LanguageChoice.Hindi -> Res.string.common_language_hindi
                    }
                    Row(
                        Modifier.fillMaxWidth()
                            .selectable(app.languageChoice == choice, role = Role.RadioButton) { app.chooseLanguage(choice) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = app.languageChoice == choice, onClick = null)
                        Text(stringResource(label), Modifier.padding(start = 12.dp))
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 16.dp))
                AppearanceSection(app.host.theme)
                app.host.screenRotation?.let { setting ->
                    HorizontalDivider(Modifier.padding(vertical = 16.dp))
                    PlaybackSection(setting)
                }
                app.host.deviceSettings.takeIf { it.isNotEmpty() }?.let { settings ->
                    HorizontalDivider(Modifier.padding(vertical = 16.dp))
                    Text(
                        stringResource(Res.string.settings_this_device),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    settings.forEach { DeviceSettingRow(it) }
                }
                app.host.plugins?.let { manager ->
                    HorizontalDivider(Modifier.padding(vertical = 16.dp))
                    PluginsSection(manager)
                }
                app.updates?.let {
                    HorizontalDivider(Modifier.padding(vertical = 16.dp))
                    Box(
                        Modifier.fillMaxWidth()
                            .bringIntoViewRequester(updatesInView)
                            .then(if (highlightUpdates) Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f), MaterialTheme.shapes.small).padding(8.dp) else Modifier),
                    ) { UpdateSection(it) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { app.showSettings = false }) { Text(stringResource(Res.string.common_close)) }
        },
    )
}

/** Settings, Appearance, Theme: System default, Light and Dark, applied at once. Hidden where the app offers no choice. */
@Composable
private fun AppearanceSection(theme: ThemeSetting) {
    if (theme.choices.isEmpty()) return
    Text(
        stringResource(Res.string.settings_appearance),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(bottom = 8.dp),
    )
    Text(
        stringResource(Res.string.common_theme_title),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 4.dp),
    )
    theme.choices.forEach { id ->
        val label = when (id) {
            "light" -> Res.string.common_theme_light
            "dark" -> Res.string.common_theme_dark
            else -> Res.string.common_theme_system
        }
        Row(
            Modifier.fillMaxWidth()
                .selectable(theme.selected == id, role = Role.RadioButton) { theme.select(id) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = theme.selected == id, onClick = null)
            Text(stringResource(label), Modifier.padding(start = 12.dp))
        }
    }
}

/** Settings, Playback, Screen rotation (phone only): three choices, remembered per OS user, with the hint about the system's auto-rotate. */
@Composable
private fun PlaybackSection(setting: ScreenRotationSetting) {
    var chosen by remember(setting) { mutableStateOf(setting.chosen) }
    Text(
        stringResource(Res.string.settings_playback),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(bottom = 8.dp),
    )
    Text(
        stringResource(Res.string.settings_rotation_title),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 4.dp),
    )
    ScreenRotationSetting.choices.forEach { choice ->
        val label = when (choice) {
            ScreenRotation.FollowPhone -> Res.string.settings_rotation_follow
            ScreenRotation.LandscapeForVideo -> Res.string.settings_rotation_landscape
            ScreenRotation.KeepUpright -> Res.string.settings_rotation_upright
        }
        Row(
            Modifier.fillMaxWidth()
                .selectable(chosen == choice, role = Role.RadioButton) { chosen = choice; setting.chosen = choice }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = chosen == choice, onClick = null)
            Text(stringResource(label), Modifier.padding(start = 12.dp))
        }
    }
    Text(
        stringResource(Res.string.settings_rotation_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun DeviceSettingRow(setting: DeviceSetting) {
    var on by remember(setting) { mutableStateOf(setting.isOn()) }
    Row(
        Modifier.fillMaxWidth()
            .toggleable(on, role = Role.Switch) { on = it; setting.set(it) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(setting.label))
            Text(
                stringResource(setting.description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = on, onCheckedChange = null)
    }
}

@Composable
private fun PluginsSection(manager: PluginManager) {
    Text(stringResource(Res.string.settings_plugins), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 8.dp))
    manager.plugins.forEach { info ->
        var on by remember(info.id) { mutableStateOf(manager.isOn(info.id)) }
        val note = when {
            info.problem == PluginProblem.WrongVersion -> stringResource(Res.string.settings_plugin_wrong_version)
            info.problem == PluginProblem.Unreadable -> stringResource(Res.string.settings_plugin_unreadable)
            info.file != null -> stringResource(Res.string.settings_plugin_added, info.file)
            else -> stringResource(Res.string.settings_plugin_built_in)
        }
        val canSwitch = info.problem == null
        Row(
            Modifier.fillMaxWidth()
                .toggleable(on, enabled = canSwitch, role = Role.Switch) { on = it; manager.set(info.id, it) }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(info.nameResource?.let { stringResource(it) } ?: info.name)
                Text(note, style = MaterialTheme.typography.bodySmall, color = if (info.problem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = on && canSwitch, onCheckedChange = null, enabled = canSwitch)
        }
    }
    Text(stringResource(Res.string.settings_plugin_warning), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
    Text(stringResource(Res.string.settings_plugin_restart), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    TextButton(onClick = manager::openFolder) { Text(stringResource(Res.string.settings_plugin_folder)) }
}

