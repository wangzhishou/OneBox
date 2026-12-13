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

package com.wanbaohe.passwordvault.otp

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class OtpType {
    TOTP,
    HOTP,
}

@Serializable
enum class OtpAlgorithm(
    val macAlgorithm: String,
    val uriValue: String,
) {
    SHA1("HmacSHA1", "SHA1"),
    SHA256("HmacSHA256", "SHA256"),
    SHA512("HmacSHA512", "SHA512"),
}

@Serializable
@Immutable
data class VaultOtpConfig(
    val type: OtpType = OtpType.TOTP,
    val secretBase32: String,
    val issuer: String = "",
    val label: String = "",
    val algorithm: OtpAlgorithm = OtpAlgorithm.SHA1,
    val digits: Int = 6,
    val periodSeconds: Int = 30,
    val counter: Long = 0L,
) {
    val normalizedSecret: String
        get() = Base32Codec.normalize(secretBase32)
}

@Immutable
data class OtpCodeSnapshot(
    val code: String,
    val formattedCode: String,
    val nextCode: String? = null,
    val formattedNextCode: String? = null,
    val remainingSeconds: Int = 0,
    val periodSeconds: Int = 30,
    val progress: Float = 1f,
    val isExpiringSoon: Boolean = false,
)

@Immutable
data class OtpImportCandidate(
    val config: VaultOtpConfig,
    val isDuplicate: Boolean = false,
    val selected: Boolean = !isDuplicate,
)

data class OtpImportResult(
    val importedCount: Int,
    val skippedDuplicateCount: Int,
)
