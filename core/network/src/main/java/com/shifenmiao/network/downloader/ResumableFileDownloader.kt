/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.shifenmiao.network.downloader

import com.wanbaohe.network.r2.R2DownloadUrlPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.job
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile

sealed class DownloadState {
    data class Progress(
        val downloadedBytes: Long,
        val totalBytes: Long?
    ) : DownloadState()

    data class Success(val file: File) : DownloadState()
    data class Failed(val throwable: Throwable) : DownloadState()
}

class ResumableFileDownloader(
    private val client: OkHttpClient = OkHttpClient()
) {
    fun download(
        url: String,
        destinationFile: File,
        keepSourceMetadata: Boolean = false,
        urlResolver: (suspend (originalUrl: String, forceRefresh: Boolean, rejectedUrl: String?) -> String)? = null,
    ): Flow<DownloadState> = flow {
        val partFile = File(destinationFile.absolutePath + PART_SUFFIX)
        val sourceStore = DownloadSourceStore(destinationFile)
        if (destinationFile.parentFile?.mkdirs() == false && destinationFile.parentFile?.isDirectory != true) {
            emit(DownloadState.Failed(IOException("Cannot create download directory")))
            return@flow
        }

        val identityUrl = R2DownloadUrlPolicy.canonicalResourceUrl(url)
        var currentUrl = url
        var retryCount = 0
        var resignCount = 0
        while (true) {
            try {
                downloadOnce(
                    url = currentUrl,
                    identityUrl = identityUrl,
                    destinationFile = destinationFile,
                    partFile = partFile,
                    sourceStore = sourceStore,
                    keepSourceMetadata = keepSourceMetadata,
                ) { state -> emit(state) }
                return@flow
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                currentCoroutineContext().ensureActive()
                if (urlResolver != null &&
                    error is HttpStatusException &&
                    error.code == HTTP_FORBIDDEN &&
                    resignCount < MAX_RESIGN_COUNT
                ) {
                    resignCount++
                    runCatching { urlResolver.invoke(url, true, currentUrl) }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { currentUrl = it }
                    delay(RETRY_BASE_DELAY_MS * resignCount)
                    continue
                }

                val restartFromScratch = error is HttpStatusException &&
                    error.code == HTTP_RANGE_NOT_SATISFIABLE || error is SourceChangedException
                val retryable = when (error) {
                    is HttpStatusException -> error.code == HTTP_RANGE_NOT_SATISFIABLE ||
                        error.code.isRetryableStatus()
                    is InvalidContentRangeException, is SourceChangedException -> true
                    is IOException -> true
                    else -> false
                }
                if (!retryable || retryCount >= MAX_RETRY_COUNT) {
                    emit(DownloadState.Failed(error))
                    return@flow
                }
                if (restartFromScratch) {
                    try {
                        deletePartialFile(partFile)
                    } catch (resetError: IOException) {
                        emit(DownloadState.Failed(IOException("Cannot reset partial download", error)))
                        return@flow
                    }
                }
                retryCount++
                if (urlResolver != null) {
                    runCatching { urlResolver.invoke(url, false, null) }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { currentUrl = it }
                }
                delay(RETRY_BASE_DELAY_MS * retryCount)
            }
        }
    }.flowOn(Dispatchers.IO)

    fun isCompletedDownload(url: String, destinationFile: File): Boolean =
        destinationFile.isFile && DownloadSourceStore(destinationFile).matches(url)

    private suspend fun downloadOnce(
        url: String,
        identityUrl: String,
        destinationFile: File,
        partFile: File,
        sourceStore: DownloadSourceStore,
        keepSourceMetadata: Boolean,
        emit: suspend (DownloadState) -> Unit,
    ) {
        var existingBytes = if (partFile.isFile) partFile.length() else 0L
        val savedSource = sourceStore.read()
        if (existingBytes > 0L && savedSource != null &&
            R2DownloadUrlPolicy.canonicalResourceUrl(savedSource.url) != identityUrl
        ) {
            deletePartialFile(partFile)
            existingBytes = 0L
        }

        val requestBuilder = Request.Builder()
            .url(url)
            .header("Accept-Encoding", "identity")
        if (existingBytes > 0L) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
            savedSource?.ifRangeValidator?.let { requestBuilder.header("If-Range", it) }
        }

        val call = client.newCall(requestBuilder.build())
        val job = currentCoroutineContext().job
        val cancellationHandle = job.invokeOnCompletion {
            if (!job.isActive) call.cancel()
        }

        try {
            call.execute().use { response ->
                val body = response.body
                if (response.code == HTTP_RANGE_NOT_SATISFIABLE) {
                    val totalBytes = parseUnsatisfiedContentRange(response.header("Content-Range"))
                    if (existingBytes > 0L && totalBytes != null && existingBytes >= totalBytes) {
                        if (existingBytes > totalBytes) truncatePartFile(partFile, totalBytes)
                        emit(DownloadState.Progress(totalBytes, totalBytes))
                        promotePartFile(partFile, destinationFile)
                        if (!keepSourceMetadata) sourceStore.delete()
                        emit(DownloadState.Success(destinationFile))
                        return
                    }
                    throw HttpStatusException(response.code)
                }
                if (!response.isSuccessful) throw HttpStatusException(response.code)

                val contentRange = if (response.code == HTTP_PARTIAL_CONTENT) {
                    if (existingBytes > 0L && savedSource != null && !savedSource.matches(response)) {
                        throw SourceChangedException()
                    }
                    parseContentRange(response.header("Content-Range"))
                } else {
                    null
                }
                var downloaded = if (contentRange != null) existingBytes else 0L
                if (contentRange != null && contentRange.start != downloaded) {
                    if (contentRange.start > downloaded) throw InvalidContentRangeException()
                    truncatePartFile(partFile, contentRange.start)
                    downloaded = contentRange.start
                }
                val append = contentRange != null && downloaded > 0L
                if (!append && partFile.exists() && !partFile.delete()) {
                    throw IOException("Cannot overwrite partial download")
                }

                sourceStore.write(DownloadSource.from(identityUrl, response))
                val expectedBodyBytes = contentRange?.byteCount
                    ?: body.contentLength().takeIf { it >= 0L }
                val totalBytes = contentRange?.totalBytes ?: expectedBodyBytes?.let { length ->
                    if (contentRange != null) downloaded + length else length
                }
                var responseBytes = 0L
                emit(DownloadState.Progress(downloadedBytes = downloaded, totalBytes = totalBytes))

                body.byteStream().use { input ->
                    FileOutputStream(partFile, append).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var lastEmitAt = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val remaining = expectedBodyBytes?.minus(responseBytes)
                            if (remaining == 0L) break
                            val readLimit = remaining
                                ?.coerceAtMost(buffer.size.toLong())
                                ?.toInt()
                                ?: buffer.size
                            val read = input.read(buffer, 0, readLimit)
                            if (read < 0) break
                            if (read == 0) continue
                            output.write(buffer, 0, read)
                            responseBytes += read
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmitAt >= PROGRESS_INTERVAL_MS) {
                                lastEmitAt = now
                                emit(DownloadState.Progress(downloadedBytes = downloaded, totalBytes = totalBytes))
                            }
                        }
                        output.flush()
                        output.fd.sync()
                    }
                }

                if (expectedBodyBytes != null && responseBytes != expectedBodyBytes) {
                    throw IOException("Incomplete response: $responseBytes / $expectedBodyBytes bytes")
                }
                if (totalBytes != null && downloaded != totalBytes) {
                    throw IOException("Incomplete download: $downloaded / $totalBytes bytes")
                }
                emit(DownloadState.Progress(downloadedBytes = downloaded, totalBytes = totalBytes))
                promotePartFile(partFile, destinationFile)
                if (!keepSourceMetadata) sourceStore.delete()
                emit(DownloadState.Success(destinationFile))
            }
        } finally {
            cancellationHandle.dispose()
        }
    }

    private fun deletePartialFile(partFile: File) {
        if (partFile.exists() && !partFile.delete()) {
            throw IOException("Cannot reset partial download")
        }
    }

    private fun truncatePartFile(partFile: File, length: Long) {
        RandomAccessFile(partFile, "rw").use {
            it.setLength(length)
            it.fd.sync()
        }
    }

    private fun promotePartFile(partFile: File, destinationFile: File) {
        if (destinationFile.exists() && !destinationFile.delete()) {
            throw IOException("Cannot replace destination file")
        }
        if (!partFile.renameTo(destinationFile)) {
            partFile.copyTo(destinationFile, overwrite = true)
            if (!partFile.delete()) partFile.deleteOnExit()
        }
    }

    private fun parseContentRange(value: String?): ContentRange {
        val match = value?.trim()?.let(CONTENT_RANGE_REGEX::matchEntire)
            ?: throw InvalidContentRangeException()
        val start = match.groupValues[1].toLong()
        val endInclusive = match.groupValues[2].toLong()
        val totalBytes = match.groupValues[3].toLongOrNull()
        if (endInclusive < start || totalBytes != null && totalBytes <= endInclusive) {
            throw InvalidContentRangeException()
        }
        return ContentRange(
            start = start,
            endInclusive = endInclusive,
            totalBytes = totalBytes,
        )
    }

    private fun parseUnsatisfiedContentRange(value: String?): Long? =
        value?.trim()?.let(UNSATISFIED_CONTENT_RANGE_REGEX::matchEntire)
            ?.groupValues?.get(1)?.toLongOrNull()

    private fun Int.isRetryableStatus(): Boolean =
        this == HTTP_REQUEST_TIMEOUT || this == HTTP_TOO_MANY_REQUESTS || this in 500..599

    private data class ContentRange(
        val start: Long,
        val endInclusive: Long,
        val totalBytes: Long?,
    ) {
        val byteCount: Long get() = endInclusive - start + 1L
    }

    private class HttpStatusException(val code: Int) : IOException("HTTP $code")
    private class InvalidContentRangeException : IOException("Content-Range does not match partial file")
    private class SourceChangedException : IOException("Download source changed while resuming")

    private companion object {
        const val PART_SUFFIX = ".part"
        const val MAX_RETRY_COUNT = 2
        const val RETRY_BASE_DELAY_MS = 1_000L
        const val PROGRESS_INTERVAL_MS = 200L
        const val HTTP_PARTIAL_CONTENT = 206
        const val HTTP_RANGE_NOT_SATISFIABLE = 416
        const val HTTP_FORBIDDEN = 403
        const val HTTP_REQUEST_TIMEOUT = 408
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val MAX_RESIGN_COUNT = 3
        val CONTENT_RANGE_REGEX = Regex("""bytes (\d+)-(\d+)/(\d+|\*)""")
        val UNSATISFIED_CONTENT_RANGE_REGEX = Regex("""bytes \*/(\d+)""")
    }
}
