/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source. The com.t8rin.* package name is retained
 * only for compatibility with the existing upstream module layout.
 *
 * Origin: OneBox original work (upstream package name retained)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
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

package com.wanbaohe.scanqrcode.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.core.net.toUri
import com.shifenmiao.common.handle.navigation.AppNavigationRegistry
import com.shifenmiao.common.handle.navigation.AppNavigationTargetType
import com.shifenmiao.common.handle.navigation.DeeplinkRecentRecorder
import com.shifenmiao.common.handle.navigation.ItemDeeplinkResolver
import com.shifenmiao.model.image.ImageViewerInfo
import com.t8rin.imagetoolbox.core.data.utils.SafUriUtils
import com.t8rin.imagetoolbox.core.domain.content.safeGetType
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.scanqrcode.domain.ScanCodeContentType
import com.wanbaohe.scanqrcode.domain.ScanCodeResultResolver
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class DefaultScanCodeResultResolver @Inject constructor(
    @ApplicationContext private val context: Context
) : ScanCodeResultResolver {

    override fun classify(raw: String): ScanCodeContentType {
        val normalized = raw.trim()
        if (normalized.isBlank()) return ScanCodeContentType.TEXT
        if (containsSensitiveOtpPayload(normalized)) return ScanCodeContentType.OTP_AUTH
        if (looksLikeInternalDeeplink(normalized)) return ScanCodeContentType.INTERNAL_DEEPLINK
        if (isImageUri(normalized)) return ScanCodeContentType.IMAGE
        if (isWebUrl(normalized)) return ScanCodeContentType.WEB
        return ScanCodeContentType.TEXT
    }

    override fun resolveScreen(raw: String): Screen? {
        val normalized = raw.trim()
        if (normalized.isBlank()) return null

        if (isOtpAuthUri(normalized)) {
            return Screen.PasswordVault(
                initialTab = Screen.PasswordVault.TAB_TOTP,
                pendingOtpUri = normalized,
            )
        }

        resolveInternalScreen(normalized)?.let { return it }

        if (isImageUri(normalized)) {
            return Screen.ImageViewer(
                imageViewerInfo = ImageViewerInfo(
                    images = listOf(normalized),
                    initialIndex = 0
                )
            )
        }

        if (isWebUrl(normalized)) {
            return Screen.WebBrowser(url = normalized)
        }

        return null
    }

    private fun resolveInternalScreen(url: String): Screen? {
        ItemDeeplinkResolver.resolveTracked(url = url, context = context)?.let { tracked ->
            DeeplinkRecentRecorder.recordItem(tracked.itemId)
            return tracked.screen
        }
        AppNavigationRegistry.resolveDeeplink(url)?.let { resolved ->
            val screen = resolved.buildScreen()
            if (resolved.targetType == AppNavigationTargetType.SCREEN) {
                DeeplinkRecentRecorder.recordScreen(screen.id) {
                    resolved.target.screenBuilder(emptyMap()).id
                }
            }
            return screen
        }

        val legacyScreen = Screen.valueOf(url)
        val normalizedRoute = Uri.decode(url)
            .substringAfter("://", "")
            .substringBefore('?')
            .substringAfter('/')
            .trim()

        val shouldTreatAsUnknown = legacyScreen is Screen.NewApp &&
            normalizedRoute.isNotBlank() &&
            normalizedRoute.lowercase(Locale.ROOT) !in setOf("newapp", "new_app", "main")

        if (shouldTreatAsUnknown) return null
        DeeplinkRecentRecorder.recordScreen(legacyScreen.id)
        return legacyScreen
    }

    private fun isOtpAuthUri(raw: String): Boolean {
        return raw.startsWith("otpauth://", ignoreCase = true) ||
            raw.startsWith("otpauth-migration://", ignoreCase = true)
    }

    private fun containsSensitiveOtpPayload(raw: String): Boolean {
        if (isOtpAuthUri(raw)) return true
        if (!looksLikeInternalDeeplink(raw)) return false
        val uri = runCatching { raw.toUri() }.getOrNull()
        if (uri != null && !uri.getQueryParameter("otp_uri").isNullOrBlank()) {
            return true
        }
        val lower = raw.lowercase(Locale.ROOT)
        if (lower.contains("otp_uri=") || lower.contains("otpauth://") || lower.contains("otpauth-migration://")) {
            return true
        }
        val decoded = runCatching { Uri.decode(raw) }.getOrDefault(raw).lowercase(Locale.ROOT)
        return decoded.contains("otp_uri=") ||
            decoded.contains("otpauth://") ||
            decoded.contains("otpauth-migration://")
    }

    private fun looksLikeInternalDeeplink(raw: String): Boolean {
        val scheme = raw.toUri().scheme?.lowercase(Locale.ROOT)
        return scheme == "onebox" || scheme == "app"
    }

    private fun isWebUrl(raw: String): Boolean {
        val scheme = raw.toUri().scheme?.lowercase(Locale.ROOT)
        return scheme == "http" || scheme == "https"
    }

    private fun isImageUri(raw: String): Boolean {
        val uri = runCatching { raw.toUri() }.getOrNull() ?: return false
        val accessibleUri = when {
            uri.scheme == "content" && DocumentsContract.isDocumentUri(context, uri) -> {
                SafUriUtils.documentUriToFileUri(uri) ?: uri
            }

            else -> uri
        }

        return when {
            accessibleUri.scheme == "content" -> {
                val mimeType = context.contentResolver.safeGetType(accessibleUri)
                mimeType?.startsWith("image/") == true || pathLooksLikeImage(accessibleUri)
            }

            accessibleUri.scheme == "file" -> pathLooksLikeImage(accessibleUri)
            isWebUrl(raw) -> pathLooksLikeImage(accessibleUri)
            else -> false
        }
    }

    private fun pathLooksLikeImage(uri: Uri): Boolean {
        val path = uri.toString().substringBefore('?')
        val extension = MimeTypeMap.getFileExtensionFromUrl(path).lowercase(Locale.ROOT)
        val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
        return mimeType?.startsWith("image/") == true || extension in IMAGE_EXTENSIONS
    }

    private companion object {
        val IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif",
            "tif", "tiff", "svg", "avif", "jfif"
        )
    }
}

