package com.junkfood.seal.database.objects

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity
@Serializable
data class DownloadedVideoInfo(
    @PrimaryKey(autoGenerate = true) val id: Int,
    val videoTitle: String,
    val videoAuthor: String,
    val videoUrl: String,
    val thumbnailUrl: String,
    val videoPath: String,
    @ColumnInfo(defaultValue = "Unknown") val extractor: String = "Unknown",
    // Full post text from yt-dlp's description; the title is truncated by the extractor.
    @ColumnInfo(defaultValue = "") val videoDescription: String = "",
) {
    @Ignore
    constructor() :
        this(
            id = 0,
            videoTitle = "Video",
            videoAuthor = "Author",
            videoUrl = "Url",
            thumbnailUrl = "Thumbnail",
            videoPath = "Path",
            extractor = "Unknown",
            videoDescription = "",
        )

    /**
     * What a reader recognises the post by. For X the title is the tweet text truncated by the
     * extractor, so the full text wins; elsewhere `description` is a long blurb and the title is
     * the thing to show.
     */
    val displayTitle: String
        get() =
            if (extractor == TWITTER_EXTRACTOR && videoDescription.isNotBlank()) videoDescription
            else videoTitle

    /** Rows created by the X picture download, as opposed to a video or an audio track. */
    fun isPicture(): Boolean =
        videoPath.endsWith(".jpg", ignoreCase = true) ||
            videoPath.endsWith(".png", ignoreCase = true) ||
            videoPath.endsWith(".webp", ignoreCase = true)

    companion object {
        const val TWITTER_EXTRACTOR = "Twitter"
    }
}
