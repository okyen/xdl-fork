package com.junkfood.seal.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import com.junkfood.seal.App
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.R
import com.junkfood.seal.util.FileUtil.getFileProvider
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateLong
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.regex.Pattern
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody

object UpdateUtil {

    private const val OWNER = "okyen"
    private const val REPO = "xdl-fork"
    // Fixed asset name: the release tag is read from the /releases/latest redirect, so no
    // api.github.com quota is spent and the download URL can be built without listing assets.
    private const val FORK_ASSET_NAME = "Seal-okyen-arm64-v8a.apk"
    private const val ARM64 = "arm64-v8a"
    private const val ARM32 = "armeabi-v7a"
    private const val X86 = "x86"
    private const val X64 = "x86_64"
    private const val TAG = "UpdateUtil"

    private val client: OkHttpClient
        get() = OkHttpClient.Builder().proxy(proxyConfig()).build()

    internal fun proxyConfig(): java.net.Proxy? {
        if (!PROXY.getBoolean()) return null
        return runCatching {
            val u = java.net.URI(PROXY_URL.getString(""))
            val port = if (u.port > 0) u.port else 8080
            val type =
                if (u.scheme?.startsWith("socks") == true) java.net.Proxy.Type.SOCKS
                else java.net.Proxy.Type.HTTP
            java.net.Proxy(type, java.net.InetSocketAddress(u.host, port))
        }.getOrNull()
    }

    private val probeClient: OkHttpClient
        get() =
            OkHttpClient.Builder()
                .followRedirects(false)
                .followSslRedirects(false)
                .proxy(proxyConfig())
                .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
                .build()
    private val requestForLatestRelease =
        Request.Builder()
            .url("https://api.github.com/repos/${OWNER}/${REPO}/releases/latest")
            .build()

    private val requestForReleases =
        Request.Builder().url("https://api.github.com/repos/${OWNER}/${REPO}/releases").build()

    private const val ytdlpNightlyBuildRelease =
        "https://api.github.com/repos/yt-dlp/yt-dlp-nightly-builds/releases/latest"

    private val jsonFormat = Json { ignoreUnknownKeys = true }

    private const val BUNDLED_YTDLP_ASSET = "ytdlp/yt-dlp"
    private const val YTDLP_DIR = "youtubedl-android/yt-dlp"

    /**
     * youtubedl-android 0.17.3 ships yt-dlp 2024.09.27 in res/raw, whose Twitter extractor
     * cannot read current X responses. Replace it with the asset bundled by this fork.
     */
    fun applyBundledYtDlp(context: Context): Boolean =
        runCatching {
            val dir = File(context.noBackupFilesDir, YTDLP_DIR)
            val target = File(dir, "yt-dlp")
            val bundled = context.assets.open(BUNDLED_YTDLP_ASSET).use { it.readBytes() }
            val bundledMd5 = md5(bundled.inputStream())
            // Rewriting the binary on every start used to undo a successful in-app engine
            // update: the downloaded build differed from the bundled one, so the next launch
            // silently replaced it. The bundled copy is therefore only pushed when this APK
            // ships a different binary than the one last applied.
            if (target.isFile && YT_DLP_BUNDLED_MD5.getString() == bundledMd5) {
                return@runCatching false
            }
            if (
                target.isFile && target.length() == bundled.size.toLong() &&
                md5(target.inputStream()) == bundledMd5
            ) {
                PreferenceUtil.encodeString(YT_DLP_BUNDLED_MD5, bundledMd5)
                return@runCatching false
            }
            dir.mkdirs()
            target.writeBytes(bundled)
            PreferenceUtil.encodeString(YT_DLP_BUNDLED_MD5, bundledMd5)
            // Whatever version was cached describes the binary that was just replaced.
            PreferenceUtil.encodeString(YT_DLP_VERSION, "")
            target.isFile
        }.getOrDefault(false)

    private fun md5(input: java.io.InputStream): String =
        input.use { stream ->
            val md = MessageDigest.getInstance("MD5")
            DigestInputStream(stream, md).use { it.readBytes() }
            md.digest().joinToString("") { "%02x".format(it) }
        }

    suspend fun updateYtDlp(): YoutubeDL.UpdateStatus? =
        withContext(Dispatchers.IO) {
            val channel =
                when (YT_DLP_UPDATE_CHANNEL.getInt()) {
                    YT_DLP_NIGHTLY -> YoutubeDL.UpdateChannel.NIGHTLY
                    else -> YoutubeDL.UpdateChannel.STABLE
                }

            YoutubeDL.getInstance()
                .updateYoutubeDL(appContext = context, updateChannel = channel)
                .also {
                    if (it == YoutubeDL.UpdateStatus.DONE) {
                        YoutubeDL.getInstance().version(context)?.let {
                            PreferenceUtil.encodeString(YT_DLP_VERSION, it)
                        }
                    }
                    val now = System.currentTimeMillis()
                    YT_DLP_UPDATE_TIME.updateLong(now)
                }
        }

    /**
     * Reads the newest release tag from the HTML redirect instead of the GitHub API:
     * api.github.com is rate limited to 60 unauthenticated requests per hour per egress IP,
     * which is what made the yt-dlp auto-update fail on shared connections.
     */
    private fun latestTag(): String? =
        runCatching {
            probeClient
                .newCall(
                    Request.Builder()
                        .url("https://github.com/$OWNER/$REPO/releases/latest")
                        .build(),
                )
                .execute()
                .use { response ->
                    val location = response.header("location") ?: return@use null
                    val idx = location.indexOf("/tag/")
                    if (idx < 0) null else location.substring(idx + 5).trim('/', ' ')
                }
        }.getOrNull()

    fun checkForUpdate(context: Context = App.context): Release? {
        val tag = latestTag() ?: return null
        val latestVersion = tag.toVersion()
        return if (context.getCurrentVersion() < latestVersion) {
            Release(name = tag, tagName = tag, body = "点击更新以安装 $tag")
        } else {
            null
        }
    }

    private fun Context.getCurrentVersion(): Version =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager
                .getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
                .versionName
                .toVersion()
        } else {
            packageManager.getPackageInfo(packageName, 0).versionName.toVersion()
        }

    private fun Context.getLatestApk() = File(getExternalFilesDir("apk"), "latest.apk")

    fun installLatestApk(context: Context = App.context) =
        context.run {
            kotlin
                .runCatching {
                    val contentUri =
                        FileProvider.getUriForFile(this, getFileProvider(), getLatestApk())
                    val intent =
                        Intent(Intent.ACTION_VIEW).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            setDataAndType(contentUri, "application/vnd.android.package-archive")
                        }
                    startActivity(intent)
                }
                .onFailure { throwable: Throwable ->
                    throwable.printStackTrace()
                    ToastUtil.makeToast(R.string.app_update_failed)
                }
        }

    suspend fun deleteOutdatedApk(context: Context = App.context) =
        context.runCatching {
            val apkFile = getLatestApk()
            if (apkFile.exists()) {
                val apkVersion =
                    context.packageManager
                        .getPackageArchiveInfo(apkFile.absolutePath, 0)
                        ?.versionName
                        .toVersion()
                if (apkVersion <= context.getCurrentVersion()) {
                    apkFile.delete()
                }
            }
        }

    private val downloadInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    suspend fun downloadApk(
        context: Context = App.context,
        release: Release,
    ): Flow<DownloadStatus> =
        withContext(Dispatchers.IO) {
            val apkVersion =
                context.packageManager
                    .getPackageArchiveInfo(context.getLatestApk().absolutePath, 0)
                    ?.versionName
                    .toVersion()

            Log.d(TAG, apkVersion.toString())

            if (apkVersion >= release.name.toVersion()) {
                return@withContext flow<DownloadStatus> {
                    emit(DownloadStatus.Finished(context.getLatestApk()))
                }
            }

            val tag = (release.tagName ?: release.name)?.trim().orEmpty()
            if (tag.isEmpty()) return@withContext emptyFlow()
            val targetUrl =
                "https://github.com/$OWNER/$REPO/releases/download/$tag/$FORK_ASSET_NAME"
            // The request is issued when the flow is collected rather than when it is built, so the
            // lock below covers the whole fetch. Every caller writes the same latest.apk and every
            // Finished emission fires an install intent, so a second tap used to mean a second full
            // download of the same 46 MB and a second installer stacked on the first.
            flow {
                if (!downloadInFlight.compareAndSet(false, true)) {
                    Log.d(TAG, "update download already in flight, ignoring this one")
                    DiagLog.record("ota", "duplicate update download ignored")
                    return@flow
                }
                try {
                    val request = Request.Builder().url(targetUrl).build()
                    val response = client.newCall(request).execute()
                    val responseBody = response.body
                    emitAll(responseBody.downloadFileWithProgress(context.getLatestApk()))
                } finally {
                    downloadInFlight.set(false)
                }
            }
        }

    private fun ResponseBody.downloadFileWithProgress(saveFile: File): Flow<DownloadStatus> =
        flow {
                emit(DownloadStatus.Progress(0))

                var deleteFile = true

                try {
                    byteStream().use { inputStream ->
                        saveFile.outputStream().use { outputStream ->
                            val totalBytes = contentLength()
                            val data = ByteArray(8_192)
                            var progressBytes = 0L

                            while (true) {
                                val bytes = inputStream.read(data)

                                if (bytes == -1) {
                                    break
                                }

                                outputStream.channel
                                outputStream.write(data, 0, bytes)
                                progressBytes += bytes
                                emit(
                                    DownloadStatus.Progress(
                                        percent = ((progressBytes * 100) / totalBytes).toInt()
                                    )
                                )
                            }

                            when {
                                progressBytes < totalBytes -> throw Exception("missing bytes")
                                progressBytes > totalBytes -> throw Exception("too many bytes")
                                else -> deleteFile = false
                            }
                        }
                    }

                    emit(DownloadStatus.Finished(saveFile))
                } finally {
                    if (deleteFile) {
                        saveFile.delete()
                    }
                }
            }
            .flowOn(Dispatchers.IO)
            .distinctUntilChanged()

    @Serializable
    data class Release(
        @SerialName("html_url") val htmlUrl: String? = null,
        @SerialName("tag_name") val tagName: String? = null,
        val name: String? = null,
        val draft: Boolean? = null,
        @SerialName("prerelease") val preRelease: Boolean? = null,
        @SerialName("created_at") val createdAt: String? = null,
        @SerialName("published_at") val publishedAt: String? = null,
        val assets: List<AssetsItem>? = null,
        val body: String? = null,
    )

    @Serializable
    data class AssetsItem(
        val name: String? = null,
        @SerialName("content_type") val contentType: String? = null,
        val size: Int? = null,
        @SerialName("download_count") val downloadCount: Int? = null,
        @SerialName("created_at") val createdAt: String? = null,
        @SerialName("updated_at") val updatedAt: String? = null,
        @SerialName("browser_download_url") val browserDownloadUrl: String? = null,
    )

    sealed class DownloadStatus {
        object NotYet : DownloadStatus()

        data class Progress(val percent: Int) : DownloadStatus()

        data class Finished(val file: File) : DownloadStatus()
    }

    private val pattern = Pattern.compile("""v?(\d+)\.(\d+)\.(\d+)(-(\w+)\.(\d+))?""")
    private val EMPTY_VERSION = Version.Stable()

    fun String?.toVersion(): Version =
        this?.run {
            val matcher = pattern.matcher(this)
            if (matcher.find()) {
                val major = matcher.group(1)?.toInt() ?: 0
                val minor = matcher.group(2)?.toInt() ?: 0
                val patch = matcher.group(3)?.toInt() ?: 0
                val buildNumber = matcher.group(6)?.toInt() ?: 0
                when (matcher.group(5)) {
                    "alpha" -> Version.Alpha(major, minor, patch, buildNumber)
                    "beta" -> Version.Beta(major, minor, patch, buildNumber)
                    "rc" -> Version.ReleaseCandidate(major, minor, patch, buildNumber)
                    else -> Version.Stable(major, minor, patch)
                }
            } else EMPTY_VERSION
        } ?: EMPTY_VERSION

    sealed class Version(val major: Int, val minor: Int, val patch: Int, val build: Int = 0) :
        Comparable<Version> {
        companion object {
            // private const val ABI = 1L
            private const val BUILD = 10L
            private const val VARIANT = 100L
            private const val PATCH = 10_000L
            private const val MINOR = 1_000_000L
            private const val MAJOR = 100_000_000L

            private const val STABLE = VARIANT * 4
            private const val ALPHA = VARIANT * 1
            private const val BETA = VARIANT * 2
            private const val RELEASE_CANDIDATE = VARIANT * 3
        }

        abstract fun toVersionName(): String

        abstract fun toNumber(): Long

        class Alpha(
            versionMajor: Int = 0,
            versionMinor: Int = 0,
            versionPatch: Int = 0,
            versionBuild: Int = 0,
        ) : Version(versionMajor, versionMinor, versionPatch, versionBuild) {
            override fun toVersionName(): String = "${major}.${minor}.${patch}-alpha.$build"

            override fun toNumber(): Long =
                major * MAJOR + minor * MINOR + patch * PATCH + build * BUILD + ALPHA
        }

        class Beta(versionMajor: Int, versionMinor: Int, versionPatch: Int, versionBuild: Int) :
            Version(versionMajor, versionMinor, versionPatch, versionBuild) {
            override fun toVersionName(): String = "${major}.${minor}.${patch}-beta.$build"

            override fun toNumber(): Long =
                major * MAJOR + minor * MINOR + patch * PATCH + build * BUILD + BETA
        }

        class ReleaseCandidate(
            versionMajor: Int,
            versionMinor: Int,
            versionPatch: Int,
            versionBuild: Int,
        ) : Version(versionMajor, versionMinor, versionPatch, versionBuild) {
            override fun toVersionName(): String = "${major}.${minor}.${patch}-rc.$build"

            override fun toNumber(): Long =
                major * MAJOR + minor * MINOR + patch * PATCH + build * BUILD + RELEASE_CANDIDATE
        }

        class Stable(versionMajor: Int = 0, versionMinor: Int = 0, versionPatch: Int = 0) :
            Version(versionMajor, versionMinor, versionPatch) {
            override fun toVersionName(): String = "${major}.${minor}.${patch}"

            override fun toNumber(): Long =
                major * MAJOR + minor * MINOR + patch * PATCH + build * BUILD + STABLE
            // Prioritize stable versions

        }

        override operator fun compareTo(other: Version): Int =
            this.toNumber().compareTo(other.toNumber())
    }
}
