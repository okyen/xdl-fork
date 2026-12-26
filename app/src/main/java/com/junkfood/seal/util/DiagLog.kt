package com.junkfood.seal.util

import com.junkfood.seal.App
import com.junkfood.seal.BuildConfig
import com.junkfood.seal.util.FileUtil.getCookiesFile
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getLong
import com.junkfood.seal.util.PreferenceUtil.getString
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local-only diagnostics: a rolling plaintext journal of yt-dlp invocations plus a report
 * builder and a staged self test. Deliberately unencrypted and never uploaded - the whole
 * point is that the owner can paste it into a chat and have it be readable.
 */
object DiagLog {

    private const val MAX_LINES = 200
    private val stamp = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)

    private val dir: File get() = File(App.context.filesDir, "logs")
    private val journal: File get() = File(dir, "diag.txt")

    internal fun redact(text: String): String =
        text
            .replace(Regex("--cookies(?![\\w-])(?:[= ][^\\s\"]+)?"), "--cookies <file>")
            .replace(Regex("(auth_token|ct0|_twitter_sess|guest_id)=([^&;\\s\"=]{4,})"), "$1=<redacted>")
            .replace(Regex("(?i)user-agent:?\\s*[^\\n;\"]{6,}"), "user-agent=<set>")
            // A clipboard URL is logged verbatim on every fetch, and links pasted from other apps
            // carry their credential in the query -- an airport subscription link is
            // `/client/subscribe?token=<key>`. The video id lives in the path, so dropping the
            // query costs nothing diagnostically while keeping this file safe to paste.
            .replace(Regex("(https?://[^\\s\"']+?)\\?[^\\s\"']*"), "$1?<query>")
            // yt-dlp also quotes the target without its scheme and host -- `ERROR: [generic]
            // subscribe?token=<key>` -- so a URL-shaped pattern alone misses it. Match the
            // credential-looking parameter itself instead.
            .replace(
                Regex("(?i)\\b(token|api_key|apikey|access_token|secret|password|passwd|signature|sig|key)=([^&;\\s\"']{4,})"),
                "$1=<redacted>",
            )

    fun record(kind: String, detail: String) {
        runCatching {
            dir.mkdirs()
            if (journal.length() > 256_000) {
                val kept = journal.readLines().takeLast(MAX_LINES / 2)
                journal.writeText(kept.joinToString("\n") + "\n")
            }
            journal.appendText("${stamp.format(Date())} [$kind] ${redact(detail)}\n")
        }
    }

    fun tail(lines: Int = 25): List<String> =
        runCatching { journal.readLines().takeLast(lines) }.getOrDefault(emptyList())

    fun clear() {
        runCatching { journal.delete() }
    }

    private fun md5Prefix(file: File): String =
        runCatching {
            MessageDigest.getInstance("MD5").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
                .take(8)
        }.getOrDefault("?")

    private fun cookieSummary(file: File = DownloadUtil.getImportedCookiesFile(App.context)): String {
        if (!file.isFile) return "no file"
        val rows = runCatching {
            file.readLines().filter { !it.startsWith("#") && it.split("\t").size >= 7 }
        }.getOrDefault(emptyList())
        val domains = rows.mapNotNull { it.split("\t").getOrNull(0) }.distinct()
        val names = rows.mapNotNull { it.split("\t").getOrNull(5) }.distinct()
        val hasAuth = names.contains("auth_token")
        return "${rows.size} rows, domains=${domains.joinToString("|")}, keys=${names.joinToString(",")}, hasAuthCookie=$hasAuth"
    }

    /**
     * `version()` only reads the preference the self-updater writes, so a bundled engine
     * reports nothing until we actually ask it.
     */
    private fun probeEngineVersion(): String? =
        runCatching {
            YoutubeDL.getInstance()
                .execute(
                    YoutubeDLRequest("https://example.com").apply { addOption("--version") },
                    "diag-ver",
                )
                .out.trim()
                .lines()
                .firstOrNull()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.also { with(PreferenceUtil) { YT_DLP_VERSION.updateString(it) } }
        }.getOrNull()

    fun report(): String {
        val ctx = App.context
        val engine = File(ctx.noBackupFilesDir, "youtubedl-android/yt-dlp/yt-dlp")
        val cookiesFile = ctx.getCookiesFile()
        val liveVersion = probeEngineVersion()
        val cachedVersion = runCatching { YoutubeDL.getInstance().version(ctx) }.getOrNull()
        val version = liveVersion ?: cachedVersion
        val dlDir = VIDEO_DIRECTORY.getString("")
        return buildString {
            appendLine("== build")
            appendLine("  version   : ${App.packageInfo.versionName} (${App.packageInfo.versionCode})")
            appendLine("  commit    : ${BuildConfig.GIT_SHA}${if (BuildConfig.GIT_DIRTY) " (dirty)" else ""}")
            appendLine("  abi       : ${BuildConfig.ABI_LIST}")
            appendLine("  android   : ${android.os.Build.VERSION.RELEASE} (sdk ${android.os.Build.VERSION.SDK_INT})")
            appendLine("  device    : ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
            appendLine("== engine")
            appendLine("  version   : ${version ?: "unknown"}")
            if (liveVersion != null && cachedVersion != null && cachedVersion != liveVersion) {
                appendLine(
                    "  cached    : $cachedVersion <- MISMATCH, live binary reports $liveVersion"
                )
            }
            appendLine("  file      : ${if (engine.isFile) engine.length() else "missing"} bytes, md5=${if (engine.isFile) md5Prefix(engine) else "-"}")
            appendLine("  abi       : ${abiProbe()}")
            appendLine("  autoUpdate: ${YT_DLP_AUTO_UPDATE.getBoolean()}")
            appendLine("  lastUpdate: ${YT_DLP_UPDATE_TIME.getLong()}")
            appendLine("== session")
            appendLine("  cookiesPref: ${COOKIES.getBoolean()}")
            appendLine("  imported   : ${if (DownloadUtil.getImportedCookiesFile(ctx).isFile) DownloadUtil.getImportedCookiesFile(ctx).length().toString() + " B" else "absent"}")
            appendLine("  contents   : ${cookieSummary()}")
            appendLine("  materialized: ${if (cookiesFile.isFile) cookiesFile.length().toString() + " B" else "absent"}")
            appendLine("  materializedKeys: ${cookieSummary(cookiesFile)}")
            appendLine("  userAgent  : ${if (USER_AGENT.getBoolean()) USER_AGENT_STRING.getString("").take(40) else "off"}")
            appendLine("  proxy      : ${PROXY.getBoolean()} ${PROXY_URL.getString("").isNotEmpty()}")
            appendLine("  forceIPv4  : ${FORCE_IPV4.getBoolean()}")
            appendLine("  clipboard  : ${CLIPBOARD_MONITOR.getBoolean()}")
            appendLine("  sorting    : ${FORMAT_SORTING.getBoolean()} / ${SORTING_FIELDS.getString("")}")
            appendLine("== storage")
            appendLine("  dir       : ${if (dlDir.isEmpty()) "(default)" else dlDir}")
            val free = runCatching {
                val probe =
                    dlDir.ifEmpty { ctx.getExternalFilesDir(null)?.absolutePath ?: ctx.filesDir.absolutePath }
                val parent = File(probe).parent ?: probe
                val fs = android.os.StatFs(parent)
                fs.availableBlocksLong * fs.blockSizeLong / 1048576
            }.getOrDefault(-1L)
            appendLine("  free      : $free MiB")
            appendLine("== last ${tail(15).size} journal lines")
            tail(15).forEach { appendLine("  $it") }
        }
    }

    private fun Throwable.detail(): String =
        generateSequence<Throwable>(this) { it.cause }
            .joinToString(" <- ") { "${it.javaClass.simpleName}: ${it.message}" }
            .take(400)

    private fun abiProbe(): String {
        val device = android.os.Build.SUPPORTED_ABIS?.firstOrNull() ?: "?"
        val nativeDir = App.context.applicationInfo.nativeLibraryDir ?: ""
        val extracted = nativeDir.substringAfterLast('/')
        val hasPy = runCatching { File(nativeDir, "libpython.so").isFile }.getOrDefault(false)
        return "device=$device app=$extracted libpython=$hasPy" +
            if (device != extracted && device.startsWith("x86")) " <- ABI mismatch, needs translation" else ""
    }

    data class Stage(val name: String, val ok: Boolean, val detail: String)

    suspend fun selfTest(url: String?): List<Stage> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val ctx = App.context
        val out = mutableListOf<Stage>()

        val cached = runCatching { YoutubeDL.getInstance().version(ctx) }.getOrNull()
        val probe =
            runCatching {
                YoutubeDL.getInstance()
                    .execute(YoutubeDLRequest("https://example.com").apply { addOption("--version") }, "diag-probe")
                    .out
                    .trim()
            }
        out +=
            Stage(
                "engine executes",
                probe.isSuccess,
                probe.fold({ "ran ok: ${it.take(40)} | ${abiProbe()}" }, { "fail: ${it.detail()} | ${abiProbe()}" }),
            )

        val net =
            runCatching {
                val conn = java.net.URL("https://x.com/robots.txt").openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 12_000
                conn.readTimeout = 12_000
                conn.responseCode.also { conn.disconnect() }
            }
        out += Stage(
            "x.com reachable",
            net.isSuccess && net.getOrDefault(0) in 200..499,
            net.fold({ "HTTP $it" }, { "fail: ${it.javaClass.simpleName}: ${it.message?.take(60)}" }),
        )

        val imported = DownloadUtil.getImportedCookiesFile(ctx)
        val materialized = ctx.getCookiesFile()
        out += Stage(
            "cookies loaded",
            COOKIES.getBoolean() && materialized.isFile,
            "pref=${COOKIES.getBoolean()} imported=${imported.isFile} cookies.txt=${materialized.length()}",
        )

        if (!url.isNullOrBlank()) {
            val res = runCatching { DownloadUtil.fetchVideoInfoFromUrl(url) }
            val inner = res.getOrNull()
            out += Stage(
                "parse $url",
                inner?.isSuccess == true,
                inner?.fold(
                    { "ok: ${it.title?.take(30)} / ${it.formats?.size ?: 0} formats" },
                    { "fail: ${it.detail()}" },
                ) ?: "fail: ${res.exceptionOrNull()?.detail()}",
            )

            // yt-dlp reports "No video could be found" for an image-only post even though the same
            // GraphQL response carries the photos, so this proves the picture path separately.
            val tweetId = TwitterImageFetcher.tweetIdFromUrl(url)
            if (tweetId != null) {
                val photos = TwitterImageFetcher.fetchPhotos(tweetId)
                out += Stage(
                    "x photos via graphql",
                    photos.isSuccess && photos.getOrThrow().isNotEmpty(),
                    photos.fold(
                        {
                            "ok: ${it.size} photo(s), first ${it.firstOrNull()?.width}x" +
                                "${it.firstOrNull()?.height} ${it.firstOrNull()?.url?.take(46)}"
                        },
                        { "fail: ${it.javaClass.simpleName}: ${it.message?.take(90)}" },
                    ),
                )
            }
        }
        out
    }
}
