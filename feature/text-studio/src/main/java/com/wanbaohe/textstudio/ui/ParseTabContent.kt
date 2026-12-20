/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.textstudio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLink
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVerified
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWarning
import com.wanbaohe.core.text.codec.JwtDecoder
import com.wanbaohe.core.text.codec.JwtExpirationStatus
import com.wanbaohe.core.text.codec.TimestampParser
import com.wanbaohe.core.text.codec.UrlCodec
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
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

    DataSelector(
        value = mode,
        onValueChange = { mode = it },
        entries = ParseToolMode.entries,
        title = null,
        titleIcon = null,
        itemContentText = {
            when (it) {
                ParseToolMode.JWT -> jwtLabel
                ParseToolMode.TIMESTAMP -> tsLabel
                ParseToolMode.URL -> urlLabel
            }
        },
        canExpand = false,
        wrapItems = true,
        behaveAsContainer = false,
        contentPadding = PaddingValues(0.dp),
    )

    subHolder.SaveableStateProvider(mode.name) {
        when (mode) {
            ParseToolMode.JWT -> JwtSection(component, state)
            ParseToolMode.TIMESTAMP -> TimestampSection(component, state)
            ParseToolMode.URL -> UrlSection(component, state)
        }
    }
}

@Composable
private fun JwtSection(
    component: TextStudioComponent,
    state: TextStudioUiState,
) {
    val tokenState = rememberTextFieldState()
    val secretState = rememberTextFieldState()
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

    GlassOutlinedTextField(
        state = tokenState,
        label = { Text(stringResource(R.string.text_studio_jwt_placeholder)) },
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 8),
        modifier = Modifier.fillMaxWidth(),
    )

    StudioActionFlexRow {
        GlassTonalButton(onClick = {
            component.readClipboardText()?.let { tokenState.replaceAll(it) }
        }) {
            StudioButtonContent(Icons.Outlined.LineContentPaste, stringResource(R.string.text_studio_paste))
        }
        GlassTonalButton(
            onClick = { tokenState.replaceAll("") },
            enabled = tokenState.text.isNotEmpty(),
        ) {
            StudioButtonContent(Icons.Outlined.LineClear, stringResource(R.string.clear))
        }
    }

    if (raw.isBlank()) return

    val decodedResult = remember(raw) { JwtDecoder.decode(raw) }
    decodedResult.onFailure { err ->
        StudioErrorBanner(err.message)
    }.onSuccess { jwt ->
        val (badgeColor, badgeOnColor, badgeIcon, badgeText) = when (jwt.claims.expirationStatus) {
            JwtExpirationStatus.VALID -> Quadruple(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
                Icons.Outlined.LineCheckCircleOutline,
                stringResource(R.string.text_studio_jwt_valid),
            )

            JwtExpirationStatus.EXPIRED -> Quadruple(
                MaterialTheme.colorScheme.errorContainer,
                MaterialTheme.colorScheme.onErrorContainer,
                Icons.Outlined.LineWarning,
                stringResource(R.string.text_studio_jwt_expired),
            )

            JwtExpirationStatus.NOT_YET_VALID -> Quadruple(
                MaterialTheme.colorScheme.tertiaryContainer,
                MaterialTheme.colorScheme.onTertiaryContainer,
                Icons.Outlined.LineWarning,
                stringResource(R.string.text_studio_jwt_not_yet_valid),
            )

            JwtExpirationStatus.NO_EXPIRY -> Quadruple(
                MaterialTheme.colorScheme.surfaceContainer,
                MaterialTheme.colorScheme.onSurfaceVariant,
                Icons.Outlined.LineAccessTime,
                stringResource(R.string.text_studio_jwt_no_exp),
            )
        }

        GlassSurface(
            style = GlassStyle.Regular,
            color = badgeColor,
            shape = ThemeCorners(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(badgeIcon, contentDescription = null, tint = badgeOnColor, modifier = Modifier.size(18.dp))
                Text(
                    text = buildString {
                        append(badgeText)
                        jwt.claims.algorithm?.let { append(" · ").append(it) }
                        jwt.claims.expiresAtFormatted?.let { append(" · exp ").append(it) }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = badgeOnColor,
                )
            }
        }

        StudioResultCard(
            title = "Header",
            content = jwt.headerJson,
            onCopy = { component.copyText(jwt.headerJson) },
        )
        StudioResultCard(
            title = "Payload",
            content = jwt.payloadJson,
            onCopy = { component.copyText(jwt.payloadJson) },
        )

        GlassCard(style = GlassStyle.Regular, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.text_studio_jwt_verify_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                GlassOutlinedTextField(
                    state = secretState,
                    label = { Text(stringResource(R.string.text_studio_jwt_secret_placeholder)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                StudioActionFlexRow {
                    GlassButton(
                        onClick = {
                            val res = JwtDecoder.verifyHmac(raw, secretText)
                            res.onSuccess {
                                verifyState = it
                                verifyError = null
                            }.onFailure {
                                verifyState = null
                                verifyError = it.message
                            }
                        },
                        enabled = secretText.isNotEmpty(),
                    ) {
                        StudioButtonContent(Icons.Outlined.LineVerified, stringResource(R.string.text_studio_jwt_verify))
                    }
                }
                StudioErrorBanner(verifyError)
                verifyState?.let { matched ->
                    Text(
                        text = stringResource(
                            if (matched) R.string.text_studio_jwt_sig_ok else R.string.text_studio_jwt_sig_fail
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (matched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimestampSection(
    component: TextStudioComponent,
    state: TextStudioUiState,
) {
    val inputState = rememberTextFieldState(initialText = System.currentTimeMillis().toString())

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

    GlassOutlinedTextField(
        state = inputState,
        label = { Text(stringResource(R.string.text_studio_ts_placeholder)) },
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier = Modifier.fillMaxWidth(),
    )

    StudioActionFlexRow {
        GlassButton(onClick = { inputState.replaceAll(System.currentTimeMillis().toString()) }) {
            StudioButtonContent(Icons.Outlined.LineAccessTime, stringResource(R.string.text_studio_ts_now))
        }
        GlassTonalButton(onClick = { component.readClipboardText()?.let { inputState.replaceAll(it) } }) {
            StudioButtonContent(Icons.Outlined.LineContentPaste, stringResource(R.string.text_studio_paste))
        }
        GlassTonalButton(
            onClick = { inputState.replaceAll("") },
            enabled = inputState.text.isNotEmpty(),
        ) {
            StudioButtonContent(Icons.Outlined.LineClear, stringResource(R.string.clear))
        }
    }

    val raw = inputState.text.toString()
    if (raw.isBlank()) return

    val parsed = remember(raw) { TimestampParser.parse(raw) }
    parsed.onFailure { err ->
        StudioErrorBanner(err.message)
    }.onSuccess { ts ->
        GlassCard(style = GlassStyle.Regular, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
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

    GlassOutlinedTextField(
        state = inputState,
        label = { Text(stringResource(R.string.text_studio_url_placeholder)) },
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 8),
        modifier = Modifier.fillMaxWidth(),
    )

    StudioActionFlexRow {
        GlassButton(
            onClick = {
                outputText = UrlCodec.encode(inputState.text.toString(), rfc3986 = true)
                errorMessage = null
            },
            enabled = inputState.text.isNotEmpty(),
        ) {
            StudioButtonContent(Icons.Outlined.LineLink, stringResource(R.string.text_studio_url_encode))
        }
        GlassTonalButton(
            onClick = {
                UrlCodec.decode(inputState.text.toString())
                    .onSuccess {
                        outputText = it
                        errorMessage = null
                    }
                    .onFailure { errorMessage = it.message }
            },
            enabled = inputState.text.isNotEmpty(),
        ) {
            StudioButtonContent(Icons.Outlined.LineLink, stringResource(R.string.text_studio_url_decode))
        }
        GlassTonalButton(onClick = { component.readClipboardText()?.let { inputState.replaceAll(it) } }) {
            StudioButtonContent(Icons.Outlined.LineContentPaste, stringResource(R.string.text_studio_paste))
        }
        GlassTonalButton(
            onClick = {
                inputState.replaceAll("")
                outputText = ""
                errorMessage = null
            },
            enabled = inputState.text.isNotEmpty() || outputText.isNotEmpty(),
        ) {
            StudioButtonContent(Icons.Outlined.LineClear, stringResource(R.string.clear))
        }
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
        GlassCard(style = GlassStyle.Regular, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.text_studio_url_components),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (parsed.scheme.isNotEmpty()) StudioKeyValueRow("Scheme", parsed.scheme, component::copyText)
                if (parsed.host.isNotEmpty()) StudioKeyValueRow("Host", parsed.host, component::copyText)
                parsed.port?.let { StudioKeyValueRow("Port", it.toString(), component::copyText) }
                if (parsed.path.isNotEmpty()) StudioKeyValueRow("Path", parsed.path, component::copyText)
                if (parsed.fragment.isNotEmpty()) StudioKeyValueRow("Fragment", parsed.fragment, component::copyText)
                if (parsed.queryParams.isNotEmpty()) {
                    Text(
                        text = "Query (${parsed.queryParams.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    parsed.queryParams.forEach { param ->
                        StudioKeyValueRow(param.key, param.value, component::copyText)
                    }
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
