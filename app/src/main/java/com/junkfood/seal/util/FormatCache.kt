package com.junkfood.seal.util

import com.junkfood.seal.App
import kotlinx.serialization.json.Json

/**
 * Keeps the last opened format list so a relaunch returns to it, like the reference app.
 * Cleared whenever the page is dismissed rather than when it is shown.
 */
object FormatCache {
    private const val FILE = "last_format.json"

    private val jsonFormat = Json { ignoreUnknownKeys = true }

    private fun file() = App.context.cacheDir.resolve(FILE)

    fun save(info: VideoInfo) {
        runCatching { file().writeText(jsonFormat.encodeToString(VideoInfo.serializer(), info)) }
    }

    fun load(): VideoInfo? =
        runCatching {
            val f = file()
            if (!f.isFile) null
            else jsonFormat.decodeFromString(VideoInfo.serializer(), f.readText())
        }.getOrNull()

    fun clear() {
        runCatching { file().delete() }
    }
}
