package ir.amirab.downloader.history

import ir.amirab.downloader.downloaditem.IDownloadItem
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object HistoryRecordMapper {

    fun safeUrl(url: String): String {
        val parsed = url.toHttpUrlOrNull() ?: return ""

        return parsed.newBuilder()
            .username("")
            .password("")
            .query(null)
            .fragment(null)
            .build()
            .toString()
    }

    fun fromDownload(
        item: IDownloadItem,
        deviceId: String,
        deviceName: String,
        updatedAt: Long,
    ): HistoryRecord = HistoryRecord(
        deviceId = deviceId,
        deviceName = deviceName,
        localId = item.id,
        name = item.name,
        url = safeUrl(item.link),
        contentLength = item.contentLength,
        dateAdded = item.dateAdded,
        startTime = item.startTime,
        completeTime = item.completeTime,
        status = item.status.name,
        updatedAt = updatedAt,
    )
}