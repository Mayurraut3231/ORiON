package raut.mayur.orion.utils

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class OrionUserStats(
    val totalUsers: Long = 0L,
    val active24h: Long = 0L,
    val active7d: Long = 0L,
)

@Serializable
data class OrionRemoteConfig(
    val activeIcon: String = "CHRISTMAS",
)

@Serializable
private data class UpdateConfigRequest(
    val activeIcon: String,
)

@Serializable
private data class PingRequest(
    val deviceId: String,
    val appVersion: String,
    val platform: String,
)

object OrionStatsClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val client by lazy { HttpClient() }

    suspend fun pingActiveDevice(
        workerUrl: String,
        deviceId: String,
        appVersion: String,
        platform: String,
    ) {
        val baseUrl = workerUrl.trim().trimEnd('/')
        if (baseUrl.isBlank() || deviceId.isBlank()) return
        runCatching {
            client.post("$baseUrl/ping") {
                contentType(ContentType.Application.Json)
                setBody(
                    json.encodeToString(
                        PingRequest.serializer(),
                        PingRequest(
                            deviceId = deviceId,
                            appVersion = appVersion,
                            platform = platform,
                        ),
                    ),
                )
            }
        }
    }

    suspend fun fetchUserStats(
        workerUrl: String,
        adminSecret: String,
    ): Result<OrionUserStats> =
        runCatching {
            val baseUrl = workerUrl.trim().trimEnd('/')
            require(baseUrl.isNotBlank()) { "Worker URL is not configured" }
            require(adminSecret.isNotBlank()) { "Admin Secret is required" }
            val response =
                client.get("$baseUrl/stats") {
                    header(HttpHeaders.Authorization, "Bearer ${adminSecret.trim()}")
                }
            val body = response.bodyAsText()
            if (!response.status.isSuccess()) {
                error("HTTP ${response.status.value}: $body")
            }
            json.decodeFromString(OrionUserStats.serializer(), body)
        }

    suspend fun fetchRemoteConfig(workerUrl: String): Result<OrionRemoteConfig> =
        runCatching {
            val baseUrl = workerUrl.trim().trimEnd('/')
            require(baseUrl.isNotBlank()) { "Worker URL is not configured" }
            val response = client.get("$baseUrl/config")
            val body = response.bodyAsText()
            if (!response.status.isSuccess()) {
                error("HTTP ${response.status.value}: $body")
            }
            json.decodeFromString(OrionRemoteConfig.serializer(), body)
        }

    suspend fun updateRemoteAppIcon(
        workerUrl: String,
        adminSecret: String,
        activeIcon: String,
    ): Result<OrionRemoteConfig> =
        runCatching {
            val baseUrl = workerUrl.trim().trimEnd('/')
            require(baseUrl.isNotBlank()) { "Worker URL is not configured" }
            require(adminSecret.isNotBlank()) { "Admin Secret is required" }
            val response =
                client.post("$baseUrl/admin/config") {
                    header(HttpHeaders.Authorization, "Bearer ${adminSecret.trim()}")
                    contentType(ContentType.Application.Json)
                    setBody(
                        json.encodeToString(
                            UpdateConfigRequest.serializer(),
                            UpdateConfigRequest(activeIcon = activeIcon),
                        ),
                    )
                }
            val body = response.bodyAsText()
            if (!response.status.isSuccess()) {
                error("HTTP ${response.status.value}: $body")
            }
            json.decodeFromString(OrionRemoteConfig.serializer(), body)
        }
}
