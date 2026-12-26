package com.junkfood.seal.download

import androidx.annotation.CheckResult
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.util.DownloadUtil.DownloadPreferences
import com.junkfood.seal.util.Format
import com.junkfood.seal.util.PlaylistResult
import com.junkfood.seal.util.TwitterImageFetcher
import com.junkfood.seal.util.VideoClip
import com.junkfood.seal.util.VideoInfo
import kotlin.math.roundToInt

object TaskFactory {
    /**
     * @return A [TaskWithState] with extra configurations made by user in the custom format
     *   selection page
     */
    @CheckResult
    fun createWithConfigurations(
        videoInfo: VideoInfo,
        formatList: List<Format>,
        videoClips: List<VideoClip>,
        splitByChapter: Boolean,
        newTitle: String,
        selectedSubtitles: List<String>,
        selectedAutoCaptions: List<String>,
        playlistItem: Int = 0,
    ): TaskWithState {
        val fileSize =
            formatList.fold(.0) { acc, format ->
                acc + (format.fileSize ?: format.fileSizeApprox ?: .0)
            }

        val info =
            videoInfo
                .run { if (fileSize != .0) copy(fileSize = fileSize) else this }
                .run { if (newTitle.isNotEmpty()) copy(title = newTitle) else this }

        val audioOnlyFormats = formatList.filter { it.isAudioOnly() }
        val videoFormats = formatList.filter { it.containsVideo() }
        val audioOnly = audioOnlyFormats.isNotEmpty() && videoFormats.isEmpty()
        val mergeAudioStream = audioOnlyFormats.size > 1
        val formatId = formatList.joinToString(separator = "+") { it.formatId.toString() }

        val subtitleLanguage =
            (selectedSubtitles + selectedAutoCaptions).joinToString(separator = ",")

        val preferences =
            DownloadPreferences.createFromPreferences()
                .run {
                    copy(
                        formatIdString = formatId,
                        videoClips = videoClips,
                        splitByChapter = splitByChapter,
                        newTitle = newTitle,
                        mergeAudioStream = mergeAudioStream,
                        extractAudio = extractAudio || audioOnly,
                    )
                }
                .run {
                    if (subtitleLanguage.isNotEmpty()) {
                        copy(
                            downloadSubtitle = true,
                            autoSubtitle = selectedAutoCaptions.isNotEmpty(),
                            subtitleLanguage = subtitleLanguage,
                        )
                    } else {
                        this
                    }
                }

        val task =
            Task(
                url = info.originalUrl.toString(),
                preferences = preferences,
                type =
                    if (playlistItem > 0) Task.TypeInfo.XItem(index = playlistItem)
                    else Task.TypeInfo.URL,
            )
        val state =
            Task.State(
                downloadState = ReadyWithInfo,
                videoInfo = info,
                viewState =
                    Task.ViewState.fromVideoInfo(info = info)
                        .copy(videoFormats = videoFormats, audioOnlyFormats = audioOnlyFormats),
            )

        return TaskWithState(task, state)
    }

    /** @return List of [TaskWithState]s created from playlist items */
    @CheckResult
    fun createWithPlaylistResult(
        playlistUrl: String,
        indexList: List<Int>,
        playlistResult: PlaylistResult,
        preferences: DownloadPreferences,
    ): List<TaskWithState> {
        checkNotNull(playlistResult.entries)
        val indexEntryMap = indexList.associateWith { index -> playlistResult.entries[index - 1] }

        val taskList =
            indexEntryMap.map { (index, entry) ->
                val viewState =
                    Task.ViewState(
                        url = entry.url ?: "",
                        title = entry.title ?: "${playlistResult.title} - $index",
                        duration = entry.duration?.roundToInt() ?: 0,
                        uploader = entry.uploader ?: entry.channel ?: playlistResult.channel ?: "",
                        thumbnailUrl = (entry.thumbnails?.lastOrNull()?.url) ?: "",
                    )
                val task = Task(url = playlistUrl, preferences = preferences, type = Task.TypeInfo.Playlist(index))
                val state =
                    Task.State(downloadState = Idle, videoInfo = null, viewState = viewState)
                TaskWithState(task, state)
            }

        return taskList
    }

    /**
     * @return One task per selected photo of an X post. Photos never reach the engine, so each task
     *   carries its own direct URL and a synthetic [VideoInfo] that keeps the shared history
     *   insertion path working.
     */
    @CheckResult
    fun createWithPhotos(
        videoInfo: VideoInfo,
        tweetId: String,
        photos: List<TwitterImageFetcher.Photo>,
        selected: List<Int>,
    ): List<TaskWithState> {
        val preferences = DownloadPreferences.createFromPreferences()
        val webpageUrl = videoInfo.webpageUrl ?: videoInfo.originalUrl.orEmpty()
        return selected.map { index ->
            val photo = photos[index]
            val info =
                videoInfo.copy(
                    extractorKey = DownloadedVideoInfo.TWITTER_EXTRACTOR,
                    thumbnail = photo.url,
                    duration = null,
                    formats = emptyList(),
                )
            val task =
                Task(
                    url = webpageUrl,
                    preferences = preferences,
                    type =
                        Task.TypeInfo.Photo(
                            tweetId = tweetId,
                            index = index,
                            total = photos.size,
                            photoUrl = photo.url,
                        ),
                )
            TaskWithState(
                task,
                Task.State(
                    downloadState = ReadyWithInfo,
                    videoInfo = info,
                    viewState = Task.ViewState.fromVideoInfo(info),
                ),
            )
        }
    }

    data class TaskWithState(val task: Task, val state: Task.State)
}
