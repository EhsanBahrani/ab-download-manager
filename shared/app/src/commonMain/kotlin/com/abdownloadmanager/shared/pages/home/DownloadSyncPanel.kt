package com.abdownloadmanager.shared.pages.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.abdownloadmanager.shared.ui.widget.ActionButton
import com.abdownloadmanager.shared.util.DownloadSyncService
import com.abdownloadmanager.shared.util.ResponsiveDialog
import com.abdownloadmanager.shared.util.rememberResponsiveDialogState
import com.abdownloadmanager.shared.util.ui.myColors
import ir.amirab.downloader.history.TransferableDownload
import ir.amirab.downloader.history.HistoryRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun DownloadSyncPanel(
    service: DownloadSyncService,
    discovery: LanDiscovery,
    defaultFolder: String,
    onImport: suspend () -> String?,
    onExport: suspend (String, String) -> Unit,
    onChooseFolder: suspend (String) -> String?,
) {
    val dialog = rememberResponsiveDialogState(false)
    val scope = rememberCoroutineScope()

    var tasks by remember {
        mutableStateOf(emptyList<TransferableDownload>())
    }

    var history by remember {
        mutableStateOf(emptyList<HistoryRecord>())
    }

    var selected by remember {
        mutableStateOf<TransferableDownload?>(null)
    }

    var folder by remember { mutableStateOf(defaultFolder) }
    var name by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var lanBusy by remember { mutableStateOf(false) }
    var historyMode by remember { mutableStateOf(false) }
    var confirmExport by remember { mutableStateOf(false) }
    var unifiedExport by remember { mutableStateOf(false) }
    var confirmDownload by remember { mutableStateOf(false) }
    var duplicateCount by remember { mutableStateOf(0) }

    fun execute(block: suspend () -> Unit) {
        if (busy || lanBusy) return

        busy = true

        scope.launch {
            try {
                message = ""
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Operation failed: " +
                    e.javaClass.simpleName
            } finally {
                busy = false
            }
        }
    }

    ActionButton(
        text = "Sync",
        onClick = {
            folder = defaultFolder
            confirmDownload = false
            confirmExport = false
            dialog.show()
            execute {
                tasks = service.getImportedTasks()
            }
        },
    )

    ResponsiveDialog(
        state = dialog,
        onDismiss = {
            if (!busy && !lanBusy) dialog.hide()
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SyncText("Download Sync")

            LanSyncControls(
                    discovery = discovery,
                service = service,
                enabled = !busy,
                onBusyChanged = { lanBusy = it },
                onImported = {
                    tasks = it
                    historyMode = false
                    selected = null
                    confirmDownload = false
                },
            )

            Row(
                horizontalArrangement =
                    Arrangement.spacedBy(6.dp)
            ) {
                ActionButton(
                    text = "Tasks",
                    enabled = !busy && !lanBusy,
                    onClick = {
                        historyMode = false
                        selected = null
                        execute {
                            tasks = service.getImportedTasks()
                        }
                    },
                )

                ActionButton(
                    text = "History",
                    enabled = !busy && !lanBusy,
                    onClick = {
                        historyMode = true
                        selected = null
                        execute {
                            history =
                                ir.amirab.downloader.history
                                    .HistoryCodec.decode(
                                        service.exportHistory()
                                    ).records
                        }
                    },
                )

                ActionButton(
                    text = "Close",
                    enabled = !busy && !lanBusy,
                    onClick = { dialog.hide() },
                )
            }

            Row(
                horizontalArrangement =
                    Arrangement.spacedBy(6.dp)
            ) {
                ActionButton(
                    text = "Import",
                    enabled = !busy && !lanBusy,
                    onClick = {
                        execute {
                            val text = onImport()

                            if (text != null) {
                                if (historyMode) {
                                    history =
                                        service.importHistory(text)
                                            .records
                                } else {
                                    tasks =
                                        service.importTasks(text)
                                }

                                message = "Import completed"
                            }
                        }
                    },
                )

                ActionButton(
                    text = "Export",
                    enabled = !busy && !lanBusy,
                    onClick = {
                        if (historyMode) {
                            execute {
                                onExport(
                                    "abdm-history.json",
                                    service.exportHistory(),
                                )
                            }
                        } else {
                            unifiedExport = false
                            confirmExport = true
                        }
                    },
                )
            }

            Row(
                horizontalArrangement =
                    Arrangement.spacedBy(6.dp)
            ) {
                ActionButton(
                    text = "Import all",
                    enabled = !busy && !lanBusy,
                    onClick = {
                        execute {
                            val text = onImport()

                            if (text != null) {
                                tasks = service.importUnified(text)
                                historyMode = false
                                selected = null
                                confirmDownload = false
                                message = "Sync bundle imported"
                            }
                        }
                    },
                )

                ActionButton(
                    text = "Export all",
                    enabled = !busy && !lanBusy,
                    onClick = {
                        unifiedExport = true
                        confirmExport = true
                    },
                )
            }

            if (confirmExport) {
                SyncText(
                    "Export contains full download URLs. " +
                    "URLs may contain private access tokens."
                )

                ActionButton(
                    text = "Confirm export",
                    enabled = !busy && !lanBusy,
                    onClick = {
                        confirmExport = false

                        execute {
                            if (unifiedExport) {
                                onExport(
                                    "abdm-sync.json",
                                    service.exportUnified(),
                                )
                            } else {
                                onExport(
                                    "abdm-tasks.json",
                                    service.exportTasks(),
                                )
                            }
                        }
                    },
                )

                ActionButton(
                    text = "Cancel",
                    onClick = { confirmExport = false },
                )
            }

            if (historyMode) {
                LazyColumn(
                    modifier = Modifier.weight(1f, false),
                    verticalArrangement =
                        Arrangement.spacedBy(8.dp),
                ) {
                    items(history) { record ->
                        SyncText(record.name)
                        SyncText(
                            "${record.deviceName} | ${record.status}"
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f, false),
                    verticalArrangement =
                        Arrangement.spacedBy(8.dp),
                ) {
                    items(tasks) { task ->
                        Column {
                            SyncText(task.origin.name)

                            SyncText(
                                "${task.origin.deviceName} | " +
                                task.origin.status
                            )

                            ActionButton(
                                text = "Select",
                                enabled = !busy && !lanBusy,
                                onClick = {
                                    confirmDownload = false
                                    selected = task
                                    name = task.origin.name

                                    execute {
                                        duplicateCount =
                                            service.findDuplicates(
                                                task
                                            ).size
                                    }
                                },
                            )
                        }
                    }
                }

                selected?.let { task ->
                    SyncText("Destination folder")

                    ActionButton(
                        text = "Use default folder",
                        enabled = !busy && !lanBusy,
                        onClick = {
                            folder = defaultFolder
                            confirmDownload = false
                        },
                    )

                    BasicTextField(
                        value = folder,
                        onValueChange = {
                            folder = it
                            confirmDownload = false
                        },
                        enabled = !busy && !lanBusy,
                        textStyle = TextStyle(
                            color = myColors.onBackground
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    ActionButton(
                        text = "Browse folders",
                        enabled = !busy && !lanBusy,
                        onClick = {
                            execute {
                                val chosen = onChooseFolder(folder)

                                if (!chosen.isNullOrBlank()) {
                                    folder = chosen
                                    confirmDownload = false
                                }
                            }
                        },
                    )


                    SyncText("Filename")

                    BasicTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            confirmDownload = false
                        },
                        enabled = !busy && !lanBusy,
                        textStyle = TextStyle(
                            color = myColors.onBackground
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    SyncText(
                        "Possible history matches: $duplicateCount"
                    )

                    if (task.requiresCredentials) {
                        SyncText(
                            "Additional download configuration " +
                            "is required."
                        )
                    }

                    if (!confirmDownload) {
                        ActionButton(
                            text = "Prepare download",
                            enabled = !busy && !lanBusy &&
                                folder.isNotBlank() &&
                                name.isNotBlank() &&
                                !task.requiresCredentials,
                            onClick = {
                                confirmDownload = true
                            },
                        )
                    } else {
                        SyncText(
                            "New downloads start from zero. " +
                            "Existing local tasks may be reused."
                        )

                        ActionButton(
                            text = "Add only",
                            enabled = !busy && !lanBusy,
                            onClick = {
                                confirmDownload = false

                                execute {
                                    val id = service.downloadHere(
                                        task = task,
                                        destinationFolder = folder,
                                        destinationName = name,
                                        startImmediately = false,
                                    )

                                    message = "Local task: $id"
                                }
                            },
                        )

                        ActionButton(
                            text = "Download here",
                            enabled = !busy && !lanBusy,
                            onClick = {
                                confirmDownload = false

                                execute {
                                    val id = service.downloadHere(
                                        task = task,
                                        destinationFolder = folder,
                                        destinationName = name,
                                        startImmediately = true,
                                    )

                                    message = "Local task: $id"
                                }
                            },
                        )

                        ActionButton(
                            text = "Download as new copy",
                            enabled = !busy && !lanBusy,
                            onClick = {
                                confirmDownload = false

                                execute {
                                    val id = service.downloadHere(
                                        task = task,
                                        destinationFolder = folder,
                                        destinationName = name,
                                        startImmediately = true,
                                        forceNewDownload = true,
                                    )

                                    message = "Local task: $id"
                                }
                            },
                        )
                    }
                }
            }

            if (busy) SyncText("Working...")
            if (message.isNotBlank()) SyncText(message)
        }
    }
}

@Composable
private fun SyncText(text: String) {
    BasicText(
        text = text,
        style = TextStyle(color = myColors.onBackground),
    )
}