package com.abdownloadmanager.android.pages.home

import android.net.Uri
import com.abdownloadmanager.resources.Res
import ir.amirab.util.compose.asStringSource
import com.abdownloadmanager.android.pages.directorypicker.rememberAndroidDirectoryPickerLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.abdownloadmanager.shared.pages.home.DownloadSyncPanel
import ir.amirab.downloader.history.HistoryCodec
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PlatformDownloadSync(component: HomeComponent) {
    val context = LocalContext.current

    var pendingImport by remember {
        mutableStateOf<CompletableDeferred<Uri?>?>(null)
    }

    var pendingExport by remember {
        mutableStateOf<CompletableDeferred<Uri?>?>(null)
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) {
        pendingImport?.complete(it)
        pendingImport = null
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/json"
        )
    ) {
        pendingExport?.complete(it)
        pendingExport = null
    }

    var pendingFolder by remember {
        mutableStateOf<CompletableDeferred<String?>?>(null)
    }

    val folderPicker = rememberAndroidDirectoryPickerLauncher(
        title = Res.string.download_location.asStringSource(),
        initialDirectory = null,
    ) { directory ->
        pendingFolder?.complete(directory)
        pendingFolder = null
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFolder?.cancel()
            pendingImport?.cancel()
            pendingExport?.cancel()
        }
    }

    var pendingFolder by remember {
        mutableStateOf<CompletableDeferred<String?>?>(null)
    }

    val folderPicker = rememberAndroidDirectoryPickerLauncher(
        title = Res.string.download_location.asStringSource(),
        initialDirectory = null,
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
            val result = CompletableDeferred<Uri?>()
            pendingImport = result

            importLauncher.launch(
                arrayOf("application/json", "text/plain")
            )

            val uri = result.await()

            if (uri == null) {
                null
            } else {
                withContext(Dispatchers.IO) {
                    requireNotNull(
                        context.contentResolver.openInputStream(uri)
                    ).use { input ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)

                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break

                            require(
                                output.size() + count <=
                                    HistoryCodec.MAX_BYTES
                            )

                            output.write(buffer, 0, count)
                        }

                        output.toString("UTF-8")
                    }
                }
            }
        },
        onExport = { filename, text ->
            val result = CompletableDeferred<Uri?>()
            pendingExport = result

            exportLauncher.launch(filename)

            val uri = result.await()

            if (uri != null) {
                withContext(Dispatchers.IO) {
                    requireNotNull(
                        context.contentResolver.openOutputStream(
                            uri, "wt"
                        )
                    ).use {
                        it.write(text.encodeToByteArray())
                    }
                }
            }
        },
    )
}