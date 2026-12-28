package ir.amirab.downloader.history

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import okio.FileSystem
import okio.Path.Companion.toOkioPath

@Serializable
data class LocalTaskBinding(
    val deviceId: String,
    val originId: Long,
    val originDateAdded: Long,
    val localDownloadId: Long,
    val localDateAdded: Long,
) {
    fun matches(task: TransferableDownload): Boolean =
        deviceId == task.origin.deviceId &&
        originId == task.origin.localId &&
        originDateAdded == task.origin.dateAdded
}

@Serializable
data class ImportedTaskState(
    val tasks: List<TransferableDownload> = emptyList(),
    val bindings: List<LocalTaskBinding> = emptyList(),
)

class ImportedTaskStore(
    private val directory: File,
) {
    private val file = directory.resolve("imported-tasks.json")

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun migrateFrom(legacyDirectory: File) {
        val legacyFile =
            legacyDirectory.resolve("imported-tasks.json")

        if (!legacyFile.isFile) return

        if (legacyFile.canonicalFile == file.canonicalFile) {
            return
        }

        val marker =
            directory.resolve("legacy-import-migrated")

        if (marker.exists()) return

        val legacy = ImportedTaskStore(legacyDirectory).load()
        val current = load()

        val merged = ImportedTaskState(
            tasks = TransferTaskMerger.merge(
                legacy.tasks,
                current.tasks,
            ),
            bindings = (current.bindings + legacy.bindings)
                .distinctBy {
                    Triple(
                        it.deviceId,
                        it.originId,
                        it.originDateAdded,
                    )
                },
        )

        save(merged)

        // Preserve the original file as a recovery copy.
        marker.writeText("1")
    }

    fun load(): ImportedTaskState {
        if (!file.exists()) {
            return ImportedTaskState()
        }

        require(file.length() <= HistoryCodec.MAX_BYTES)

        return json.decodeFromString<ImportedTaskState>(
            file.readText()
        )
    }

    fun save(state: ImportedTaskState) {
        require(directory.isDirectory || directory.mkdirs())

        val text = json.encodeToString(state)

        require(
            text.encodeToByteArray().size <= HistoryCodec.MAX_BYTES
        )

        val temporary =
            directory.resolve("imported-tasks.tmp")

        temporary.writeText(text)

        FileSystem.SYSTEM.atomicMove(
            temporary.toOkioPath(),
            file.toOkioPath(),
        )
    }
}