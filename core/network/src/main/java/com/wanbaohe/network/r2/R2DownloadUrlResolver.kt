package com.wanbaohe.network.r2

import com.shifenmiao.network.NetworkBuilder
import com.shifenmiao.storage.RemoteConfigStorage
import com.shifenmiao.storage.TokenStorage
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

interface DownloadUrlResolver {
    fun isEnabledFor(url: String): Boolean
    suspend fun resolve(
        originalUrl: String,
        forceRefresh: Boolean = false,
        rejectedUrl: String? = null,
    ): String
}

@Singleton
class R2DownloadUrlResolver @Inject constructor() : DownloadUrlResolver {

    fun urlResolverFor(url: String): (suspend (String, Boolean, String?) -> String)? {
        if (!isEnabledFor(url)) return null
        return { original, forceRefresh, rejectedUrl ->
            resolve(original, forceRefresh, rejectedUrl)
        }
    }

    private data class CachedSignedUrl(
        val signedUrl: String,
        val expiresAtSeconds: Long,
    )

    private data class SignError(
        val httpCode: Int,
        val errorCode: String?,
    ) : IOException("R2 download sign failed: HTTP $httpCode ($errorCode)")

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val cache = ConcurrentHashMap<String, CachedSignedUrl>()
    private val keyMutexes = ConcurrentHashMap<String, Mutex>()
    @Volatile private var cooldownUntilMillis: Long = 0L

    override fun isEnabledFor(url: String): Boolean =
        R2DownloadUrlPolicy.extractManagedKey(url, RemoteConfigStorage.getRemoteConfig().r2Download) != null

    override suspend fun resolve(
        originalUrl: String,
        forceRefresh: Boolean,
        rejectedUrl: String?,
    ): String {
        val config = RemoteConfigStorage.getRemoteConfig().r2Download
        val key = R2DownloadUrlPolicy.extractManagedKey(originalUrl, config) ?: return originalUrl
        val mutex = keyMutexes.getOrPut(key) { Mutex() }

        return mutex.withLock {
            val nowSeconds = System.currentTimeMillis() / 1000
            if (System.currentTimeMillis() < cooldownUntilMillis) {
                return@withLock originalUrl
            }
            val cached = cache[key]
            val isFresh = cached != null && cached.expiresAtSeconds - REFRESH_SKEW_SECONDS > nowSeconds
            if (isFresh && cached != null) {
                val rejectedMatchesCache = rejectedUrl != null && cached.signedUrl == rejectedUrl
                if (!forceRefresh || !rejectedMatchesCache) {
                    return@withLock cached.signedUrl
                }
            }

            val signed = requestSignedUrlWithAuthFallback(key, originalUrl)
            if (signed == null) {
                originalUrl
            } else {
                cache[key] = signed
                signed.signedUrl
            }
        }
    }

    private suspend fun requestSignedUrlWithAuthFallback(
        key: String,
        originalUrl: String,
    ): CachedSignedUrl? {
        val userToken = TokenStorage.getTokenFromLocalStorage()?.takeIf { it.isNotBlank() }
        val apiToken = RemoteConfigStorage.getRemoteConfig().accessToken?.takeIf { it.isNotBlank() }
        val primaryToken = userToken ?: apiToken ?: return null

        return try {
            requestSignedUrl(key, originalUrl, primaryToken)
        } catch (error: SignError) {
            when {
                error.httpCode == HTTP_NOT_FOUND && error.errorCode == FEATURE_DISABLED -> {
                    cooldownUntilMillis = System.currentTimeMillis() + FEATURE_DISABLED_COOLDOWN_MS
                    null
                }
                error.httpCode == HTTP_UNAUTHORIZED && userToken != null && apiToken != null -> {
                    runCatching { requestSignedUrl(key, originalUrl, apiToken) }
                        .getOrElse {
                            cooldownUntilMillis = System.currentTimeMillis() + TRANSIENT_FAILURE_COOLDOWN_MS
                            null
                        }
                }
                else -> {
                    cooldownUntilMillis = System.currentTimeMillis() + TRANSIENT_FAILURE_COOLDOWN_MS
                    null
                }
            }
        } catch (_: Exception) {
            cooldownUntilMillis = System.currentTimeMillis() + TRANSIENT_FAILURE_COOLDOWN_MS
            null
        }
    }

    private suspend fun requestSignedUrl(
        key: String,
        originalUrl: String,
        token: String,
    ): CachedSignedUrl = suspendCancellableCoroutine { continuation ->
        val endpoint = NetworkBuilder.getBaseUrl().trimEnd('/') + SIGN_ENDPOINT_PATH
        val payload = JSONObject().put("key", key).toString()
            .toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .post(payload)
            .build()

        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!continuation.isCancelled) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = runCatching { it.body.string() }.getOrDefault("")
                    if (!it.isSuccessful) {
                        val code = runCatching {
                            JSONObject(body).optJSONObject("error")?.optString("code")
                        }.getOrNull()
                        continuation.resumeWithException(SignError(it.code, code))
                        return
                    }
                    val parsed = runCatching {
                        val json = JSONObject(body)
                        CachedSignedUrl(json.getString("url"), json.getLong("expiresAt"))
                    }.getOrNull()
                    val isHttpUrl = parsed != null &&
                        (parsed.signedUrl.startsWith("https://") || parsed.signedUrl.startsWith("http://"))
                    if (parsed == null || !isHttpUrl ||
                        R2DownloadUrlPolicy.canonicalResourceUrl(parsed.signedUrl) !=
                        R2DownloadUrlPolicy.canonicalResourceUrl(originalUrl)
                    ) {
                        continuation.resumeWithException(IOException("Invalid signed R2 URL response"))
                        return
                    }
                    continuation.resume(parsed)
                }
            }
        })
    }

    private companion object {
        const val SIGN_ENDPOINT_PATH = "/api/r2/download-url"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val REFRESH_SKEW_SECONDS = 45L
        const val FEATURE_DISABLED_COOLDOWN_MS = 5 * 60 * 1000L
        const val TRANSIENT_FAILURE_COOLDOWN_MS = 30 * 1000L
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_NOT_FOUND = 404
        const val FEATURE_DISABLED = "FEATURE_DISABLED"
    }
}
