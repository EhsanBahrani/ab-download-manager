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