package com.abdownloadmanager.desktop.pages.home

import androidx.compose.runtime.*
import com.abdownloadmanager.desktop.ui.util.rememberMyDirectoryPickerLauncher
import kotlinx.coroutines.CompletableDeferred
import com.abdownloadmanager.shared.pages.home.DownloadSyncPanel
import ir.amirab.downloader.history.HistoryCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

private fun chooseSyncFile(
    save: Boolean,
    filename: String? = null,
): File? {
    val dialog = FileDialog(
        null as Frame?,
        if (save) "Export downloads" else "Import downloads",
        if (save) FileDialog.SAVE else FileDialog.LOAD,
    )

    try {
        dialog.file = filename ?: "*.json"
        dialog.isVisible = true

        val directory = dialog.directory ?: return null
        val file = dialog.file ?: return null

        return File(directory, file)
    } finally {
        dialog.dispose()
    }
}

@Composable
fun PlatformDownloadSync(component: HomeComponent) {
    var pendingFolder by remember {
        mutableStateOf<CompletableDeferred<String?>?>(null)
    }

    val folderPicker = rememberMyDirectoryPickerLauncher(
        title = "Download location",
        attachToWindow = true,
    ) { directory ->
        pendingFolder?.complete(directory)
        pendingFolder = null
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFolder?.cancel()
        }
    }

    var pendingFolder by remember {
        mutableStateOf<CompletableDeferred<String?>?>(null)
    }

    val folderPicker = rememberMyDirectoryPickerLauncher(
        title = "Download location",
        attachToWindow = true,
    ) { directory ->
        pendingFolder?.complete(directory)
        pendingFolder = null
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFolder?.cancel()
        }
    }

    DownloadSyncPanel(
        service = component.downloadSyncService,
        onChooseFolder = {
            val result = CompletableDeferred<String?>()
            pendingFolder = result

            try {
                folderPicker.launch()
                result.await()
            } finally {
                if (pendingFolder === result) {
                    pendingFolder = null
                }
            }
        },
        onChooseFolder = {
            val result = CompletableDeferred<String?>()
            pendingFolder = result

            try {
                folderPicker.launch()
                result.await()
            } finally {
                if (pendingFolder === result) {
                    pendingFolder = null
                }
            }
        },
        onImport = {
            val file = chooseSyncFile(false)

            if (file == null) {
                null
            } else {
                withContext(Dispatchers.IO) {
                    require(
                        file.length() <= HistoryCodec.MAX_BYTES
                    )

                    file.readText(Charsets.UTF_8)
                }
            }
        },
        onExport = { filename, text ->
            val file = chooseSyncFile(true, filename)

            if (file != null) {
                withContext(Dispatchers.IO) {
                    file.writeText(text, Charsets.UTF_8)
                }
            }
        },
    )
}