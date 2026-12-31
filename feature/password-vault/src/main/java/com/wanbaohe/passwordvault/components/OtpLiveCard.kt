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

package com.wanbaohe.passwordvault.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrCode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShieldKey
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.other.QrCode
import com.wanbaohe.core.ui.widget.other.QrCodeParams
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.passwordvault.R
import com.wanbaohe.passwordvault.model.VaultEntry
import com.wanbaohe.passwordvault.otp.OtpAuthUriParser
import com.wanbaohe.passwordvault.otp.OtpCodeSnapshot
import com.wanbaohe.passwordvault.otp.OtpGenerator
import com.wanbaohe.passwordvault.otp.OtpType
import com.wanbaohe.passwordvault.otp.VaultOtpConfig

/**
 * 2FA 列表页单条实时动态码卡片：
 * - 单击卡片即刻敏感复制当前验证码；
 * - TOTP 展示平滑圆形倒计时环，最后 5 秒柔和切 `errorContainer` 并在副行预览下一组验证码；
 * - HOTP 展示手动递增计数按钮；
 * - 右侧入口进入完整详情 / 编辑页。
 */
@Composable
fun OtpListCard(
    entry: VaultEntry,
    nowEpochMillis: Long,
    onCopyCode: (String) -> Unit,
    onIncrementHotp: () -> Unit,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val otp = entry.otp ?: return
    val snapshot = remember(otp, nowEpochMillis) {
        OtpGenerator.generateSnapshot(otp, nowEpochMillis)
    } ?: return

    val cardColor by animateColorAsState(
        targetValue = if (snapshot.isExpiringSoon) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        label = "otpCardContainerColor",
    )

    val displayIssuer = otp.issuer.ifBlank { entry.title }
    val displaySub = entry.account?.takeIf { it.isNotBlank() }
        ?: otp.label.takeIf { it.isNotBlank() && it != displayIssuer }
        ?: entry.title.takeIf { it != displayIssuer }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        onClick = { onCopyCode(snapshot.code) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (snapshot.isExpiringSoon) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShieldKey,
                        contentDescription = null,
                        tint = if (snapshot.isExpiringSoon) {
                            MaterialTheme.colorScheme.onError
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayIssuer,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (snapshot.isExpiringSoon) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!displaySub.isNullOrBlank()) {
                        Text(
                            text = displaySub,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (snapshot.isExpiringSoon) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onOpenDetail) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                        contentDescription = stringResource(R.string.password_vault_open_detail),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                    )
                }
            }

            OtpCodeValueRow(
                otpType = otp.type,
                snapshot = snapshot,
                onIncrementHotp = onIncrementHotp,
            )
        }
    }
}

/**
 * 详情页内置实时 2FA 动态码卡片，支持敏感复制、HOTP 递增与导出标准二维码给备用机扫描。
 */
@Composable
fun OtpDetailCard(
    otp: VaultOtpConfig,
    nowEpochMillis: Long,
    onCopyCode: (String) -> Unit,
    onIncrementHotp: () -> Unit,
    onShowQr: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = remember(otp, nowEpochMillis) {
        OtpGenerator.generateSnapshot(otp, nowEpochMillis)
    } ?: return

    val cardColor by animateColorAsState(
        targetValue = if (snapshot.isExpiringSoon) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        label = "otpDetailCardColor",
    )

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        onClick = { onCopyCode(snapshot.code) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(OneBoxDesignSystem.screenPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShieldKey,
                        contentDescription = null,
                        tint = if (snapshot.isExpiringSoon) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.password_vault_2fa_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (snapshot.isExpiringSoon) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    GlassIconButton(
                        onClick = onShowQr,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQrCode,
                            contentDescription = stringResource(R.string.password_vault_2fa_export_qr),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    GlassIconButton(
                        onClick = { onCopyCode(snapshot.code) },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCopy,
                            contentDescription = stringResource(R.string.password_vault_2fa_copy_code),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            OtpCodeValueRow(
                otpType = otp.type,
                snapshot = snapshot,
                onIncrementHotp = onIncrementHotp,
            )
        }
    }
}

@Composable
fun OtpCodeValueRow(
    otpType: OtpType,
    snapshot: OtpCodeSnapshot,
    onIncrementHotp: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val codeColor by animateColorAsState(
        targetValue = if (snapshot.isExpiringSoon) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        label = "otpCodeColor",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = snapshot.formattedCode,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = codeColor,
            )
            if (otpType == OtpType.TOTP && snapshot.isExpiringSoon && !snapshot.formattedNextCode.isNullOrBlank()) {
                Text(
                    text = stringResource(
                        R.string.password_vault_2fa_next_code,
                        snapshot.formattedNextCode,
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        when (otpType) {
            OtpType.TOTP -> OtpCountdownRing(
                progress = snapshot.progress,
                remainingSeconds = snapshot.remainingSeconds,
                isExpiringSoon = snapshot.isExpiringSoon,
            )

            OtpType.HOTP -> if (onIncrementHotp != null) {
                GlassIconButton(onClick = onIncrementHotp) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRestartAlt,
                        contentDescription = stringResource(R.string.password_vault_2fa_hotp_next),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun OtpCountdownRing(
    progress: Float,
    remainingSeconds: Int,
    isExpiringSoon: Boolean,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier,
) {
    val activeColor by animateColorAsState(
        targetValue = if (isExpiringSoon) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        label = "otpRingColor",
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke,
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                style = stroke,
            )
        }
        Text(
            text = remainingSeconds.toString(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = if (isExpiringSoon) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

/**
 * 列表条目右侧「2FA」轻徽章。
 */
@Composable
fun TwoFactorBadge(
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier,
        style = GlassStyle.Thin,
        shape = OneBoxDesignSystem.pillShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShieldKey,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = stringResource(R.string.password_vault_2fa_badge),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * 导出标准 `otpauth://` 二维码供备用设备扫描绑定。
 */
@Composable
fun OtpQrExportDialog(
    entry: VaultEntry,
    onDismiss: () -> Unit,
) {
    val otp = entry.otp ?: return
    val otpUri = remember(otp, entry.title, entry.account) {
        OtpAuthUriParser.toUri(
            config = otp,
            fallbackTitle = entry.title,
            fallbackAccount = entry.account.orEmpty(),
        )
    }

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.password_vault_2fa_export_qr),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassSurface(
                    shape = OneBoxDesignSystem.sectionCardShape,
                    style = GlassStyle.Regular,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    borderWidth = 0.dp,
                ) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        QrCode(
                            content = otpUri,
                            modifier = Modifier.size(210.dp),
                            qrParams = QrCodeParams(),
                        )
                    }
                }
                Text(
                    text = otp.issuer.ifBlank { entry.title },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.password_vault_2fa_export_qr_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            CancelButton(
                text = stringResource(R.string.password_vault_close),
                onClick = onDismiss,
            )
        },
    )
}
