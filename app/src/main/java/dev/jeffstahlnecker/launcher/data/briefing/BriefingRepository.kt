package dev.jeffstahlnecker.launcher.data.briefing

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import dev.jeffstahlnecker.launcher.data.prefs.SecretStore
import dev.jeffstahlnecker.launcher.domain.model.BriefingAuthType
import dev.jeffstahlnecker.launcher.domain.model.BriefingConfig
import dev.jeffstahlnecker.launcher.domain.model.BriefingSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class CachedBriefing(
    val content: String,
    val format: BriefingFormat,
    val sourceLabel: String,
    val updatedAtEpochMillis: Long
)

class BriefingRepository(
    private val context: Context,
    private val secretStore: SecretStore
) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val cacheFile: File
        get() = File(context.filesDir, "briefing_cache.json")

    suspend fun loadCached(): CachedBriefing? = withContext(Dispatchers.IO) {
        if (!cacheFile.exists()) return@withContext null
        runCatching {
            json.decodeFromString<CachedBriefing>(cacheFile.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    fun sampleBriefing(): CachedBriefing = CachedBriefing(
        content = SAMPLE_BRIEFING_MARKDOWN,
        format = BriefingFormat.MARKDOWN,
        sourceLabel = "Built-in preview (connect Claude + Miniflux in Settings)",
        updatedAtEpochMillis = System.currentTimeMillis()
    )

    suspend fun refresh(config: BriefingConfig): Result<CachedBriefing> = withContext(Dispatchers.IO) {
        when (config.sourceType) {
            BriefingSourceType.SAMPLE -> {
                Result.success(sampleBriefing())
            }

            BriefingSourceType.LIVE_WEB -> {
                resolveLiveWeb(config.url)
            }

            BriefingSourceType.URL -> {
                val rawUrl = config.url.trim()
                if (rawUrl.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("No briefing URL configured yet"))
                }
                if (BriefingUrlRouter.shouldUseLiveWebForUrl(rawUrl)) {
                    return@withContext resolveLiveWeb(rawUrl)
                }
                val result = fetchUrl(config, rawUrl)
                result.onSuccess { saveCache(it) }
                result
            }

            BriefingSourceType.LOCAL_FILE -> {
                val rawUri = config.localFileUri.trim()
                if (rawUri.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("No local briefing file selected yet"))
                }
                val result = readLocalFile(rawUri)
                result.onSuccess { saveCache(it) }
                result
            }
        }
    }

    private fun resolveLiveWeb(rawUrl: String): Result<CachedBriefing> {
        val normalized = BriefingUrlRouter.normalizeUrl(rawUrl)
        if (normalized.isBlank()) {
            return Result.failure(IllegalArgumentException("No briefing URL configured yet"))
        }
        val host = BriefingUrlRouter.extractHost(normalized)
        val cached = CachedBriefing(
            content = normalized,
            format = BriefingFormat.LIVE_URL,
            sourceLabel = host.ifBlank { normalized },
            updatedAtEpochMillis = System.currentTimeMillis()
        )
        saveCache(cached)
        return Result.success(cached)
    }

    private fun fetchUrl(config: BriefingConfig, rawUrl: String): Result<CachedBriefing> {
        return runCatching {
            val normalizedUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                rawUrl
            } else {
                "https://$rawUrl"
            }
            val url = URL(normalizedUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 12_000
                readTimeout = 12_000
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("Accept", "text/html, text/markdown, application/json, text/plain;q=0.9, */*;q=0.8")
            }

            try {
                val secret = secretStore.getBriefingSecret()
                when (config.authType) {
                    BriefingAuthType.BEARER -> if (secret.isNotBlank()) {
                        connection.setRequestProperty("Authorization", "Bearer $secret")
                    }

                    BriefingAuthType.BASIC -> if (config.basicUsername.isNotBlank() || secret.isNotBlank()) {
                        val credentials = "${config.basicUsername}:$secret"
                        val encoded = Base64.encodeToString(credentials.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                        connection.setRequestProperty("Authorization", "Basic $encoded")
                    }

                    BriefingAuthType.NONE -> Unit
                }

                val code = connection.responseCode
                if (code !in 200..299) {
                    error("Briefing fetch failed (HTTP $code)")
                }
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val contentType = connection.contentType
                val format = MarkdownParser.detectFormat(
                    raw = body,
                    contentType = contentType,
                    fileName = url.path
                )
                CachedBriefing(
                    content = body,
                    format = format,
                    sourceLabel = url.host ?: normalizedUrl,
                    updatedAtEpochMillis = System.currentTimeMillis()
                )
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun readLocalFile(rawUri: String): Result<CachedBriefing> {
        return runCatching {
            val uri = Uri.parse(rawUri)
            val displayName = resolveDisplayName(uri) ?: "Local file"
            val body = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Could not read selected file")
            val format = MarkdownParser.detectFormat(
                raw = body,
                contentType = context.contentResolver.getType(uri),
                fileName = displayName
            )
            CachedBriefing(
                content = body,
                format = format,
                sourceLabel = displayName,
                updatedAtEpochMillis = System.currentTimeMillis()
            )
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun saveCache(briefing: CachedBriefing) {
        runCatching {
            cacheFile.writeText(json.encodeToString(briefing), Charsets.UTF_8)
        }
    }

    companion object {
        private val SAMPLE_BRIEFING_MARKDOWN = """
            # Personal Briefing
            No Google Discover. No algorithmic feeds.

            ---

            ## Ready for Claude + Miniflux
            This left-swipe panel displays your own briefing artifact — either hosted on a private URL (Tailscale / LAN / HTTPS with optional Bearer or Basic auth) or synced as a local file on your S26 Ultra.

            - **Supported formats:** HTML (sandboxed WebView), Markdown (native Compose), or structured JSON.
            - **Offline-first:** The last fetched briefing is cached locally so swiping left stays instant.
            - **Links stay purposeful:** External links open directly in Brave.

            > Open **Settings → Personal Briefing** to point this screen at your Miniflux briefing URL or pick a local HTML / Markdown file.
        """.trimIndent()
    }
}
