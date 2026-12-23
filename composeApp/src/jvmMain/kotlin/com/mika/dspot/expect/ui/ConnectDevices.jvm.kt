package com.mika.dspot.expect.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mika.dspot.connect.DSpotConnectServer
import com.mika.dspot.viewModel.SharedViewModel

@Composable
actual fun ConnectDevicesDialog(
    sharedViewModel: SharedViewModel,
    onDismiss: () -> Unit,
) {
    val state by DSpotConnectServer.state.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Connect to a device") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("●", color = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("This computer", fontWeight = FontWeight.SemiBold)
                        Text(if (state.phoneConnected) "Phone connected" else "Ready on your local network", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (state.error != null) {
                    Text(state.error!!, color = MaterialTheme.colorScheme.error)
                } else {
                    Text("On your phone, open the mini player’s device button and enter this address and code. Keep both devices on the same Wi‑Fi.", style = MaterialTheme.typography.bodyMedium)
                    Text("Computer address", style = MaterialTheme.typography.labelMedium)
                    Text("${state.address}:${state.port}", fontFamily = FontFamily.Monospace)
                    if (state.alternateAddresses.isNotEmpty()) {
                        Text(
                            "Other local IPs: ${state.alternateAddresses.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("One-time pairing code", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = state.pairingCode.ifBlank { "Paired · generate a new code to pair another phone" },
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text("The code expires after 10 minutes. Once paired, playback commands use a private device token over your local network.", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { DSpotConnectServer.newPairingCode() }) { Text("New code") }
                Button(onClick = onDismiss, shape = RoundedCornerShape(12.dp)) { Text("Done") }
            }
        },
    )
}
