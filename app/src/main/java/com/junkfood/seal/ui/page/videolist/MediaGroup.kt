package com.junkfood.seal.ui.page.videolist

import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.component.MediaKind
import com.junkfood.seal.util.DatabaseUtil

/**
 * Media rows that came from one link (one X post with several pictures/videos, or the same URL
 * downloaded into several files) and are therefore shown as a single card. The list still
 * operates on rows for selection and deletion; this is only the display unit.
 */
data class MediaGroup(val key: String, val items: List<DownloadedVideoInfo>) {

    init {
        check(items.isNotEmpty()) { "MediaGroup requires at least one row" }
    }

    val cover: DownloadedVideoInfo
        get() = items.first()

    val itemCount: Int
        get() = items.size

    val kind: MediaKind
        get() =
            when {
                items.any { it.isPicture() } && items.any { it.isVideoFile() } -> MediaKind.MIXED
                items.any { it.isPicture() } -> MediaKind.PICTURE
                items.any { it.isVideoFile() } -> MediaKind.VIDEO
                else -> MediaKind.AUDIO
            }
}

/**
 * Rows of one X post share the post URL, so the normalized `/status/<id>` fragment is the group
 * key; `normalizeUrl` would collapse unrelated YouTube watch links into one key, so any other
 * link groups by its exact URL.
 */
private fun DownloadedVideoInfo.groupKey(): String {
    val normalized = DatabaseUtil.normalizeUrl(videoUrl)
    return if (normalized.contains("/status/")) "x:$normalized" else "url:${videoUrl.trim()}"
}

fun groupMedia(list: List<DownloadedVideoInfo>): List<MediaGroup> {
    val grouped = LinkedHashMap<String, MutableList<DownloadedVideoInfo>>()
    list.forEach { info -> grouped.getOrPut(info.groupKey()) { mutableListOf() }.add(info) }
    return grouped.map { (key, rows) -> MediaGroup(key, rows.sortedBy { it.id }) }
}
