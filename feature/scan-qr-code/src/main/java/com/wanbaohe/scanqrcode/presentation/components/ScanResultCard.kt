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
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.scanqrcode.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContactPhone
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmail
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLink
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOpenInBrowser
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrCode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrScanner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShieldKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTouchApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWifi
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.scanqrcode.domain.ScanCodeContentType
import com.wanbaohe.scanqrcode.presentation.model.ScanCodeHistoryItem
import java.text.DateFormat
import java.util.Date
import java.util.Locale

internal enum class ScanResultKind {
    URL,
    TEXT,
    WIFI,
    EMAIL,
    PHONE,
    BARCODE,
    IMAGE,
    OTP,
    DEEPLINK,
}

internal fun ScanCodeHistoryItem.resultKind(): ScanResultKind {
    val trimmed = entry.raw.trim()
    if (type == ScanCodeContentType.OTP_AUTH) return ScanResultKind.OTP
    if (type == ScanCodeContentType.WEB) return ScanResultKind.URL
    if (type == ScanCodeContentType.IMAGE) return ScanResultKind.IMAGE
    if (type == ScanCodeContentType.INTERNAL_DEEPLINK) return ScanResultKind.DEEPLINK
    return when {
        trimmed.startsWith("WIFI:", ignoreCase = true) -> ScanResultKind.WIFI
        trimmed.startsWith("mailto:", ignoreCase = true) ||
            EMAIL_REGEX.matches(trimmed) -> ScanResultKind.EMAIL
        trimmed.startsWith("tel:", ignoreCase = true) ||
            (trimmed.length in 6..20 && trimmed.count { it.isDigit() } >= 6 &&
                trimmed.all { it.isDigit() || it in "+- ()" }) -> ScanResultKind.PHONE
        trimmed.all { it.isDigit() } && trimmed.length in 8..14 -> ScanResultKind.BARCODE
        else -> ScanResultKind.TEXT
    }
}

private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

private fun ScanResultKind.icon(): ImageVector = when (this) {
    ScanResultKind.URL -> Icons.Outlined.LineLink
    ScanResultKind.TEXT -> Icons.Outlined.LineText
    ScanResultKind.WIFI -> Icons.Outlined.LineWifi
    ScanResultKind.EMAIL -> Icons.Outlined.LineEmail
    ScanResultKind.PHONE -> Icons.Outlined.LineContactPhone
    ScanResultKind.BARCODE -> Icons.Outlined.LineQrCode
    ScanResultKind.IMAGE -> Icons.Outlined.LineImage
    ScanResultKind.OTP -> Icons.Outlined.LineShieldKey
    ScanResultKind.DEEPLINK -> Icons.Outlined.LineTouchApp
}

private fun ScanResultKind.labelRes(): Int = when (this) {
    ScanResultKind.URL -> R.string.scan_content_type_web
    ScanResultKind.TEXT -> R.string.scan_content_type_text
    ScanResultKind.WIFI -> R.string.scan_stage_type_wifi
    ScanResultKind.EMAIL -> R.string.scan_stage_type_email
    ScanResultKind.PHONE -> R.string.scan_stage_type_phone
    ScanResultKind.BARCODE -> R.string.scan_stage_type_barcode
    ScanResultKind.IMAGE -> R.string.scan_content_type_image
    ScanResultKind.OTP -> R.string.scan_content_type_otp_auth
    ScanResultKind.DEEPLINK -> R.string.scan_content_type_internal_deeplink
}

internal fun parseWifiField(raw: String, key: String): String? {
    val body = raw.trim().removePrefix("WIFI:").removePrefix("wifi:")
    return body.split(';').firstOrNull { part ->
        part.substringBefore(':').equals(key, ignoreCase = true)
    }?.substringAfter(':')?.takeIf { it.isNotBlank() }
}

private fun ScanCodeHistoryItem.displayHeadline(kind: ScanResultKind): String {
    val raw = entry.raw.trim()
    if (kind == ScanResultKind.WIFI) {
        return parseWifiField(raw, "S") ?: raw
    }
    if (kind == ScanResultKind.EMAIL) {
        return raw.removePrefix("mailto:").substringBefore('?')
    }
    if (kind == ScanResultKind.PHONE) {
        return raw.removePrefix("tel:")
    }
    return raw
}

internal fun copyPasswordSource(item: ScanCodeHistoryItem): String {
    val raw = item.entry.raw.trim()
    return if (item.resultKind() == ScanResultKind.WIFI) {
        parseWifiField(raw, "P") ?: raw
    } else {
        raw
    }
}

internal fun emailAddressSource(item: ScanCodeHistoryItem): String =
    item.entry.raw.trim().removePrefix("mailto:").substringBefore('?')

@Composable
internal fun formatShortTime(timeMillis: Long): String {
    val locale = Locale.getDefault()
    return remember(timeMillis, locale) {
        runCatching {
            DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(Date(timeMillis))
        }.getOrDefault("")
    }
}

@Composable
internal fun ScanResultCardContent(
    item: ScanCodeHistoryItem,
    isCameraActive: Boolean,
    compact: Boolean,
    onOpen: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit,
    onResumeScan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val kind = item.resultKind()
    val isOtp = kind == ScanResultKind.OTP

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = kind.icon(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(kind.labelRes()),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatShortTime(item.entry.scannedAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (isCameraActive) {
                ScanMiniIconButton(
                    onClick = onResumeScan,
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQrScanner,
                    contentDescription = stringResource(R.string.scan_stage_scan_again),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            ScanMiniIconButton(
                onClick = onDismiss,
                icon = Icons.Outlined.LineClose,
                contentDescription = stringResource(R.string.close),
            )
        }

        if (isOtp) {
            Text(
                text = stringResource(R.string.scan_otp_secret_masked),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            SelectionContainer {
                Text(
                    text = item.displayHeadline(kind),
                    style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                    fontWeight = if (kind == ScanResultKind.WIFI) FontWeight.Medium else FontWeight.Normal,
                    maxLines = if (compact) 3 else 4,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.End)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            when {
                isOtp -> {
                    PrimaryStageButton(
                        text = stringResource(R.string.scan_action_import_to_2fa),
                        icon = Icons.Outlined.LineShieldKey,
                        onClick = onOpen,
                    )
                }

                kind == ScanResultKind.URL -> {
                    PrimaryStageButton(
                        text = stringResource(R.string.scan_stage_open_link),
                        icon = Icons.Outlined.LineLink,
                        onClick = onOpen,
                    )
                    GlassTonalButton(
                        onClick = { onCopy(item.entry.raw) },
                        shape = OneBoxDesignSystem.pillShape,
                        borderWidth = 0.dp,
                        style = GlassStyle.Medium,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.LineCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.copy), style = MaterialTheme.typography.labelLarge)
                    }
                    GlassTonalButton(
                        onClick = onOpenInBrowser,
                        shape = OneBoxDesignSystem.pillShape,
                        borderWidth = 0.dp,
                        style = GlassStyle.Medium,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.LineOpenInBrowser,
                            contentDescription = stringResource(com.shifenmiao.core.R.string.web_browser_title),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(com.shifenmiao.core.R.string.web_browser_title),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                kind == ScanResultKind.WIFI -> {
                    PrimaryStageButton(
                        text = stringResource(R.string.scan_stage_copy_password),
                        icon = Icons.Outlined.LineCopy,
                        onClick = { onCopy(copyPasswordSource(item)) },
                    )
                }

                kind == ScanResultKind.IMAGE || kind == ScanResultKind.DEEPLINK -> {
                    PrimaryStageButton(
                        text = stringResource(R.string.open),
                        icon = kind.icon(),
                        onClick = onOpen,
                    )
                    GlassTonalButton(
                        onClick = { onCopy(item.entry.raw) },
                        shape = OneBoxDesignSystem.pillShape,
                        borderWidth = 0.dp,
                        style = GlassStyle.Medium,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(stringResource(R.string.copy), style = MaterialTheme.typography.labelLarge)
                    }
                }

                else -> {
                    PrimaryStageButton(
                        text = stringResource(R.string.scan_stage_copy_text),
                        icon = Icons.Outlined.LineCopy,
                        onClick = {
                            onCopy(
                                if (kind == ScanResultKind.EMAIL) emailAddressSource(item) else item.entry.raw
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PrimaryStageButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    GlassButton(
        onClick = onClick,
        shape = OneBoxDesignSystem.pillShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        borderWidth = 0.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(17.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun ScanMiniIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(18.dp),
                tint = tint,
            )
        }
    }
}

@Composable
internal fun ScanHistoryRow(
    item: ScanCodeHistoryItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDelete: (() -> Unit)? = null,
) {
    val kind = item.resultKind()
    val bgColor = if (selected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent
    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val subColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = kind.icon(),
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(kind.labelRes()),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
            )
            Text(
                text = if (item.type == ScanCodeContentType.OTP_AUTH) {
                    stringResource(R.string.scan_otp_secret_masked)
                } else {
                    item.displayHeadline(kind)
                },
                style = MaterialTheme.typography.bodySmall,
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = formatShortTime(item.entry.scannedAtMillis),
            style = MaterialTheme.typography.labelSmall,
            color = subColor,
            maxLines = 1,
        )
        if (onDelete != null) {
            LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .size(26.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineDeleteOutline,
                        contentDescription = stringResource(R.string.delete_history_item),
                        modifier = Modifier.size(16.dp),
                        tint = subColor,
                    )
                }
            }
        }
    }
}

private fun ScanCodeContentType.isBrowserUrl(raw: String): Boolean {
    val scheme = raw.toUri().scheme?.lowercase(Locale.ROOT)
    return this == ScanCodeContentType.WEB || scheme == "http" || scheme == "https"
}

internal fun ScanCodeHistoryItem.canOpenInSystemBrowser(): Boolean =
    type.isBrowserUrl(entry.raw)
