/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.textstudio.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLink
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVerified
import com.wanbaohe.core.text.codec.JwtDecoder
import com.wanbaohe.core.text.codec.JwtExpirationStatus
import com.wanbaohe.core.text.codec.TimestampParser
import com.wanbaohe.core.text.codec.UrlCodec
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.textstudio.component.ParseToolMode
import com.wanbaohe.textstudio.component.TextStudioComponent
import com.wanbaohe.textstudio.component.TextStudioTab
import com.wanbaohe.textstudio.component.TextStudioUiState

@Composable
internal fun ParseTabContent(
    component: TextStudioComponent,
    state: TextStudioUiState,
) {
    var mode by rememberSaveable { mutableStateOf(state.initialParseMode) }
    var forwardedTsVersion by remember { mutableIntStateOf(0) }
    var forwardedTsValue by remember { mutableStateOf<String?>(null) }
    val subHolder = rememberSaveableStateHolder()
    val jwtLabel = "JWT"
    val tsLabel = stringResource(R.string.text_studio_parse_timestamp)
    val urlLabel = "URL"

    val pendingInject = state.pendingClipboardInject
    LaunchedEffect(pendingInject?.version) {
        if (pendingInject != null &&
            pendingInject.targetTab == TextStudioTab.PARSE &&
            pendingInject.targetParseMode != null
        ) {
            mode = pendingInject.targetParseMode
        }
    }

    GlassSegmentedButtonRow(
        options = ParseToolMode.entries,
        selectedOption = mode,
        onOptionSelected = { mode = it },
        rowShape = ThemeCorners(50),
        buttonShape = ThemeCorners(50),
        rowBorderWidth = 0.dp,
        buttonBorderWidth = 0.dp,
        buttonHeight = 42.dp,
        selectedIcon = {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        },
        label = {
            val text = when (it) {
                ParseToolMode.JWT -> jwtLabel
                ParseToolMode.TIMESTAMP -> tsLabel
                ParseToolMode.URL -> urlLabel
            }
            Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        modifier = Modifier.fillMaxWidth(),
    )

    subHolder.SaveableStateProvider(mode.name) {
        when (mode) {
            ParseToolMode.JWT -> JwtSection(
                component = component,
                state = state,
                onForwardTimestamp = { epochSeconds ->
                    forwardedTsValue = epochSeconds.toString()
                    forwardedTsVersion++
                    mode = ParseToolMode.TIMESTAMP
                },
            )

            ParseToolMode.TIMESTAMP -> TimestampSection(
                component = component,
                state = state,
                forwardedVersion = forwardedTsVersion,
                forwardedValue = forwardedTsValue,
                onConsumeForwarded = { forwardedTsValue = null },
            )

            ParseToolMode.URL -> UrlSection(component, state)
        }
    }
}

@Composable
private fun JwtSection(
    component: TextStudioComponent,
    state: TextStudioUiState,
    onForwardTimestamp: (Long) -> Unit,
) {
    val tokenState = rememberTextFieldState()
    val secretState = rememberTextFieldState()
    var showVerifyPanel by rememberSaveable { mutableStateOf(false) }
    var parseTrigger by remember { mutableIntStateOf(0) }
    var verifyState by remember { mutableStateOf<Boolean?>(null) }
    var verifyError by remember { mutableStateOf<String?>(null) }

    val pendingInject = state.pendingClipboardInject
    LaunchedEffect(pendingInject?.version) {
        if (pendingInject != null &&
            pendingInject.targetTab == TextStudioTab.PARSE &&
            pendingInject.targetParseMode == ParseToolMode.JWT
        ) {
            tokenState.replaceAll(pendingInject.text)
            verifyState = null
            verifyError = null
            component.consumeClipboardInject(pendingInject.version)
        }
    }

    val raw = tokenState.text.toString()
    val secretText = secretState.text.toString()

    // Token 或密钥变动时立即失效旧的验签结果，避免过期「签名验证通过」误导
    LaunchedEffect(raw, secretText) {
        verifyState = null
        verifyError = null
    }

    val palette = rememberStudioSyntaxPalette()
    val jwtTransformation = remember(palette) { createJwtSyntaxTransformation(palette) }

    // 1. 令牌输入卡片
    StudioSectionCard {
        StudioCardHeader(title = stringResource(R.string.text_studio_jwt_token_title)) {
            StudioCircleIconButton(
                icon = Icons.Outlined.LineContentPaste,
                contentDescription = stringResource(R.string.text_studio_paste),
                onClick = { component.readClipboardText()?.let { tokenState.replaceAll(it) } },
            )
            StudioCircleIconButton(
                icon = Icons.Outlined.LineClear,
                contentDescription = stringResource(R.string.clear),
                enabled = tokenState.text.isNotEmpty(),
                onClick = { tokenState.replaceAll("") },
            )
        }

        StudioCodeEditorField(
            state = tokenState,
            placeholder = stringResource(R.string.text_studio_jwt_placeholder),
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 7),
            outputTransformation = jwtTransformation,
        )

        Text(
            text = stringResource(R.string.text_studio_jwt_format_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    // 2. 通栏胶囊「解析」按钮
    StudioPrimaryButton(
        icon = Icons.Outlined.LinePlay,
        label = stringResource(R.string.text_studio_parse_action),
        enabled = raw.isNotBlank(),
        onClick = { parseTrigger++ },
        modifier = Modifier.fillMaxWidth(),
    )

    if (raw.isBlank()) return

    val decodedResult = remember(raw, parseTrigger) { JwtDecoder.decode(raw) }
    decodedResult.onFailure { err ->
        StudioErrorBanner(err.message)
    }.onSuccess { jwt ->
        val (statusBg, statusFg, statusText) = when (jwt.claims.expirationStatus) {
            JwtExpirationStatus.VALID -> Triple(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
                stringResource(R.string.text_studio_jwt_valid),
            )

            JwtExpirationStatus.EXPIRED -> Triple(
                MaterialTheme.colorScheme.errorContainer,
                MaterialTheme.colorScheme.onErrorContainer,
                stringResource(R.string.text_studio_jwt_expired),
            )

            JwtExpirationStatus.NOT_YET_VALID -> Triple(
                MaterialTheme.colorScheme.tertiaryContainer,
                MaterialTheme.colorScheme.onTertiaryContainer,
                stringResource(R.string.text_studio_jwt_not_yet_valid),
            )

            JwtExpirationStatus.NO_EXPIRY -> Triple(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                MaterialTheme.colorScheme.onSurfaceVariant,
                stringResource(R.string.text_studio_jwt_no_exp),
            )
        }

        // 3. 「解码结果」区标题 + 过期状态小标签
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.text_studio_decode_result),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            StudioBadgePill(
                text = statusText,
                containerColor = statusBg,
                contentColor = statusFg,
            )
        }

        // 4. 合并的解码结果卡片（Header + Payload）
        val headerAnnotated = remember(jwt.headerJson, palette) {
            highlightJsonAnnotated(jwt.headerJson, palette)
        }
        val payloadAnnotated = remember(jwt.payloadJson, palette) {
            highlightJsonAnnotated(jwt.payloadJson, palette)
        }
        val combinedText = remember(jwt.headerJson, jwt.payloadJson) {
            "Header:\n${jwt.headerJson}\n\nPayload:\n${jwt.payloadJson}"
        }

        StudioSectionCard(verticalSpacing = 14.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StudioBadgePill(
                        text = "Header",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    StudioCircleIconButton(
                        icon = Icons.Outlined.LineCopy,
                        contentDescription = stringResource(R.string.copy),
                        onClick = { component.copyText(jwt.headerJson) },
                    )
                }
                Text(
                    text = headerAnnotated,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 20.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StudioBadgePill(
                        text = "Payload",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    StudioCircleIconButton(
                        icon = Icons.Outlined.LineCopy,
                        contentDescription = stringResource(R.string.copy),
                        onClick = { component.copyText(jwt.payloadJson) },
                    )
                }
                Text(
                    text = payloadAnnotated,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 20.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // 5. 三颗胶囊操作按钮：签名校验 / 转时间戳 / 复制全部（多语言长文本自动换行防截断）
        val noTimestampMsg = stringResource(R.string.text_studio_jwt_no_timestamp_claim)
        val compactPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            StudioSecondaryPillButton(
                icon = Icons.Outlined.LineShield,
                label = stringResource(R.string.text_studio_jwt_verify_sig),
                containerColor = if (showVerifyPanel) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                contentColor = if (showVerifyPanel) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                contentPadding = compactPadding,
                onClick = { showVerifyPanel = !showVerifyPanel },
                modifier = Modifier.flex { grow(1f) },
            )
            StudioSecondaryPillButton(
                icon = Icons.Outlined.LineAccessTime,
                label = stringResource(R.string.text_studio_jwt_to_timestamp),
                contentPadding = compactPadding,
                onClick = {
                    val claimEpoch = jwt.claims.expiresAtEpoch
                        ?: jwt.claims.issuedAtEpoch
                        ?: jwt.claims.notBeforeEpoch
                    if (claimEpoch != null) {
                        onForwardTimestamp(claimEpoch)
                    } else {
                        AppToastHost.showToast(noTimestampMsg)
                    }
                },
                modifier = Modifier.flex { grow(1f) },
            )
            StudioSecondaryPillButton(
                icon = Icons.Outlined.LineCopy,
                label = stringResource(R.string.text_studio_copy_all),
                contentPadding = compactPadding,
                onClick = { component.copyText(combinedText) },
                modifier = Modifier.flex { grow(1f) },
            )
        }

        // 6. 可展开的 HMAC 签名校验面板
        AnimatedVisibility(visible = showVerifyPanel) {
            StudioSectionCard {
                StudioCardHeader(title = stringResource(R.string.text_studio_jwt_verify_title))
                StudioCodeEditorField(
                    state = secretState,
                    placeholder = stringResource(R.string.text_studio_jwt_secret_placeholder),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                StudioPrimaryButton(
                    icon = Icons.Outlined.LineVerified,
                    label = stringResource(R.string.text_studio_jwt_verify),
                    enabled = secretText.isNotEmpty(),
                    onClick = {
                        JwtDecoder.verifyHmac(raw, secretText)
                            .onSuccess {
                                verifyState = it
                                verifyError = null
                            }
                            .onFailure {
                                verifyState = null
                                verifyError = it.message
                            }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                StudioErrorBanner(verifyError)
            }
        }

        // 7. 底部圆点状态行（签名结果或令牌算法/过期时间摘要）
        val (dotColor, summaryLine) = when (verifyState) {
            true -> MaterialTheme.colorScheme.onPrimaryContainer to stringResource(R.string.text_studio_jwt_sig_ok)
            false -> MaterialTheme.colorScheme.error to stringResource(R.string.text_studio_jwt_sig_fail)
            null -> {
                val color = when (jwt.claims.expirationStatus) {
                    JwtExpirationStatus.VALID -> MaterialTheme.colorScheme.onPrimaryContainer
                    JwtExpirationStatus.EXPIRED -> MaterialTheme.colorScheme.error
                    JwtExpirationStatus.NOT_YET_VALID -> MaterialTheme.colorScheme.onTertiaryContainer
                    JwtExpirationStatus.NO_EXPIRY -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val text = buildString {
                    append(statusText)
                    jwt.claims.algorithm?.let { append(" · ").append(it) }
                    jwt.claims.expiresAtFormatted?.let { append(" · exp ").append(it) }
                }
                color to text
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = summaryLine,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TimestampSection(
    component: TextStudioComponent,
    state: TextStudioUiState,
    forwardedVersion: Int,
    forwardedValue: String?,
    onConsumeForwarded: () -> Unit,
) {
    val inputState = rememberTextFieldState(initialText = System.currentTimeMillis().toString())

    LaunchedEffect(forwardedVersion) {
        if (!forwardedValue.isNullOrBlank()) {
            inputState.replaceAll(forwardedValue)
            onConsumeForwarded()
        }
    }

    val pendingInject = state.pendingClipboardInject
    LaunchedEffect(pendingInject?.version) {
        if (pendingInject != null &&
            pendingInject.targetTab == TextStudioTab.PARSE &&
            pendingInject.targetParseMode == ParseToolMode.TIMESTAMP
        ) {
            inputState.replaceAll(pendingInject.text)
            component.consumeClipboardInject(pendingInject.version)
        }
    }

    StudioSectionCard {
        StudioCardHeader(title = stringResource(R.string.text_studio_parse_timestamp)) {
            StudioCircleIconButton(
                icon = Icons.Outlined.LineContentPaste,
                contentDescription = stringResource(R.string.text_studio_paste),
                onClick = { component.readClipboardText()?.let { inputState.replaceAll(it) } },
            )
            StudioCircleIconButton(
                icon = Icons.Outlined.LineClear,
                contentDescription = stringResource(R.string.clear),
                enabled = inputState.text.isNotEmpty(),
                onClick = { inputState.replaceAll("") },
            )
        }
        StudioCodeEditorField(
            state = inputState,
            placeholder = stringResource(R.string.text_studio_ts_placeholder),
            lineLimits = TextFieldLineLimits.SingleLine,
        )
    }

    StudioPrimaryButton(
        icon = Icons.Outlined.LineAccessTime,
        label = stringResource(R.string.text_studio_ts_now),
        onClick = { inputState.replaceAll(System.currentTimeMillis().toString()) },
        modifier = Modifier.fillMaxWidth(),
    )

    val raw = inputState.text.toString()
    if (raw.isBlank()) return

    val parsed = remember(raw) { TimestampParser.parse(raw) }
    parsed.onFailure { err ->
        StudioErrorBanner(err.message)
    }.onSuccess { ts ->
        StudioSectionCard(verticalSpacing = 4.dp) {
            StudioCardHeader(title = stringResource(R.string.text_studio_decode_result))
            StudioKeyValueRow(
                label = "${stringResource(R.string.text_studio_ts_local)} (${ts.zoneId})",
                value = ts.localDateTime,
                onCopy = component::copyText,
            )
            StudioKeyValueRow(label = "UTC", value = ts.utcDateTime, onCopy = component::copyText)
            StudioKeyValueRow(label = "ISO-8601", value = ts.isoUtc, onCopy = component::copyText)
            StudioKeyValueRow(
                label = stringResource(R.string.text_studio_ts_seconds),
                value = ts.epochSeconds.toString(),
                onCopy = component::copyText,
            )
            StudioKeyValueRow(
                label = stringResource(R.string.text_studio_ts_millis),
                value = ts.epochMillis.toString(),
                onCopy = component::copyText,
            )
            StudioKeyValueRow(label = "RFC-1123", value = ts.rfc1123, onCopy = component::copyText)
        }
    }
}

@Composable
private fun UrlSection(
    component: TextStudioComponent,
    state: TextStudioUiState,
) {
    val inputState = rememberTextFieldState()
    var outputText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val pendingInject = state.pendingClipboardInject
    LaunchedEffect(pendingInject?.version) {
        if (pendingInject != null &&
            pendingInject.targetTab == TextStudioTab.PARSE &&
            pendingInject.targetParseMode == ParseToolMode.URL
        ) {
            inputState.replaceAll(pendingInject.text)
            outputText = ""
            errorMessage = null
            component.consumeClipboardInject(pendingInject.version)
        }
    }

    StudioSectionCard {
        StudioCardHeader(title = "URL") {
            StudioCircleIconButton(
                icon = Icons.Outlined.LineContentPaste,
                contentDescription = stringResource(R.string.text_studio_paste),
                onClick = { component.readClipboardText()?.let { inputState.replaceAll(it) } },
            )
            StudioCircleIconButton(
                icon = Icons.Outlined.LineClear,
                contentDescription = stringResource(R.string.clear),
                enabled = inputState.text.isNotEmpty() || outputText.isNotEmpty(),
                onClick = {
                    inputState.replaceAll("")
                    outputText = ""
                    errorMessage = null
                },
            )
        }
        StudioCodeEditorField(
            state = inputState,
            placeholder = stringResource(R.string.text_studio_url_placeholder),
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 8),
        )
    }

    val hasInput = inputState.text.isNotEmpty()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StudioPrimaryButton(
            icon = Icons.Outlined.LineLink,
            label = stringResource(R.string.text_studio_url_encode),
            enabled = hasInput,
            onClick = {
                outputText = UrlCodec.encode(inputState.text.toString(), rfc3986 = true)
                errorMessage = null
            },
            modifier = Modifier.weight(1f),
        )
        StudioSecondaryPillButton(
            icon = Icons.Outlined.LineLink,
            label = stringResource(R.string.text_studio_url_decode),
            enabled = hasInput,
            onClick = {
                UrlCodec.decode(inputState.text.toString())
                    .onSuccess {
                        outputText = it
                        errorMessage = null
                    }
                    .onFailure { errorMessage = it.message }
            },
            modifier = Modifier.weight(1f),
        )
    }

    StudioErrorBanner(errorMessage)
    if (outputText.isNotEmpty()) {
        StudioResultCard(
            title = stringResource(R.string.text_studio_result),
            content = outputText,
            onCopy = { component.copyText(outputText) },
        )
    }

    val raw = inputState.text.toString()
    val parsed = remember(raw) {
        if (raw.contains("://")) UrlCodec.parse(raw).getOrNull() else null
    }
    if (parsed != null && (parsed.host.isNotEmpty() || parsed.queryParams.isNotEmpty())) {
        StudioSectionCard(verticalSpacing = 4.dp) {
            StudioCardHeader(title = stringResource(R.string.text_studio_url_components))
            if (parsed.scheme.isNotEmpty()) StudioKeyValueRow("Scheme", parsed.scheme, component::copyText)
            if (parsed.host.isNotEmpty()) StudioKeyValueRow("Host", parsed.host, component::copyText)
            parsed.port?.let { StudioKeyValueRow("Port", it.toString(), component::copyText) }
            if (parsed.path.isNotEmpty()) StudioKeyValueRow("Path", parsed.path, component::copyText)
            if (parsed.fragment.isNotEmpty()) StudioKeyValueRow("Fragment", parsed.fragment, component::copyText)
            if (parsed.queryParams.isNotEmpty()) {
                GlassSurface(
                    style = GlassStyle.Thin,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = ThemeCorners(12.dp),
                    borderWidth = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Query (${parsed.queryParams.size})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        parsed.queryParams.forEach { param ->
                            StudioKeyValueRow(param.key, param.value, component::copyText)
                        }
                    }
                }
            }
        }
    }
}
