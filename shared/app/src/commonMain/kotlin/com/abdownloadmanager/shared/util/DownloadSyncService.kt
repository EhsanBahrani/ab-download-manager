package com.abdownloadmanager.shared.util

import ir.amirab.downloader.db.DownloadListFileStorage
import ir.amirab.downloader.downloaditem.DownloadStatus
import ir.amirab.downloader.history.DownloadTransferCodec
import ir.amirab.downloader.history.TransferableDownload
import ir.amirab.downloader.history.SyncedDownloadController
import ir.amirab.downloader.history.DuplicateMatch
import ir.amirab.downloader.history.HistorySnapshot

class DownloadSyncService(
    private val system: DownloadSystem,
) {
    private val manager
        get() = system.downloadManager

    private val storage: DownloadListFileStorage
        get() = manager.dlListDb as? DownloadListFileStorage
            ?: error("Sync storage is unavailable")

    private val controller by lazy {
        SyncedDownloadController(
            manager = manager,
            directory = storage.syncStorageDirectory,
        )
    }

    suspend fun exportTasks(): String {
        manager.awaitBoot()

        val snapshot = storage.historyService
            .createTransferSnapshot(
                manager.getDownloadList()
            )

        return DownloadTransferCodec.encode(snapshot)
    }

    suspend fun importTasks(
        text: String
    ): List<TransferableDownload> {
        manager.awaitBoot()
        return controller.importTasks(text)
    }

    suspend fun getImportedTasks(): List<TransferableDownload> {
        manager.awaitBoot()
        return controller.getImportedTasks()
    }

    suspend fun exportHistory(): String {
        manager.awaitBoot()
        return storage.exportHistoryJson()
    }

    suspend fun importHistory(
        text: String
    ): HistorySnapshot {
        manager.awaitBoot()
        return storage.importHistoryJson(text)
    }

    suspend fun findDuplicates(
        task: TransferableDownload
    ): List<DuplicateMatch> {
        manager.awaitBoot()

        return storage.historyService.findDuplicates(
            name = task.origin.name,
            url = task.downloadUrl,
            contentLength = task.origin.contentLength,
        )
    }

    suspend fun downloadHere(
        task: TransferableDownload,
        destinationFolder: String,
        destinationName: String = task.origin.name,
        startImmediately: Boolean = true,
        forceNewDownload: Boolean = false,
        confirmedWithoutCredentials: Boolean = false,
    ): Long {
        manager.awaitBoot()

        val id = controller.downloadHere(
            task = task,
            destinationFolder = destinationFolder,
            destinationName = destinationName,
            startImmediately = false,
            forceNewDownload = forceNewDownload,
            confirmedWithoutCredentials =
                confirmedWithoutCredentials,
        )

        val item = manager.dlListDb.getById(id)

        if (
            startImmediately &&
            item != null &&
            item.status != DownloadStatus.Completed
        ) {
            system.userManualResume(id)
        }

        return id
    }
}