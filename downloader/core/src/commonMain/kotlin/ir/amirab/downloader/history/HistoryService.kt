package ir.amirab.downloader.history

import ir.amirab.downloader.downloaditem.IDownloadItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.File
import java.util.UUID

class HistoryService(
    private val directory: File,
    private val deviceName: String,
) {
    private val mutex = Mutex()

    private val store = HistoryStore(
        FileSystem.SYSTEM,
        directory.resolve("history.json").toOkioPath(),
    )

    private val deviceId: String by lazy {
        check(directory.isDirectory || directory.mkdirs())

        val identityFile = directory.resolve("device-id.txt")

        if (identityFile.exists()) {
            UUID.fromString(
                identityFile.readText().trim()
            ).toString()
        } else {
            UUID.randomUUID().toString().also { id ->
                val temporary =
                    directory.resolve("device-id.tmp")

                temporary.writeText(id)

                FileSystem.SYSTEM.atomicMove(
                    temporary.toOkioPath(),
                    identityFile.toOkioPath(),
                )
            }
        }
    }

    suspend fun createTransferSnapshot(
        items: List<IDownloadItem>,
    ): DownloadTransferSnapshot =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                DownloadTransferSnapshot(
                    tasks = items.map { item ->
                        DownloadTransferMapper.fromDownload(
                            item = item,
                            deviceId = deviceId,
                            deviceName = deviceName,
                            updatedAt = System.currentTimeMillis(),
                        )
                    }
                )
            }
        }

    suspend fun record(item: IDownloadItem) {
        recordAll(listOf(item))
    }

    suspend fun recordAll(items: List<IDownloadItem>) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val current = store.load()
                val existing =
                    current.records.associateBy { it.key }

                val now = System.currentTimeMillis()

                val incoming = items.map { item ->
                    val candidate =
                        HistoryRecordMapper.fromDownload(
                            item = item,
                            deviceId = deviceId,
                            deviceName = deviceName,
                            updatedAt = now,
                        )

                    val previous = existing[candidate.key]

                    if (
                        previous != null &&
                        candidate.copy(
                            updatedAt = previous.updatedAt
                        ) == previous
                    ) {
                        previous
                    } else {
                        candidate
                    }
                }

                val merged = HistorySnapshot(
                    records = HistoryMerger.merge(
                        current.records,
                        incoming,
                    )
                )

                if (merged != current) {
                    store.save(merged)
                }
            }
        }
    }

    suspend fun snapshot(): HistorySnapshot =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                store.load()
            }
        }

    suspend fun exportJson(): String =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                store.exportJson()
            }
        }

    suspend fun importJson(
        text: String
    ): HistorySnapshot =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                store.importJson(text)
            }
        }

    suspend fun findDuplicates(
        name: String,
        url: String,
        contentLength: Long,
    ): List<DuplicateMatch> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                DuplicateMatcher.find(
                    name,
                    url,
                    contentLength,
                    store.load().records,
                )
            }
        }
}