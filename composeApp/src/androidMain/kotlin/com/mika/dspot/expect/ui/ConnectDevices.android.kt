package com.mika.dspot.expect.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mika.dspot.connect.ConnectStatus
import com.mika.dspot.connect.DSpotConnectClient
import com.mika.domain.manager.DataStoreManager
import com.mika.dspot.viewModel.SharedViewModel
import com.mika.dspot.viewModel.UIEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private const val CONNECT_HOST_KEY = "dspot_connect_host"
private const val CONNECT_TOKEN_KEY = "dspot_connect_token"

@Composable
actual fun ConnectDevicesDialog(
    sharedViewModel: SharedViewModel,
    onDismiss: () -> Unit,
) {
    val dataStore: DataStoreManager = koinInject()
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var host by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var token by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf<ConnectStatus?>(null) }
    var isConnecting by remember { mutableStateOf(false) }
    var isSeeking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var seek by remember { mutableFloatStateOf(0f) }
    val localTrack by sharedViewModel.nowPlayingState.collectAsState()
    val localTimeline by sharedViewModel.timeline.collectAsState()
    val localPlaying = sharedViewModel.controllerState.collectAsState().value.isPlaying
    val localVideoId = localTrack?.songEntity?.videoId.orEmpty()

    LaunchedEffect(dataStore) {
        host = dataStore.getString(CONNECT_HOST_KEY).first().orEmpty()
        token = dataStore.getString(CONNECT_TOKEN_KEY).first().orEmpty()
        if (host.isNotBlank() && token.isNotBlank()) {
            status = DSpotConnectClient.fetchStatus(host, token)
            if (status == null) {
                error = "Computer is offline. Reconnect when it is available on this Wi‑Fi."
            }
        }
    }

    LaunchedEffect(host, token) {
        while (host.isNotBlank() && token.isNotBlank()) {
            status = DSpotConnectClient.fetchStatus(host, token)
            if (status == null) {
                error = "Can't reach this computer. Check that it is open and on the same Wi‑Fi."
                break
            }
            delay(1800)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Connect", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Available devices", style = MaterialTheme.typography.titleMedium)
            if (token.isNotBlank()) {
                DeviceRow(
                    title = status?.deviceName ?: "D-Spot Desktop · $host",
                    subtitle = when {
                        status == null -> "Offline · reconnect when the computer is available"
                        status?.title.isNullOrBlank() -> "Connected · ready to play"
                        else -> "${status?.title} · ${status?.artist}"
                    },
                    active = status != null,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (status == null) {
                    TextButton(onClick = {
                        scope.launch {
                            error = null
                            status = DSpotConnectClient.fetchStatus(host, token)
                            if (status == null) error = "Computer is still offline. Check Wi‑Fi and the desktop app."
                        }
                    }) { Text("Reconnect") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { scope.launch { DSpotConnectClient.sendCommand(host, token, "previous") } }, enabled = status != null) { Text("Previous") }
                    Button(onClick = { scope.launch { DSpotConnectClient.sendCommand(host, token, "play_pause") } }, enabled = status != null) {
                        Text(if (status?.isPlaying == true) "Pause" else "Play")
                    }
                    TextButton(onClick = { scope.launch { DSpotConnectClient.sendCommand(host, token, "next") } }, enabled = status != null) { Text("Next") }
                }
                val current = status
                if (current != null && current.durationMs > 0L) {
                    LaunchedEffect(current.positionMs, current.durationMs, isSeeking) {
                        if (!isSeeking) seek = current.positionMs.toFloat().coerceIn(0f, current.durationMs.toFloat())
                    }
                    Slider(
                        value = seek,
                        onValueChange = { seek = it; isSeeking = true },
                        onValueChangeFinished = {
                            isSeeking = false
                            val percent = seek / current.durationMs * 100f
                            scope.launch { DSpotConnectClient.sendCommand(host, token, "seek", percent.toString()) }
                        },
                        valueRange = 0f..current.durationMs.toFloat(),
                    )
                }
                Text("Volume", style = MaterialTheme.typography.labelMedium)
                var volume by remember(status?.volume) { mutableFloatStateOf((status?.volume ?: 100).toFloat()) }
                Slider(
                    value = volume,
                    onValueChange = { volume = it },
                    onValueChangeFinished = {
                        scope.launch { DSpotConnectClient.sendCommand(host, token, "volume", (volume / 100f).toString()) }
                    },
                    valueRange = 0f..100f,
                    enabled = status != null,
                )
                Button(
                    onClick = {
                        val track = current
                        if (track?.videoId.orEmpty().isNotBlank()) {
                            scope.launch {
                                sharedViewModel.playConnectTrack(track!!.videoId, track.positionMs)
                                if (track.isPlaying) DSpotConnectClient.sendCommand(host, token, "play_pause")
                            }
                        }
                    },
                    enabled = current?.videoId.orEmpty().isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("Play this on phone") }
                Button(
                    onClick = {
                        scope.launch {
                            val position = localTimeline.current.coerceAtLeast(0L)
                            if (DSpotConnectClient.sendCommand(host, token, "play_track", "$localVideoId|$position") && localPlaying) {
                                sharedViewModel.onUIEvent(UIEvent.PlayPause)
                            }
                        }
                    },
                    enabled = status != null && localVideoId.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("Play phone's current track on PC") }
                TextButton(
                    onClick = {
                        scope.launch {
                            dataStore.putString(CONNECT_HOST_KEY, "")
                            dataStore.putString(CONNECT_TOKEN_KEY, "")
                            token = ""
                            status = null
                        }
                    },
                ) { Text("Disconnect") }
            } else {
                Text("Pair your computer once. After that, it will appear here whenever it is available on your Wi‑Fi.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it.trim().take(64) },
                    label = { Text("Computer IP address") },
                    placeholder = { Text("192.168.1.20") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter(Char::isDigit).take(6) },
                    label = { Text("One-time pairing code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
                Button(
                    onClick = {
                        scope.launch {
                            isConnecting = true
                            error = null
                            val address = host.removePrefix("http://").substringBefore(':').trim()
                            val paired = DSpotConnectClient.pair(address, code)
                            if (paired == null) {
                                error = "Pairing failed. Check the IP, code, Wi‑Fi and desktop firewall."
                            } else {
                                host = address
                                token = paired.token
                                status = DSpotConnectClient.fetchStatus(address, paired.token)
                                dataStore.putString(CONNECT_HOST_KEY, address)
                                dataStore.putString(CONNECT_TOKEN_KEY, paired.token)
                                if (status == null) error = "Paired, but the computer did not answer. Try again."
                            }
                            isConnecting = false
                        }
                    },
                    enabled = !isConnecting && host.isNotBlank() && code.length == 6,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) { Text(if (isConnecting) "Connecting…" else "Connect to computer") }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun DeviceRow(title: String, subtitle: String, active: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (active) "●" else "○", color = MaterialTheme.colorScheme.primary)
            Text(title, fontWeight = FontWeight.SemiBold)
        }
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
