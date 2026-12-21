package dev.jeffstahlnecker.launcher.data.agent

import android.content.Context
import dev.jeffstahlnecker.launcher.data.prefs.SecretStore
import dev.jeffstahlnecker.launcher.domain.agent.AgentIslandEngine
import dev.jeffstahlnecker.launcher.domain.model.AgentIslandConfig
import dev.jeffstahlnecker.launcher.domain.model.AgentSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * HTTP client for the unified self-hosted Agent Island hook relay (Antigravity + Claude Code).
 * Uses Bearer token exclusively from Android Keystore-backed SecretStore and keeps an offline cache.
 */
class AgentRelayRepository(
    private val context: Context,
    private val secretStore: SecretStore
) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val cacheFile: File
        get() = File(context.filesDir, "agent_island_cache.json")

    suspend fun loadCached(): List<AgentSession> = withContext(Dispatchers.IO) {
        if (!cacheFile.exists()) return@withContext emptyList()
        runCatching {
            json.decodeFromString<List<AgentSession>>(cacheFile.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }

    suspend fun fetchSessions(config: AgentIslandConfig): Result<List<AgentSession>> = withContext(Dispatchers.IO) {
        val rawUrl = config.relayUrl.trim()
        if (rawUrl.isBlank()) {
            return@withContext Result.success(emptyList())
        }
        runCatching {
            val endpoint = stateEndpoint(rawUrl)
            val connection = openConnection(endpoint, method = "GET", config = config)
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    error("Relay returned HTTP $code")
                }
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val parsed = AgentIslandEngine.parseRelayPayload(body)
                saveCache(parsed)
                parsed
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun sendDecision(
        config: AgentIslandConfig,
        sessionId: String,
        decision: String,
        text: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val base = baseUrl(config.relayUrl) ?: return@withContext Result.failure(
            IllegalStateException("No relay URL configured")
        )
        val encodedId = URLEncoder.encode(sessionId, Charsets.UTF_8.name())
        val payload = buildJsonObject {
            put("decision", decision)
            if (!text.isNullOrBlank()) put("text", text)
        }.toString()
        postJson("$base/api/agent-island/sessions/$encodedId/decision", payload, config)
    }

    suspend fun dismissRemote(
        config: AgentIslandConfig,
        sessionId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val base = baseUrl(config.relayUrl) ?: return@withContext Result.success(Unit)
        val encodedId = URLEncoder.encode(sessionId, Charsets.UTF_8.name())
        postJson("$base/api/agent-island/sessions/$encodedId/dismiss", "{}", config)
    }

    private fun postJson(endpoint: String, body: String, config: AgentIslandConfig): Result<Unit> = runCatching {
        val connection = openConnection(endpoint, method = "POST", config = config).apply {
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            connection.outputStream.use { out ->
                out.write(body.toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                error("Relay action failed (HTTP $code)")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(endpoint: String, method: String, config: AgentIslandConfig): HttpURLConnection {
        val url = URL(endpoint)
        return (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 8_000
            requestMethod = method
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            if (config.useRelayBearerAuth) {
                val token = secretStore.getAgentRelaySecret()
                if (token.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
            }
        }
    }

    private fun stateEndpoint(rawUrl: String): String {
        val normalized = normalizeUrl(rawUrl)
        return if (normalized.endsWith("/state") || normalized.endsWith(".json")) {
            normalized
        } else {
            "${normalized.trimEnd('/')}/api/agent-island/state"
        }
    }

    private fun baseUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        val normalized = normalizeUrl(trimmed).trimEnd('/')
        return normalized
            .removeSuffix("/api/agent-island/state")
            .removeSuffix("/state")
            .trimEnd('/')
    }

    private fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private fun saveCache(sessions: List<AgentSession>) {
        runCatching {
            cacheFile.writeText(json.encodeToString(sessions), Charsets.UTF_8)
        }
    }
}
