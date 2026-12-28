package com.jinweijie.notifyme

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.jinweijie.notifyme.ui.MainController
import com.jinweijie.notifyme.ui.i18n.resolveStrings
import com.jinweijie.notifyme.ui.screens.ChannelsScreen
import com.jinweijie.notifyme.ui.screens.DashboardScreen
import com.jinweijie.notifyme.ui.screens.FilterRulesScreen
import com.jinweijie.notifyme.ui.screens.HistoryScreen
import com.jinweijie.notifyme.ui.screens.SettingsScreen
import com.jinweijie.notifyme.ui.screens.TemplatesScreen
import com.jinweijie.notifyme.ui.theme.NotifyMeTheme

private enum class MainTab {
    DASHBOARD, CHANNELS, HISTORY, SETTINGS
}

private enum class SettingsSubScreen {
    NONE, TEMPLATES, RULES
}

class MainActivity : ComponentActivity() {
    private val app: NotifyMeApp
        get() = application as NotifyMeApp

    private lateinit var controller: MainController
    private var pendingExportIncludeSecrets: Boolean = false

    private val multiPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        controller.refreshReadiness()
        app.syncKeepAliveService()
    }

    private val singlePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        controller.refreshReadiness()
        app.syncKeepAliveService()
    }

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            val json = controller.exportConfigJson(includeSecrets = pendingExportIncludeSecrets)
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            }
        }.onSuccess {
            Toast.makeText(this, "Config exported successfully", Toast.LENGTH_LONG).show()
        }.onFailure { err ->
            Toast.makeText(this, "Export failed: ${err.message}", Toast.LENGTH_LONG).show()
        }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Could not read file")
        }.onSuccess { text ->
            controller.importConfigJson(text)
                .onSuccess { res ->
                    val note = if (res.secretsWereRedacted) " (secrets redacted — please re-enter tokens/passwords)" else ""
                    Toast.makeText(
                        this,
                        "Imported ${res.channelCount} channels, ${res.ruleCount} rules$note",
                        Toast.LENGTH_LONG,
                    ).show()
                }
                .onFailure { err ->
                    Toast.makeText(this, "Import failed: ${err.message}", Toast.LENGTH_LONG).show()
                }
        }.onFailure { err ->
            Toast.makeText(this, "Import failed: ${err.message}", Toast.LENGTH_LONG).show()
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        controller = MainController(app)

        setContent {
            val settings by controller.settings.collectAsState()
            val strings = resolveStrings(settings.language)
            var currentTab by rememberSaveable { mutableStateOf(MainTab.DASHBOARD) }
            var subScreen by rememberSaveable { mutableStateOf(SettingsSubScreen.NONE) }

            NotifyMeTheme(themeMode = settings.themeMode) {
                when (subScreen) {
                    SettingsSubScreen.TEMPLATES -> {
                        BackHandler { subScreen = SettingsSubScreen.NONE }
                        TemplatesScreen(
                            controller = controller,
                            strings = strings,
                            onBack = { subScreen = SettingsSubScreen.NONE },
                        )
                    }
                    SettingsSubScreen.RULES -> {
                        BackHandler { subScreen = SettingsSubScreen.NONE }
                        FilterRulesScreen(
                            controller = controller,
                            strings = strings,
                            onBack = { subScreen = SettingsSubScreen.NONE },
                        )
                    }
                    SettingsSubScreen.NONE -> {
                        Scaffold(
                            topBar = {
                                TopAppBar(
                                    title = {
                                        val title = when (currentTab) {
                                            MainTab.DASHBOARD -> strings.appTitle
                                            MainTab.CHANNELS -> strings.navChannels
                                            MainTab.HISTORY -> strings.navHistory
                                            MainTab.SETTINGS -> strings.navSettings
                                        }
                                        Text(title, fontWeight = FontWeight.SemiBold)
                                    },
                                )
                            },
                            bottomBar = {
                                NavigationBar {
                                    NavigationBarItem(
                                        selected = currentTab == MainTab.DASHBOARD,
                                        onClick = { currentTab = MainTab.DASHBOARD },
                                        icon = { Icon(Icons.Default.Dashboard, contentDescription = strings.navDashboard) },
                                        label = { Text(strings.navDashboard) },
                                    )
                                    NavigationBarItem(
                                        selected = currentTab == MainTab.CHANNELS,
                                        onClick = { currentTab = MainTab.CHANNELS },
                                        icon = { Icon(Icons.Default.Notifications, contentDescription = strings.navChannels) },
                                        label = { Text(strings.navChannels) },
                                    )
                                    NavigationBarItem(
                                        selected = currentTab == MainTab.HISTORY,
                                        onClick = { currentTab = MainTab.HISTORY },
                                        icon = { Icon(Icons.Default.History, contentDescription = strings.navHistory) },
                                        label = { Text(strings.navHistory) },
                                    )
                                    NavigationBarItem(
                                        selected = currentTab == MainTab.SETTINGS,
                                        onClick = { currentTab = MainTab.SETTINGS },
                                        icon = { Icon(Icons.Default.Settings, contentDescription = strings.navSettings) },
                                        label = { Text(strings.navSettings) },
                                    )
                                }
                            },
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding),
                            ) {
                                when (currentTab) {
                                    MainTab.DASHBOARD -> DashboardScreen(
                                        controller = controller,
                                        strings = strings,
                                        onRequestSmsPermission = {
                                            multiPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.RECEIVE_SMS,
                                                    Manifest.permission.READ_SMS,
                                                )
                                            )
                                        },
                                        onRequestPhonePermission = {
                                            multiPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.READ_PHONE_STATE,
                                                    Manifest.permission.READ_CALL_LOG,
                                                )
                                            )
                                        },
                                        onRequestNotificationPermission = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                singlePermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        },
                                        onRequestContactsPermission = {
                                            singlePermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                        },
                                        onRequestBatteryOptimization = { openBatteryOptimizationSettings() },
                                        onOpenAppInfo = { openAppInfoSettings() },
                                        onNavigateToHistory = { currentTab = MainTab.HISTORY },
                                        onNavigateToChannels = { currentTab = MainTab.CHANNELS },
                                    )
                                    MainTab.CHANNELS -> ChannelsScreen(
                                        controller = controller,
                                        strings = strings,
                                    )
                                    MainTab.HISTORY -> HistoryScreen(
                                        controller = controller,
                                        strings = strings,
                                    )
                                    MainTab.SETTINGS -> SettingsScreen(
                                        controller = controller,
                                        strings = strings,
                                        onOpenTemplates = { subScreen = SettingsSubScreen.TEMPLATES },
                                        onOpenFilterRules = { subScreen = SettingsSubScreen.RULES },
                                        onExportConfig = { includeSecrets ->
                                            pendingExportIncludeSecrets = includeSecrets
                                            exportLauncher.launch("notifyme-backup-v2.json")
                                        },
                                        onImportConfig = {
                                            importLauncher.launch(arrayOf("application/json", "*/*"))
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        controller.refreshReadiness()
        app.syncKeepAliveService()
    }

    @SuppressLint("BatteryLife")
    private fun openBatteryOptimizationSettings() {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:$packageName")
        }
        runCatching { startActivity(intent) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }
    }

    private fun openAppInfoSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        runCatching { startActivity(intent) }
    }
}
