/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.passwordvault.importexport

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.wanbaohe.passwordvault.otp.Base32Codec
import com.wanbaohe.passwordvault.otp.OtpAuthUriParser
import com.wanbaohe.passwordvault.otp.VaultOtpConfig
import java.util.Locale

enum class PasswordCsvSource {
    APPLE_PASSWORDS,
    CHROME,
    EDGE,
    FIREFOX,
    GENERIC,
}

@Immutable
data class ParsedPasswordItem(
    val title: String,
    val url: String,
    val account: String,
    val password: String,
    val note: String,
    val otp: VaultOtpConfig? = null,
)

@Immutable
data class PasswordImportCandidate(
    val item: ParsedPasswordItem,
    val isDuplicate: Boolean,
    val selected: Boolean,
)

@Immutable
data class PasswordImportResult(
    val importedCount: Int,
    val skippedDuplicateCount: Int,
)

data class CsvParseResult(
    val source: PasswordCsvSource,
    val items: List<ParsedPasswordItem>,
    val skippedRowCount: Int,
)

/**
 * 浏览器 / 密码管理器 CSV 导出文件解析器（RFC 4180）。
 *
 * 支持主流导出格式：
 * - Apple 密码 / Safari：`Title, URL, Username, Password, Notes, OTPAuth`
 * - Google Chrome / Brave / Opera / Vivaldi / Arc：`name, url, username, password, note`
 * - Windows Microsoft Edge：`name, url, username, password, note`（兼容旧版 `title`）
 * - Windows / macOS Mozilla Firefox：`url, username, password, httpRealm, formActionOrigin, ...`
 * - 常见密码管理器（Bitwarden / 1Password / KeePass 等）标准 CSV 表头别名
 */
object BrowserPasswordCsvParser {

    fun parse(
        rawText: String,
        fallbackTitle: String = "",
    ): Result<CsvParseResult> = runCatching {
        val cleaned = rawText.removePrefix("\uFEFF")
        require(cleaned.isNotBlank()) { "CSV content is empty" }

        val delimiter = detectDelimiter(cleaned)
        val rows = parseCsvRows(cleaned, delimiter)
        require(rows.isNotEmpty()) { "CSV has no rows" }

        val headerIndex = rows.indexOfFirst { row -> row.any { it.isNotBlank() } }
        require(headerIndex >= 0) { "CSV header not found" }

        val rawHeaders = rows[headerIndex]
        val normalizedHeaders = rawHeaders.map(::normalizeHeader)
        val columns = mapColumns(normalizedHeaders)
        require(columns.passwordIndex >= 0 || columns.otpIndex >= 0) {
            "Unrecognized password CSV header"
        }
        require(
            columns.urlIndex >= 0 || columns.titleIndex >= 0 || columns.usernameIndex >= 0
        ) {
            "Missing title/url/username columns"
        }

        val source = detectSource(normalizedHeaders, columns)
        val items = mutableListOf<ParsedPasswordItem>()
        var skippedRows = 0

        for (i in (headerIndex + 1) until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue

            val rawTitle = row.cell(columns.titleIndex).trim()
            val rawUrl = row.cell(columns.urlIndex).trim()
            val rawUsername = row.cell(columns.usernameIndex).trim()
            val password = row.cell(columns.passwordIndex) // 密码保留原始空格，不做 trim
            val rawNote = row.cell(columns.noteIndex).trim()
            val rawOtp = row.cell(columns.otpIndex).trim()

            val otp = parseOtpField(rawOtp, fallbackIssuer = rawTitle, fallbackLabel = rawUsername)
            if (password.isEmpty() && otp == null) {
                skippedRows++
                continue
            }

            val resolvedTitle = resolveTitle(
                rawTitle = rawTitle,
                rawUrl = rawUrl,
                rawUsername = rawUsername,
                otp = otp,
                fallbackTitle = fallbackTitle,
            )

            items += ParsedPasswordItem(
                title = resolvedTitle,
                url = rawUrl,
                account = rawUsername,
                password = password,
                note = rawNote,
                otp = otp,
            )
        }

        CsvParseResult(
            source = source,
            items = items,
            skippedRowCount = skippedRows,
        )
    }

    private data class ColumnMap(
        val titleIndex: Int,
        val urlIndex: Int,
        val usernameIndex: Int,
        val passwordIndex: Int,
        val noteIndex: Int,
        val otpIndex: Int,
    )

    private fun mapColumns(headers: List<String>): ColumnMap {
        val titleIdx = findFirst(
            headers,
            setOf("title", "name", "websitename", "sitename", "service", "itemname", "标题", "名称", "网站名称"),
        )
        val urlIdx = findFirst(
            headers,
            setOf("url", "website", "loginuri", "origin", "uri", "hostname", "site", "webaddress", "网址", "链接"),
        )
        var userIdx = findFirst(
            headers,
            setOf("username", "loginusername", "user", "login", "email", "userid", "用户名", "账号"),
        )
        if (userIdx < 0) {
            userIdx = findFirst(headers, setOf("account"))
        }
        val passIdx = findFirst(
            headers,
            setOf("password", "loginpassword", "pass", "pwd", "密码"),
        )
        val noteIdx = findFirst(
            headers,
            setOf("note", "notes", "extra", "comments", "comment", "备注"),
        )
        val otpIdx = findFirst(
            headers,
            setOf("otpauth", "totp", "logintotp", "otp", "2fa", "onetimepassword"),
        )
        return ColumnMap(
            titleIndex = titleIdx,
            urlIndex = urlIdx,
            usernameIndex = userIdx,
            passwordIndex = passIdx,
            noteIndex = noteIdx,
            otpIndex = otpIdx,
        )
    }

    private fun detectSource(headers: List<String>, columns: ColumnMap): PasswordCsvSource {
        val headerSet = headers.toSet()
        return when {
            "otpauth" in headerSet -> PasswordCsvSource.APPLE_PASSWORDS
            "httprealm" in headerSet || "formactionorigin" in headerSet -> PasswordCsvSource.FIREFOX
            "name" in headerSet && "url" in headerSet && "username" in headerSet && "password" in headerSet ->
                PasswordCsvSource.CHROME
            columns.titleIndex >= 0 && columns.urlIndex >= 0 -> PasswordCsvSource.EDGE
            else -> PasswordCsvSource.GENERIC
        }
    }

    private fun parseOtpField(
        raw: String,
        fallbackIssuer: String,
        fallbackLabel: String,
    ): VaultOtpConfig? {
        if (raw.isBlank()) return null
        if (OtpAuthUriParser.isOtpAuthUri(raw)) {
            return OtpAuthUriParser.parse(raw).getOrNull()
        }
        val normalized = Base32Codec.normalize(raw)
        if (normalized.length >= 8 && Base32Codec.isValid(normalized)) {
            return VaultOtpConfig(
                secretBase32 = normalized,
                issuer = fallbackIssuer,
                label = fallbackLabel,
            )
        }
        return null
    }

    private fun resolveTitle(
        rawTitle: String,
        rawUrl: String,
        rawUsername: String,
        otp: VaultOtpConfig?,
        fallbackTitle: String,
    ): String {
        if (rawTitle.isNotBlank()) return rawTitle
        extractDisplayTitleFromUrl(rawUrl)?.let { return it }
        otp?.issuer?.takeIf { it.isNotBlank() }?.let { return it }
        if (rawUsername.isNotBlank()) return rawUsername
        return fallbackTitle.trim()
    }

    private fun extractDisplayTitleFromUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        // Chrome / Android 导出常见格式：android://<hash>@com.example.app/
        if (trimmed.startsWith("android://", ignoreCase = true)) {
            val atIndex = trimmed.indexOf('@')
            if (atIndex >= 0 && atIndex + 1 < trimmed.length) {
                return trimmed.substring(atIndex + 1).substringBefore('/').trim().takeIf { it.isNotBlank() }
            }
        }
        val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
        val host = runCatching { Uri.parse(withScheme).host }.getOrNull()
            ?.trim()
            ?.removePrefix("www.")
            ?.takeIf { it.isNotBlank() }
        return host ?: trimmed.takeIf { it.length <= 64 }
    }

    private fun findFirst(headers: List<String>, candidates: Set<String>): Int =
        headers.indexOfFirst { it in candidates }

    private fun normalizeHeader(raw: String): String =
        raw.trim()
            .lowercase(Locale.US)
            .replace(" ", "")
            .replace("_", "")
            .replace("-", "")

    private fun List<String>.cell(index: Int): String =
        if (index in indices) this[index] else ""

    /**
     * 自动识别分隔符：优先逗号；部分欧洲区 Windows 浏览器/Excel 导出会用分号或制表符。
     */
    private fun detectDelimiter(text: String): Char {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        var commas = 0
        var semicolons = 0
        var tabs = 0
        var inQuotes = false
        for (c in firstLine) {
            when {
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && c == ',' -> commas++
                !inQuotes && c == ';' -> semicolons++
                !inQuotes && c == '\t' -> tabs++
            }
        }
        return when {
            commas > 0 -> ','
            semicolons > 0 -> ';'
            tabs > 0 -> '\t'
            else -> ','
        }
    }

    /**
     * 完整 RFC 4180 CSV 解析器：支持引号包裹字段、字段内换行、双引号转义 `""` 以及 CRLF/LF。
     */
    private fun parseCsvRows(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val length = text.length

        while (i < length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < length && text[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> {
                        if (field.isEmpty()) {
                            inQuotes = true
                        } else {
                            field.append(c)
                        }
                    }

                    delimiter -> {
                        currentRow += field.toString()
                        field.clear()
                    }

                    '\r' -> {
                        if (i + 1 < length && text[i + 1] == '\n') {
                            i++
                        }
                        currentRow += field.toString()
                        field.clear()
                        rows += currentRow.toList()
                        currentRow.clear()
                    }

                    '\n' -> {
                        currentRow += field.toString()
                        field.clear()
                        rows += currentRow.toList()
                        currentRow.clear()
                    }

                    else -> field.append(c)
                }
            }
            i++
        }

        require(!inQuotes) { "Unclosed quoted field in CSV" }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow += field.toString()
            rows += currentRow.toList()
        }
        return rows
    }
}
