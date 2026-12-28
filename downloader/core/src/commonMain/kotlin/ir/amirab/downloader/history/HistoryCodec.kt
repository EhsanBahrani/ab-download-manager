package ir.amirab.downloader.history

import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

object HistoryCodec {
    const val MAX_RECORDS = 100_000
    const val MAX_BYTES = 32 * 1024 * 1024

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(snapshot: HistorySnapshot): String {
        val clean = validate(snapshot)
        return json.encodeToString(clean).also {
            require(it.encodeToByteArray().size <= MAX_BYTES)
        }
    }

    fun decode(text: String): HistorySnapshot {
        require(text.encodeToByteArray().size <= MAX_BYTES) {
            "History file is too large"
        }

        return validate(
            json.decodeFromString<HistorySnapshot>(text)
        )
    }

    private fun validate(
        snapshot: HistorySnapshot
    ): HistorySnapshot {
        require(snapshot.schemaVersion == 1) {
            "Unsupported history schema"
        }

        require(snapshot.records.size <= MAX_RECORDS)

        return snapshot.copy(
            records = snapshot.records.map { record ->
                require(record.deviceId.isNotBlank())
                require(record.name.isNotBlank())
                require(record.contentLength >= -1L)
                require(record.dateAdded >= 0)
                require(record.updatedAt >= 0)
                require(record.status in setOf(
                    "Added", "Paused", "Downloading",
                    "Completed", "Error"
                ))

                record.copy(
                    url = HistoryRecordMapper.safeUrl(record.url)
                )
            }
        )
    }
}