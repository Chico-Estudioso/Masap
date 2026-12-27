package com.masap.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.masap.app.core.PluginManager
import com.masap.app.ui.theme.MasapTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MasapTheme {
                MasapRoot(openTab = intent.getIntExtra(EXTRA_OPEN_TAB, TAB_PLUGINS))
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_TAB = "open_tab"
        const val TAB_PLUGINS = 0
        const val TAB_DELETED = 1
        const val TAB_EDITED = 2
    }
}

private enum class MasapTab(val label: String) {
    PLUGINS("Plugins"),
    DELETED("Borrados"),
    EDITED("Editados")
}

@Composable
private fun MasapRoot(openTab: Int) {
    val context = LocalContext.current
    val manager = remember { PluginManager.getInstance(context) }
    val enabled by manager.enabled.collectAsState()

    var tab by rememberSaveable {
        mutableIntStateOf(openTab.coerceIn(0, MasapTab.entries.lastIndex))
    }
    var listenerEnabled by remember { mutableStateOf(isNotificationAccessGranted(context)) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var setupRefreshKey by remember { mutableIntStateOf(0) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        listenerEnabled = isNotificationAccessGranted(context)
        refreshKey++
    }

    // Avisa a los plugins activos al volver a la app (por ejemplo, para copiar estados).
    LaunchedEffect(refreshKey) {
        withContext(Dispatchers.IO) { manager.dispatchForeground() }
        setupRefreshKey++
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun togglePlugin(id: String, enable: Boolean) {
        manager.setEnabled(id, enable)
        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = tab) {
                MasapTab.entries.forEach { item ->
                    Tab(
                        selected = tab == item.ordinal,
                        onClick = { tab = item.ordinal },
                        text = { Text(item.label) }
                    )
                }
            }
            when (MasapTab.entries[tab]) {
                MasapTab.PLUGINS -> PluginsTab(
                    plugins = manager.plugins(),
                    enabledIds = enabled,
                    listenerEnabled = listenerEnabled,
                    setupRefreshKey = setupRefreshKey,
                    onToggle = ::togglePlugin,
                    onOpenNotificationSettings = {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    },
                    onSetupChanged = { refreshKey++ }
                )
                MasapTab.DELETED -> DeletedTab(refreshKey = refreshKey)
                MasapTab.EDITED -> EditedTab(refreshKey = refreshKey)
            }
        }
    }
}

private fun isNotificationAccessGranted(context: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
