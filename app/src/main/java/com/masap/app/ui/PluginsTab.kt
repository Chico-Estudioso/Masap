package com.masap.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.masap.app.core.MasapPlugin
import com.masap.app.core.PluginSetup
import com.masap.app.core.SetupAction

@Composable
fun PluginsTab(
    plugins: List<MasapPlugin>,
    enabledIds: Set<String>,
    listenerEnabled: Boolean,
    setupRefreshKey: Int,
    onToggle: (String, Boolean) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onSetupChanged: () -> Unit,
    onPinSetup: (MasapPlugin) -> Unit
) {
    val context = LocalContext.current
    var pendingPlugin by remember { mutableStateOf<MasapPlugin?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val plugin = pendingPlugin
        pendingPlugin = null
        if (plugin != null) {
            plugin.onSetupResult(context, result.resultCode, result.data)
            onSetupChanged()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Header()

        PermissionCard(
            granted = listenerEnabled,
            onOpenSettings = onOpenNotificationSettings
        )

        plugins
            .sortedBy { it.category.ordinal }
            .forEach { plugin ->
                val setup = pluginSetup(plugin, context, setupRefreshKey)
                PluginCard(
                    plugin = plugin,
                    enabled = plugin.id in enabledIds,
                    setup = setup,
                    onToggle = { onToggle(plugin.id, it) },
                    onSetupAction = { action ->
                        when (action) {
                            is SetupAction.LaunchForResult -> {
                                pendingPlugin = plugin
                                launcher.launch(action.intent)
                            }
                            SetupAction.Pin -> onPinSetup(plugin)
                        }
                    }
                )
            }
    }
}

private fun pluginSetup(plugin: MasapPlugin, context: android.content.Context, key: Int): PluginSetup? =
    runCatching { plugin.setup(context) }.getOrNull()

@Composable
private fun Header() {
    Column {
        Text(
            text = "Masap",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Complementos para WhatsApp, sin anuncios.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PermissionCard(granted: Boolean, onOpenSettings: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (granted) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (granted) "Acceso a notificaciones activo"
                else "Falta el acceso a notificaciones",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Masap lee lo que WhatsApp muestra en sus notificaciones. " +
                    "Android pide activar este permiso a mano.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!granted) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onOpenSettings) {
                    Text("Abrir ajustes")
                }
            }
        }
    }
}

@Composable
private fun PluginCard(
    plugin: MasapPlugin,
    enabled: Boolean,
    setup: PluginSetup?,
    onToggle: (Boolean) -> Unit,
    onSetupAction: (SetupAction) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plugin.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = plugin.category.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Switch(checked = enabled, onCheckedChange = onToggle)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = plugin.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (setup != null) {
                Spacer(modifier = Modifier.height(10.dp))
                if (setup.statusText != null) {
                    Text(
                        text = setup.statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (setup.action != null && setup.actionLabel != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = { onSetupAction(setup.action) }) {
                        Text(setup.actionLabel)
                    }
                }
            }
        }
    }
}
