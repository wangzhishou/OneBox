/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * You may obtain a copy of the Apache License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.cipher.algorithms

import com.t8rin.imagetoolbox.core.domain.model.CipherType

internal data class CipherFamily(
    val id: String,
    val label: String,
)

internal object CipherAlgorithmCatalog {

    val families: List<CipherFamily> = listOf(
        CipherFamily("aes", "AES"),
        CipherFamily("chacha", "ChaCha20 / Salsa20"),
        CipherFamily("blowfish", "Blowfish"),
        CipherFamily("twofish", "Twofish"),
        CipherFamily("serpent", "Serpent"),
        CipherFamily("camellia", "Camellia"),
        CipherFamily("pbe", "PBE"),
        CipherFamily("sm4", "SM4 / SEED / ARIA"),
        CipherFamily("legacy", "3DES / DES"),
    )

    private val allEntries: List<CipherType> get() = CipherType.entries

    val common: List<CipherType> by lazy {
        val picked = listOfNotNull(
            firstMatch(exactName = "AES/GCM/NOPADDING") ?: allEntries.firstOrNull(),
            firstMatch(
                preferShort = true,
                predicate = { n -> n.startsWith("AES/CBC/") && ("PKCS5PADDING" in n || "PKCS7PADDING" in n) }
            ),
            firstMatch(exactName = "CHACHA20")
                ?: firstMatch(predicate = { n -> n.startsWith("CHACHA20") && "POLY1305" !in n }),
            firstMatch(exactName = "SALSA20") ?: firstMatch(exactName = "XSALSA20"),
            firstMatch(exactName = "BLOWFISH") ?: cbcPaddedFamily("BLOWFISH"),
            firstMatch(exactName = "TWOFISH") ?: cbcPaddedFamily("TWOFISH"),
            firstMatch(exactName = "SERPENT") ?: cbcPaddedFamily("SERPENT"),
            firstMatch(exactName = "CAMELLIA")
                ?: firstMatch(preferShort = true, predicate = { n -> n.startsWith("CAMELLIA/GCM/") })
                ?: cbcPaddedFamily("CAMELLIA"),
            firstMatch(exactName = "DESEDE") ?: cbcPaddedFamily("DESEDE"),
            firstMatch(exactName = "DES"),
            firstMatch(exactName = "SM4") ?: firstMatch(predicate = { n -> n.startsWith("SM4/") && "PKCS" in n }),
        )
        picked.distinctBy { it.cipher }
    }

    fun commonWithSelected(selected: CipherType): List<CipherType> =
        if (common.any { it.cipher == selected.cipher }) common else listOf(selected) + common

    fun familyIdOf(type: CipherType): String {
        val n = normalize(type.name)
        val c = normalize(type.cipher)
        return when {
            isLegacy(type) -> "legacy"
            n.startsWith("AES") || c.startsWith("AES") -> "aes"
            "CHACHA" in n || "SALSA" in n || "CHACHA" in c || "SALSA" in c -> "chacha"
            "BLOWFISH" in n || "BLOWFISH" in c -> "blowfish"
            "TWOFISH" in n || "TWOFISH" in c -> "twofish"
            "SERPENT" in n || "SERPENT" in c -> "serpent"
            "CAMELLIA" in n || "CAMELLIA" in c -> "camellia"
            n.startsWith("PBE") || c.startsWith("PBE") -> "pbe"
            n.startsWith("SM4") || n.startsWith("SEED") || n.startsWith("ARIA") -> "sm4"
            else -> "other"
        }
    }

    fun isLegacy(type: CipherType): Boolean {
        val n = normalize(type.name)
        val c = normalize(type.cipher)
        return LEGACY_TOKENS.any { token -> token in n || token in c }
    }

    fun isEcb(type: CipherType): Boolean =
        "ECB" in normalize(type.name) || "ECB" in normalize(type.cipher)

    fun chipLabel(type: CipherType): String =
        shorten(readableName(type), maxLength = 22)

    fun sheetTitle(type: CipherType): String =
        shorten(readableName(type), maxLength = 30)

    fun matchesQuery(type: CipherType, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        val compactQuery = trimmed.uppercase().replace("_", "").replace("-", "").replace(" ", "")
        return type.name.contains(trimmed, ignoreCase = true) ||
            type.cipher.contains(trimmed, ignoreCase = true) ||
            normalize(type.name).contains(compactQuery) ||
            normalize(type.cipher).contains(compactQuery)
    }

    fun availableFilterFamilies(): List<CipherFamily> {
        val presentIds = allEntries.mapTo(mutableSetOf()) { familyIdOf(it) }
        return families.filter { it.id in presentIds }
    }

    private fun readableName(type: CipherType): String {
        val name = type.name.trim()
        val compact = name.all { it.isDigit() || it == '.' || it == ' ' }
        return if (compact && type.cipher.isNotBlank()) type.cipher else name
    }

    private fun shorten(text: String, maxLength: Int): String =
        if (text.length <= maxLength) text else text.take(maxLength - 1).trimEnd() + "…"

    private fun firstMatch(
        exactName: String? = null,
        preferShort: Boolean = false,
        predicate: (normalizedName: String) -> Boolean = { n -> n == exactName },
    ): CipherType? {
        val candidates = allEntries.filter { predicate(normalize(it.name)) }
        if (candidates.isEmpty()) return null
        val preferred = candidates.filter { !it.cipher.startsWith("2.") && !it.cipher.startsWith("1.") }
        val pool = if (preferred.isNotEmpty()) preferred else candidates
        return if (preferShort) {
            pool.sortedWith(compareBy({ it.name.length }, { it.name }))
                .firstOrNull { it.name.length <= 26 } ?: pool.first()
        } else {
            pool.minByOrNull { it.name.length }
        }
    }

    private fun cbcPaddedFamily(prefix: String): CipherType? =
        firstMatch(
            preferShort = true,
            predicate = { n -> n.startsWith("$prefix/") && ("PKCS5PADDING" in n || "PKCS7PADDING" in n) }
        )

    private fun normalize(value: String): String = buildString(value.length) {
        for (ch in value.removePrefix("OID.")) {
            if (ch == '_' || ch == '-' || ch == ' ') continue
            append(ch.uppercaseChar())
        }
    }

    private val LEGACY_TOKENS = listOf("DES", "RC2", "RC4", "ARCFOUR", "ARC4")
}
