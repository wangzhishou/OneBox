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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImportExport
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoLibrary
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrScanner
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.passwordvault.R
import com.wanbaohe.passwordvault.otp.Base32Codec
import com.wanbaohe.passwordvault.otp.GoogleAuthMigrationParser
import com.wanbaohe.passwordvault.otp.OtpAlgorithm
import com.wanbaohe.passwordvault.otp.OtpAuthUriParser
import com.wanbaohe.passwordvault.otp.OtpGenerator
import com.wanbaohe.passwordvault.otp.OtpType
import com.wanbaohe.passwordvault.otp.VaultOtpConfig

/**
 * 2FA 验证码添加面板：支持相机扫码、相册识码、粘贴 URI / Google Authenticator 迁移码、手动配置 Base32 密钥。
 */
@Composable
fun AddOtpSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onScanCamera: () -> Unit,
    onPickGalleryQr: () -> Unit,
    onParseRawUri: (String) -> Unit,
    onSaveManual: (title: String, account: String, config: VaultOtpConfig) -> Unit,
) {
    val issuer = remember(visible) { TextFieldState() }
    val account = remember(visible) { TextFieldState() }
    val secretOrUri = remember(visible) { TextFieldState() }
    var otpType by remember(visible) { mutableStateOf(OtpType.TOTP) }
    var algorithm by remember(visible) { mutableStateOf(OtpAlgorithm.SHA1) }
    var digits by remember(visible) { mutableIntStateOf(6) }
    var periodSeconds by remember(visible) { mutableIntStateOf(30) }
    var counter by remember(visible) { mutableLongStateOf(0L) }
    var showAdvanced by remember(visible) { mutableStateOf(false) }

    val issuerText = issuer.text.toString()
    val accountText = account.text.toString()
    val trimmedInput = secretOrUri.text.toString().trim()
    val looksLikeUri = OtpAuthUriParser.isOtpAuthUri(trimmedInput) ||
        GoogleAuthMigrationParser.isMigrationUri(trimmedInput)
    val secretValid = !looksLikeUri && Base32Codec.isValid(trimmedInput)

    val previewConfig = remember(secretValid, trimmedInput, issuerText, accountText, otpType, algorithm, digits, periodSeconds, counter) {
        if (!secretValid) null else VaultOtpConfig(
            type = otpType,
            secretBase32 = Base32Codec.normalize(trimmedInput),
            issuer = issuerText.trim(),
            label = accountText.trim(),
            algorithm = algorithm,
            digits = digits,
            periodSeconds = periodSeconds,
            counter = counter,
        )
    }
    val previewSnapshot = remember(previewConfig) {
        previewConfig?.let { OtpGenerator.generateSnapshot(it) }
    }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.password_vault_2fa_add_title),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = OneBoxDesignSystem.screenPadding)
                .padding(bottom = 24.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 快捷导入入口：相机扫码 / 相册二维码
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassButton(
                    onClick = {
                        onDismiss()
                        onScanCamera()
                    },
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQrScanner,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.password_vault_2fa_scan_qr),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
                GlassButton(
                    onClick = {
                        onDismiss()
                        onPickGalleryQr()
                    },
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.password_vault_2fa_pick_qr_image),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }

            OneBoxOutlinedTextField(
                state = secretOrUri,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.password_vault_2fa_secret_or_uri_label)) },
                placeholder = { Text(stringResource(R.string.password_vault_2fa_secret_or_uri_hint)) },
                lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Next,
                    keyboardType = KeyboardType.Ascii,
                ),
                // Base32 密钥与 otpauth URI 均不含制表符,物理键盘 TAB 不应落成字面字符。
                inputTransformation = InputTransformation {
                    if (asCharSequence().contains('\t')) revertAllChanges()
                },
            )

            if (looksLikeUri) {
                GlassButton(
                    onClick = {
                        onDismiss()
                        onParseRawUri(trimmedInput)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImportExport,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.password_vault_2fa_import_uri_action))
                }
            } else {
                OneBoxOutlinedTextField(
                    state = issuer,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.password_vault_2fa_issuer_label)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                )

                OneBoxOutlinedTextField(
                    state = account,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.password_vault_entry_account)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                )

                // 高级参数折叠开关
                GlassFilterChip(
                    selected = showAdvanced,
                    onClick = { showAdvanced = !showAdvanced },
                    label = { Text(stringResource(R.string.password_vault_2fa_advanced_params)) },
                )

                if (showAdvanced) {
                    OtpAdvancedParamsFields(
                        otpType = otpType,
                        onOtpTypeChange = { otpType = it },
                        algorithm = algorithm,
                        onAlgorithmChange = { algorithm = it },
                        digits = digits,
                        onDigitsChange = { digits = it },
                        periodSeconds = periodSeconds,
                        onPeriodChange = { periodSeconds = it },
                        counter = counter,
                        onCounterChange = { counter = it },
                    )
                }

                if (previewSnapshot != null) {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        style = GlassStyle.Thin,
                        shape = OneBoxDesignSystem.sectionCardShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        borderWidth = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.password_vault_2fa_live_preview),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = previewSnapshot.formattedCode,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                } else if (trimmedInput.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.password_vault_2fa_invalid_secret),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }

                ConfirmButton(
                    text = stringResource(R.string.password_vault_save),
                    enabled = previewConfig != null && (issuerText.isNotBlank() || accountText.isNotBlank()),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val cfg = previewConfig ?: return@ConfirmButton
                        val title = issuerText.trim().ifBlank { accountText.trim() }
                        onSaveManual(title, accountText.trim(), cfg)
                        onDismiss()
                    },
                )
            }
        }
    }
}

@Composable
fun OtpAdvancedParamsFields(
    otpType: OtpType,
    onOtpTypeChange: (OtpType) -> Unit,
    algorithm: OtpAlgorithm,
    onAlgorithmChange: (OtpAlgorithm) -> Unit,
    digits: Int,
    onDigitsChange: (Int) -> Unit,
    periodSeconds: Int,
    onPeriodChange: (Int) -> Unit,
    counter: Long,
    onCounterChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassSegmentedButtonRow(
            options = listOf(OtpType.TOTP, OtpType.HOTP),
            selectedOption = otpType,
            onOptionSelected = onOtpTypeChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(it.name, style = MaterialTheme.typography.labelLarge) },
        )

        GlassSegmentedButtonRow(
            options = listOf(OtpAlgorithm.SHA1, OtpAlgorithm.SHA256, OtpAlgorithm.SHA512),
            selectedOption = algorithm,
            onOptionSelected = onAlgorithmChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(it.uriValue, style = MaterialTheme.typography.labelMedium) },
        )

        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(6.dp)
                rowGap(6.dp)
            },
        ) {
            GlassFilterChip(
                selected = digits == 6,
                onClick = { onDigitsChange(6) },
                label = { Text(stringResource(R.string.password_vault_2fa_digits_n, 6)) },
            )
            GlassFilterChip(
                selected = digits == 8,
                onClick = { onDigitsChange(8) },
                label = { Text(stringResource(R.string.password_vault_2fa_digits_n, 8)) },
            )
            if (otpType == OtpType.TOTP) {
                GlassFilterChip(
                    selected = periodSeconds == 30,
                    onClick = { onPeriodChange(30) },
                    label = { Text(stringResource(R.string.password_vault_2fa_period_n, 30)) },
                )
                GlassFilterChip(
                    selected = periodSeconds == 60,
                    onClick = { onPeriodChange(60) },
                    label = { Text(stringResource(R.string.password_vault_2fa_period_n, 60)) },
                )
            }
        }

        if (otpType == OtpType.HOTP) {
            OneBoxOutlinedTextField(
                value = counter.toString(),
                onValueChange = { raw ->
                    raw.filter { it.isDigit() }.toLongOrNull()?.let(onCounterChange)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.password_vault_2fa_counter_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
    }
}
