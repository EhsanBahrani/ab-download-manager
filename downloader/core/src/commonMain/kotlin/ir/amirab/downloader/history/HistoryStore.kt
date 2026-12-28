package ir.amirab.downloader.history

import okio.FileSystem
import okio.Path
import okio.buffer

class HistoryStore(
    private val fileSystem: FileSystem,
    private val path: Path,
) {
    fun load(): HistorySnapshot {
        if (!fileSystem.exists(path)) {
            return HistorySnapshot(records = emptyList())
        }

        val size = fileSystem.metadata(path).size
        require(size != null && size <= HistoryCodec.MAX_BYTES)

        val text = fileSystem.source(path).buffer().use {
            it.readUtf8()
        }

        return HistoryCodec.decode(text)
    }

    fun save(snapshot: HistorySnapshot) {
        val parent = requireNotNull(path.parent)
        fileSystem.createDirectories(parent)

        val temporary = parent / "${path.name}.tmp"
        val text = HistoryCodec.encode(snapshot)

        fileSystem.sink(temporary).buffer().use {
            it.writeUtf8(text)
        }

        fileSystem.atomicMove(temporary, path)
    }

    fun importJson(text: String): HistorySnapshot {
        val incoming = HistoryCodec.decode(text)
        val current = load()

        val merged = HistorySnapshot(
            records = HistoryMerger.merge(
                current.records,
                incoming.records,
            )
        )

        save(merged)
        return merged
    }

    fun exportJson(): String =
        HistoryCodec.encode(load())
}