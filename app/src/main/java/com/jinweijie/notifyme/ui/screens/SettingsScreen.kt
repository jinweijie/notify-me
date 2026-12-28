package com.jinweijie.notifyme.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jinweijie.notifyme.BuildConfig
import com.jinweijie.notifyme.domain.model.CallForwardMode
import com.jinweijie.notifyme.ui.MainController
import com.jinweijie.notifyme.ui.components.OptionChips
import com.jinweijie.notifyme.ui.i18n.AppStrings

@Composable
fun SettingsScreen(
    controller: MainController,
    strings: AppStrings,
    onOpenTemplates: () -> Unit,
    onOpenFilterRules: () -> Unit,
    onExportConfig: (includeSecrets: Boolean) -> Unit,
    onImportConfig: () -> Unit,
) {
    val settings by controller.settings.collectAsState()
    var includeSecrets by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Navigation cards for Templates & Filter Rules
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenTemplates)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.TextSnippet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.templatesTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(strings.templatesSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenFilterRules)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Default.FilterAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${strings.filterRulesTitle} (${settings.filterRules.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(strings.filterRulesSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                }
            }

            // Capture & Reliability
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = strings.settingsCaptureSection,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    SettingsToggleRow(
                        title = strings.inboxFallbackTitle,
                        subtitle = strings.inboxFallbackSubtitle,
                        checked = settings.inboxFallbackEnabled,
                        onCheckedChange = { controller.setInboxFallbackEnabled(it) },
                    )
                    SettingsToggleRow(
                        title = strings.mmsCaptureTitle,
                        subtitle = strings.mmsCaptureSubtitle,
                        checked = settings.captureMmsTextEnabled,
                        onCheckedChange = { controller.setCaptureMmsTextEnabled(it) },
                    )
                    SettingsToggleRow(
                        title = strings.contactLookupTitle,
                        subtitle = strings.contactLookupSubtitle,
                        checked = settings.contactLookupEnabled,
                        onCheckedChange = { controller.setContactLookupEnabled(it) },
                    )
                    SettingsToggleRow(
                        title = strings.keepAliveTitle,
                        subtitle = strings.keepAliveSubtitle,
                        checked = settings.keepAliveEnabled,
                        onCheckedChange = { controller.setKeepAliveEnabled(it) },
                    )

                    OptionChips(
                        title = strings.callForwardModeLabel,
                        options = listOf(
                            CallForwardMode.BOTH to strings.callModeBoth,
                            CallForwardMode.INCOMING_ONLY to strings.callModeIncoming,
                            CallForwardMode.MISSED_ONLY to strings.callModeMissed,
                        ),
                        selected = settings.callForwardMode,
                        onSelect = { controller.setCallForwardMode(it) },
                    )

                    OptionChips(
                        title = strings.maxRetriesLabel,
                        options = listOf(1 to "1", 3 to "3", 5 to "5", 8 to "8", 10 to "10"),
                        selected = settings.maxRetries,
                        onSelect = { controller.setMaxRetries(it) },
                    )

                    OptionChips(
                        title = strings.retentionDaysLabel,
                        options = listOf(7 to "7d", 30 to "30d", 90 to "90d", 365 to "365d"),
                        selected = settings.historyRetentionDays,
                        onSelect = { controller.setHistoryRetentionDays(it) },
                    )
                }
            }

            // Backup & Restore
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = strings.settingsBackupSection,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Checkbox(
                            checked = includeSecrets,
                            onCheckedChange = { includeSecrets = it },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.includeSecretsTitle, style = MaterialTheme.typography.bodyMedium)
                            if (includeSecrets) {
                                Text(
                                    text = strings.includeSecretsWarning,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onExportConfig(includeSecrets) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(strings.exportConfig)
                        }
                        OutlinedButton(
                            onClick = onImportConfig,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(strings.importConfig)
                        }
                    }
                }
            }

            // Appearance & Language
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = strings.settingsAppearanceSection,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OptionChips(
                        title = strings.themeLabel,
                        options = listOf(
                            "system" to strings.themeSystem,
                            "light" to strings.themeLight,
                            "dark" to strings.themeDark,
                        ),
                        selected = settings.themeMode,
                        onSelect = { controller.setThemeMode(it) },
                    )
                    OptionChips(
                        title = strings.languageLabel,
                        options = listOf(
                            "system" to "Auto",
                            "en" to "English",
                            "zh" to "简体中文",
                        ),
                        selected = settings.language,
                        onSelect = { controller.setLanguage(it) },
                    )
                }
            }

            // About
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(strings.aboutSection, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${strings.versionLabel} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
