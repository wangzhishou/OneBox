package com.wanbaohe.boardgame.engine

import android.util.Log
import com.shifenmiao.model.remote.RemoteConfig
import com.shifenmiao.storage.RemoteConfigStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.network.r2.DownloadUrlResolver
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** 每个模型一个实例。下载与页面生命周期独立，只有通过校验的文件才能被引擎看到。 */
open class EngineWeights(
    private val registry: AppStorageRegistry,
    dispatchers: DispatchersHolder,
    private val directory: StorageDirectory,
    private val name: String,
    val bytes: Long,
    private val sha256: String,
    private val defaultUrl: String,
    private val mirror: (RemoteConfig) -> String?,
    private val downloadUrlResolver: DownloadUrlResolver? = null,
) {
    sealed interface InstallState {
        data object NotInstalled : InstallState
        data class Downloading(val downloaded: Long, val total: Long) : InstallState
        data class Installed(val bytes: Long) : InstallState
    }

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.ioDispatcher)
    private val lock = Mutex()
    private var job: Job? = null

    private companion object {
        const val MAX_SIGN_RETRY = 1
    }
    private val status = MutableStateFlow<InstallState>(InstallState.NotInstalled)
    val state = status.asStateFlow()

    init {
        scope.launch {
            lock.withLock {
                registry.prepare(directory)
                refresh()
            }
        }
    }

    fun installedFile() = registry.resolveExistingFile(directory, name) ?: File(registry.dir(directory), name)
    fun isInstalled() = installedFile().let { it.isFile && it.length() == bytes }

    private fun refresh() {
        status.value = if (isInstalled()) InstallState.Installed(bytes) else InstallState.NotInstalled
    }

    @Synchronized
    fun startDownload() {
        if (job?.isActive == true) return
        job = scope.launch {
            lock.withLock {
                if (isInstalled()) return@withLock refresh()
                status.value = InstallState.Downloading(0, bytes)
                try {
                    download(registry.prepare(directory))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("EngineWeights", "Download failed: $name", e)
                } finally {
                    refresh()
                }
            }
        }
    }

    @Synchronized
    fun cancelDownload() {
        job?.cancel()
    }

    suspend fun deleteWeights() {
        cancelDownload()
        lock.withLock {
            installedFile().delete()
            refresh()
        }
    }

    private suspend fun download(dir: File) {
        val temp = File(dir, "$name.download")
        // 下载开始时再查配置，单例创建后收到的换源也能生效。
        val baseUrl = mirror(RemoteConfigStorage.getRemoteConfig())?.trim().orEmpty().ifBlank { defaultUrl }
        val resolver = downloadUrlResolver?.takeIf { it.isEnabledFor(baseUrl) }
        var attempt = 0
        var lastAttemptUrl: String? = null
        while (true) {
            val url = if (resolver != null) {
                resolver.resolve(
                    baseUrl,
                    attempt > 0,
                    if (attempt > 0) lastAttemptUrl else null,
                )
            } else {
                baseUrl
            }
            lastAttemptUrl = url
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15000
                connection.readTimeout = 30000
                connection.setRequestProperty("Accept-Encoding", "identity")
                val responseCode = connection.responseCode
                if (responseCode == HttpURLConnection.HTTP_FORBIDDEN && resolver != null && attempt < MAX_SIGN_RETRY) {
                    attempt++
                    continue
                }
                check(responseCode == 200)
                val digest = MessageDigest.getInstance("SHA-256")
                var received = 0L
                var percent = 0L
                connection.inputStream.use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(65536)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            received += n
                            check(received <= bytes)
                            digest.update(buffer, 0, n)
                            output.write(buffer, 0, n)
                            if (received * 100 / bytes > percent) {
                                percent = received * 100 / bytes
                                status.value = InstallState.Downloading(received, bytes)
                            }
                        }
                    }
                }
                check(received == bytes && digest.digest().joinToString("") { "%02x".format(it) } == sha256)
                currentCoroutineContext().ensureActive()
                check(temp.renameTo(File(dir, name)))
                return
            } finally {
                connection.disconnect()
                temp.delete()
            }
        }
    }
}
