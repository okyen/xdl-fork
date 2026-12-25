package com.junkfood.seal.util

import android.util.Log
import com.junkfood.seal.App
import com.junkfood.seal.util.FileUtil.getCookiesFile
import com.junkfood.seal.util.PreferenceUtil.getString
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Reads the media list of one X post straight from the GraphQL endpoint the bundled yt-dlp already
 * calls for videos.
 *
 * yt-dlp cannot be asked for the photos: `twitter.py` drops every `type == "photo"` entry while
 * building its video list, and this engine build has no image downloader to route them to even if
 * it kept them. The response itself does contain them, which is why one request of our own is the
 * shortest way to get at them.
 */
object TwitterImageFetcher {

    private const val TAG = "TwitterImageFetcher"

    /**
     * X rotates this hash on a schedule -- gallery-dl tracks a different value for the same
     * operation -- so it is overridable from the troubleshooting page rather than being a release
     * blocker every time it changes.
     */
    private const val DEFAULT_GRAPHQL_HASH = "2ICDjqPd81tulZcYrtpTuQ"

    private const val GRAPHQL_BASE = "https://x.com/i/api/graphql/"

    /** Bearer of X's own web client: it ships inside the public site bundle and is not a credential. */
    private const val WEB_BEARER =
        "AAAAAAAAAAAAAAAAAAAAANRILgAAAAAAnNwIzUejRCOuH5E6I8xnZz4puTs%3D1Zv7ttfk8LF81IUq16cHjhLTvJu4FA33AGWWjCpTnA"

    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Safari/537.36"

    /** Kept byte-for-byte in the order yt-dlp sends them; the persisted query is keyed on this. */
    private const val FEATURES =
        """{"creator_subscriptions_tweet_preview_api_enabled":true,"tweetypie_unmention_optimization_enabled":true,"responsive_web_edit_tweet_api_enabled":true,"graphql_is_translatable_rweb_tweet_is_translatable_enabled":true,"view_counts_everywhere_api_enabled":true,"longform_notetweets_consumption_enabled":true,"responsive_web_twitter_article_tweet_consumption_enabled":false,"tweet_awards_web_tipping_enabled":false,"freedom_of_speech_not_reach_fetch_enabled":true,"standardized_nudges_misinfo":true,"tweet_with_visibility_results_prefer_gql_limited_actions_policy_enabled":true,"longform_notetweets_rich_text_read_enabled":true,"longform_notetweets_inline_media_enabled":true,"responsive_web_graphql_exclude_directive_enabled":true,"verified_phone_label_enabled":false,"responsive_web_media_download_video_enabled":false,"responsive_web_graphql_skip_user_profile_image_extensions_enabled":false,"responsive_web_graphql_timeline_navigation_enabled":true,"responsive_web_enhance_cards_enabled":false}"""

    private val json = Json { ignoreUnknownKeys = true }

    data class Photo(val url: String, val width: Int, val height: Int)

    fun tweetIdFromUrl(url: String): String? =
        Regex("(?:/status/|/i/status/|/statuses/)(\\d+)").find(url)?.groupValues?.get(1)

    fun fetchPhotos(tweetId: String, useCookies: Boolean = true): Result<List<Photo>> =
        runCatching {
            val ctx = App.context
            val cookies =
                if (useCookies) readXCookies(ctx.getCookiesFile()) else emptyMap()
            val variables =
                """{"tweetId":"$tweetId","withCommunity":false,"includePromotedContent":false,"withVoice":false}"""
            val url =
                (GRAPHQL_BASE + graphqlHash() + "/TweetResultByRestId")
                    .toHttpUrl()
                    .newBuilder()
                    .addQueryParameter("variables", variables)
                    .addQueryParameter("features", FEATURES)
                    .addQueryParameter("fieldToggles", """{"withArticleRichContentState":false}""")
                    .build()

            val builder =
                Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $WEB_BEARER")
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .header("x-twitter-active-user", "yes")
                    .header("x-twitter-client-language", "en")

            val authToken = cookies["auth_token"]
            val csrf = cookies["ct0"]
            if (authToken != null && csrf != null) {
                builder.header("Cookie", "auth_token=$authToken; ct0=$csrf")
                builder.header("x-csrf-token", csrf)
                builder.header("x-twitter-auth-type", "OAuth2Session")
            } else {
                // Without a session the endpoint only answers for public posts, and only with a
                // guest token. Reported back rather than guessed at, since it decides whether the
                // shipped feature needs cookies at all.
                builder.header("x-guest-token", guestToken())
            }

            val (code, body) =
                client().newCall(builder.build()).execute().use { response ->
                    response.code to response.body?.string().orEmpty()
                }
            Log.i(TAG, "graphql TweetResultByRestId -> HTTP $code, ${body.length} B")
            if (code !in 200..299) error("HTTP $code")

            val result =
                json.decodeFromString<GraphQLResponse>(body).data?.tweetResult?.result
                    ?: error("empty data")
            if (result.typename == "TweetUnavailable") {
                error("TweetUnavailable (${result.reason ?: "no reason"})")
            }
            // A tombstone or an otherwise unavailable tweet carries no `legacy` at all. Treating
            // that as "zero photos" would tell the user the post has no images.
            val legacy =
                result.legacy ?: error("no tweet body (typename=${result.typename ?: "unknown"})")
            val media = legacy.extendedEntities?.media ?: legacy.entities?.media.orEmpty()
            media.filter { it.type == "photo" && !it.mediaUrlHttps.isNullOrEmpty() }
                .map {
                    Photo(
                        url = asOriginalSize(it.mediaUrlHttps!!),
                        width = it.originalInfo?.width ?: 0,
                        height = it.originalInfo?.height ?: 0,
                    )
                }
        }

    /** `media_url_https` points at the `small` variant; the name parameter is what picks the size. */
    private fun asOriginalSize(mediaUrlHttps: String): String =
        mediaUrlHttps + (if (mediaUrlHttps.contains('?')) "&" else "?") + "format=jpg&name=orig"

    private fun graphqlHash(): String =
        TWITTER_GRAPHQL_HASH.getString(DEFAULT_GRAPHQL_HASH).takeIf { it.isNotBlank() }
            ?: DEFAULT_GRAPHQL_HASH

    private fun client(): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .apply { UpdateUtil.proxyConfig()?.let { proxy(it) } }
            .build()

    /** Netscape `cookies.txt` as written by the in-app login page. */
    private fun readXCookies(file: File): Map<String, String> =
        runCatching {
            if (!file.isFile) return@runCatching emptyMap()
            file.readLines()
                .filterNot { it.startsWith("#") || it.isBlank() }
                .map { it.split("\t") }
                .filter { it.size >= 7 && (it[0].contains("x.com") || it[0].contains("twitter.com")) }
                .associate { it[5] to it[6] }
        }.getOrDefault(emptyMap())

    private fun guestToken(): String =
        client()
            .newCall(
                Request.Builder()
                    .url("https://api.x.com/1.1/guest/activate.json")
                    .post(ByteArray(0).toRequestBody(null))
                    .header("Authorization", "Bearer $WEB_BEARER")
                    .header("User-Agent", USER_AGENT)
                    .build()
            )
            .execute()
            .use { response ->
                val body = response.body?.string().orEmpty()
                if (response.code !in 200..299) error("guest activate HTTP ${response.code}")
                json.decodeFromString<GuestResponse>(body).guestToken
                    ?: error("guest activate returned no token")
            }

    @Serializable
    private data class GuestResponse(@SerialName("guest_token") val guestToken: String? = null)

    @Serializable
    private data class GraphQLResponse(val data: GraphQLData? = null)

    @Serializable
    private data class GraphQLData(val tweetResult: GraphQLNode? = null)

    @Serializable
    private data class GraphQLNode(val result: GraphQLResult? = null)

    @Serializable
    private data class GraphQLResult(
        @SerialName("__typename") val typename: String? = null,
        val reason: String? = null,
        val legacy: GraphQLLegacy? = null,
    )

    @Serializable
    private data class GraphQLLegacy(
        @SerialName("extended_entities") val extendedEntities: GraphQLMediaList? = null,
        val entities: GraphQLMediaList? = null,
    )

    @Serializable
    private data class GraphQLMediaList(val media: List<GraphQLMedia> = emptyList())

    @Serializable
    private data class GraphQLMedia(
        val type: String? = null,
        @SerialName("media_url_https") val mediaUrlHttps: String? = null,
        @SerialName("original_info") val originalInfo: GraphQLOriginalInfo? = null,
    )

    @Serializable
    private data class GraphQLOriginalInfo(val width: Int = 0, val height: Int = 0)
}
