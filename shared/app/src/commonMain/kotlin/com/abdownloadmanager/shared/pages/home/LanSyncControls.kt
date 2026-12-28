package com.abdownloadmanager.shared.pages.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.abdownloadmanager.shared.ui.widget.ActionButton
import com.abdownloadmanager.shared.util.DownloadSyncService
import com.abdownloadmanager.shared.util.ui.myColors
import ir.amirab.downloader.history.LanSyncSession
import ir.amirab.downloader.history.TransferableDownload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.net.InetAddress

@Composable
internal fun LanSyncControls(
    service: DownloadSyncService,
    enabled: Boolean,
    onBusyChanged: (Boolean) -> Unit,
    onImported: (List<TransferableDownload>) -> Unit,
) {
    val scope = rememberCoroutineScope()

    var expanded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var consent by remember { mutableStateOf(false) }
    var addresses by remember {
        mutableStateOf(emptyList<InetAddress>())
    }

    var selectedAddress by remember {
        mutableStateOf<InetAddress?>(null)
    }

    var session by remember {
        mutableStateOf<LanSyncSession?>(null)
    }

    var incomingCode by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose {
            session?.close()
        }
    }

    fun execute(block: suspend () -> Unit) {
        if (busy || !enabled) return

        busy = true
        onBusyChanged(true)

        scope.launch {
            try {
                message = ""
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "LAN sync failed: " +
                    e.javaClass.simpleName
            } finally {
                session?.close()
                session = null
                incomingCode = ""
                busy = false
                onBusyChanged(false)
            }
        }
    }

    ActionButton(
        text = if (expanded) "Hide LAN" else "LAN Sync",
        enabled = enabled && !busy,
        onClick = {
            expanded = !expanded
            consent = false

            if (expanded) {
                execute {
                    addresses = service.localNetworkAddresses()
                    selectedAddress = addresses.firstOrNull()
                }
            }
        },
    )

    if (!expanded) return

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (!consent) {
            LanText(
                "LAN sync exchanges download history and full " +
                "download URLs, which may contain private tokens. " +
                "Share the pairing code only with your own device."
            )

            ActionButton(
                text = "Continue",
                enabled = enabled && !busy,
                onClick = { consent = true },
            )
        } else {
            if (addresses.isEmpty()) {
                LanText("No local IPv4 interface found.")
            }

            selectedAddress?.let { address ->
                LanText("Host IP: ${address.hostAddress}")

                if (addresses.size > 1) {
                    ActionButton(
                        text = "Change interface",
                        enabled = enabled && !busy,
                        onClick = {
                            val index = addresses.indexOf(address)

                            selectedAddress = addresses[
                                (index + 1) % addresses.size
                            ]
                        },
                    )
                }
            }

            ActionButton(
                text = "Host session",
                enabled = enabled && !busy &&
                    selectedAddress != null,
                onClick = {
                    val address = selectedAddress

                    if (address != null) {
                        execute {
                            val host = service.hostLan(address)

                            session = host
                            message = "Waiting for another device..."

                            val imported = service.receiveLan(host)

                            onImported(imported)
                            message = "Synchronization completed"
                        }
                    }
                },
            )

            session?.let { host ->
                LanText("Pairing code (private):")

                SelectionContainer {
                    LanText(host.pairingCode)
                }

                ActionButton(
                    text = "Cancel hosting",
                    onClick = {
                        host.close()
                    },
                )
            }

            LanText("Connect using pairing code:")

            BasicTextField(
                value = incomingCode,
                onValueChange = { incomingCode = it },
                enabled = enabled && !busy,
                singleLine = true,
                textStyle = TextStyle(
                    color = myColors.onBackground
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            ActionButton(
                text = "Synchronize",
                enabled = enabled && !busy &&
                    incomingCode.isNotBlank(),
                onClick = {
                    val code = incomingCode

                    execute {
                        val imported = service.connectLan(code)

                        onImported(imported)
                        message = "Synchronization completed"
                    }
                },
            )
        }

        if (busy) LanText("LAN operation in progress...")

        if (message.isNotBlank()) {
            LanText(message)
        }
    }
}

@Composable
private fun LanText(text: String) {
    BasicText(
        text = text,
        style = TextStyle(color = myColors.onBackground),
    )
}