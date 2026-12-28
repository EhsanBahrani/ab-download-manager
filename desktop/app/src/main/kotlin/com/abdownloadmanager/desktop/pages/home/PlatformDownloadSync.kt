package com.abdownloadmanager.desktop.pages.home

import androidx.compose.runtime.Composable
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
    DownloadSyncPanel(
        service = component.downloadSyncService,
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