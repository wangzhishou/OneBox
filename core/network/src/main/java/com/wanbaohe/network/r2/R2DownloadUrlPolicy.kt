package com.wanbaohe.network.r2

import com.shifenmiao.model.remote.R2DownloadConfig
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object R2DownloadUrlPolicy {
    const val DEFAULT_HOST = "images.oneboxable.com"
    const val DEFAULT_PREFIX = "models/"

    val DEFAULT_HOSTS: Set<String> = setOf(DEFAULT_HOST)

    fun isSigningEnabled(config: R2DownloadConfig?): Boolean = config?.enabled == true

    fun resolvedHosts(config: R2DownloadConfig?): Set<String> {
        val custom = config?.hosts.orEmpty().mapNotNull { host ->
            host.trim().lowercase().takeIf { it.isNotEmpty() }
        }.toSet()
        return custom.ifEmpty { DEFAULT_HOSTS }
    }

    fun resolvedPrefixes(config: R2DownloadConfig?): List<String> {
        val custom = config?.prefixes.orEmpty().mapNotNull { prefix ->
            prefix.trim().trimStart('/').takeIf { it.isNotEmpty() }
        }
        return custom.ifEmpty { listOf(DEFAULT_PREFIX) }
    }

    fun extractManagedKey(url: String, config: R2DownloadConfig?): String? {
        if (!isSigningEnabled(config)) return null
        val httpUrl = url.toHttpUrlOrNull() ?: return null
        if (httpUrl.host.lowercase() !in resolvedHosts(config)) return null

        val key = httpUrl.pathSegments.joinToString("/")
        if (!isValidObjectKey(key)) return null
        return key.takeIf { candidate -> resolvedPrefixes(config).any { candidate.startsWith(it) } }
    }

    fun canonicalResourceUrl(url: String, hosts: Set<String> = DEFAULT_HOSTS): String {
        val httpUrl = url.toHttpUrlOrNull() ?: return url
        if (httpUrl.host.lowercase() !in hosts) return url
        if (httpUrl.queryParameterNames.none { it == "exp" || it == "sig" }) return url
        return httpUrl.newBuilder()
            .removeAllQueryParameters("exp")
            .removeAllQueryParameters("sig")
            .build()
            .toString()
    }

    private fun isValidObjectKey(key: String): Boolean {
        if (key.isBlank() || key.startsWith('/') || '\\' in key || '?' in key || '#' in key) return false
        return key.split('/').all { segment ->
            segment.isNotEmpty() && segment != "." && segment != ".."
        }
    }
}
