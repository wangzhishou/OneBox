package com.wanbaohe.express.screen

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSearchTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmarkBorder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.wanbaohe.express.R
import com.wanbaohe.express.component.ExpressRouterComponent
import com.wanbaohe.express.component.ExpressUiState
import com.wanbaohe.express.model.ExpressCarrierCatalog
import com.wanbaohe.express.model.ExpressHistorySummaryItem
import com.wanbaohe.express.model.ExpressStatusMapper

@Composable
fun ExpressSheets(
    component: ExpressRouterComponent,
    uiState: ExpressUiState,
) {
    CarrierPickerSheet(component = component, uiState = uiState)
    PhoneTailSheet(component = component, uiState = uiState)
    NoteEditSheet(component = component, uiState = uiState)
    ParcelActionSheet(component = component, uiState = uiState)
}

@Composable
private fun CarrierPickerSheet(
    component: ExpressRouterComponent,
    uiState: ExpressUiState,
) {
    val searchState = rememberTextFieldState()
    LaunchedEffect(uiState.carrierSheetVisible) {
        if (uiState.carrierSheetVisible) searchState.clearText()
    }
    val query = searchState.text.toString()
    val codes = remember(query) {
        listOf("") + ExpressCarrierCatalog.search(query).map { it.code }
    }

    EnhancedModalBottomSheet(
        visible = uiState.carrierSheetVisible,
        onDismiss = { _ -> component.dismissCarrierSheet() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp).imePadding(),
        ) {
            Text(
                text = stringResource(R.string.express_select_carrier_title),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Spacer(Modifier.height(12.dp))
            GlassSearchTextField(
                state = searchState,
                placeholder = stringResource(R.string.express_carrier_search_hint),
                style = GlassStyle.Thin,
            )
            Spacer(Modifier.height(12.dp))
            DataSelector(
                value = uiState.manualCom.orEmpty(),
                onValueChange = { code -> component.selectCarrier(code.ifEmpty { null }) },
                entries = codes,
                title = null,
                titleIcon = null,
                itemContentText = { code ->
                    if (code.isEmpty()) {
                        stringResource(R.string.express_auto_carrier)
                    } else {
                        val info = ExpressCarrierCatalog.byCode(code)
                        if (info != null) stringResource(info.nameRes) else code.uppercase()
                    }
                },
                wrapItems = true,
                canExpand = false,
                behaveAsContainer = false,
                contentPadding = PaddingValues(0.dp),
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun PhoneTailSheet(
    component: ExpressRouterComponent,
    uiState: ExpressUiState,
) {
    val phoneState = rememberTextFieldState()
    var localError by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.phoneSheetVisible) {
        if (uiState.phoneSheetVisible) {
            phoneState.clearText()
            localError = false
        }
    }

    EnhancedModalBottomSheet(
        visible = uiState.phoneSheetVisible,
        onDismiss = { _ -> component.dismissPhoneSheet() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp).imePadding(),
        ) {
            Text(
                text = stringResource(R.string.express_phone_sheet_title),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.express_phone_sheet_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            GlassOutlinedTextField(
                state = phoneState,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(stringResource(R.string.express_phone_input_hint))
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                lineLimits = TextFieldLineLimits.SingleLine,
                isError = localError,
                supportingText = if (localError) {
                    { Text(stringResource(R.string.express_phone_invalid_hint)) }
                } else {
                    null
                },
                shape = ThemeCorners(14.dp),
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassTonalButton(
                    onClick = component::dismissPhoneSheet,
                    enabled = !uiState.isQuerying,
                    elevation = null,
                    borderWidth = 0.dp,
                ) {
                    Text(stringResource(R.string.express_cancel))
                }
                Spacer(Modifier.width(10.dp))
                GlassButton(
                    onClick = {
                        val ok = component.submitPhoneFromSheet(phoneState.text.toString())
                        localError = !ok
                    },
                    enabled = !uiState.isQuerying,
                    borderWidth = 0.dp,
                ) {
                    if (uiState.isQuerying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    } else {
                        Text(stringResource(R.string.express_phone_confirm_query))
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteEditSheet(
    component: ExpressRouterComponent,
    uiState: ExpressUiState,
) {
    var lastId by remember { mutableStateOf("") }
    LaunchedEffect(uiState.noteTargetId) {
        if (uiState.noteTargetId != null) lastId = uiState.noteTargetId
    }
    val currentAlias = uiState.history.firstOrNull { it.id == lastId }?.alias
        ?: uiState.detail?.takeIf { it.id == lastId }?.alias
        .orEmpty()
    val noteState = remember(lastId) { TextFieldState(initialText = currentAlias) }

    EnhancedModalBottomSheet(
        visible = uiState.noteTargetId != null,
        onDismiss = { _ -> component.dismissNoteSheet() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp).imePadding(),
        ) {
            Text(
                text = stringResource(R.string.express_note_sheet_title),
                style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Spacer(Modifier.height(12.dp))
            GlassOutlinedTextField(
                state = noteState,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.express_note_input_hint)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = ThemeCorners(14.dp),
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                GlassTonalButton(
                    onClick = { component.dismissNoteSheet() },
                    elevation = null,
                    borderWidth = 0.dp,
                ) {
                    Text(stringResource(R.string.express_cancel))
                }
                Spacer(Modifier.width(10.dp))
                GlassButton(
                    onClick = { component.saveAlias(lastId, noteState.text.toString()) },
                    enabled = lastId.isNotEmpty(),
                    borderWidth = 0.dp,
                ) {
                    Text(stringResource(R.string.express_save_action))
                }
            }
        }
    }
}

@Composable
private fun ParcelActionSheet(
    component: ExpressRouterComponent,
    uiState: ExpressUiState,
) {
    var lastId by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.actionTargetId) {
        if (uiState.actionTargetId != null) {
            lastId = uiState.actionTargetId
            confirmDelete = false
        }
    }
    val item: ExpressHistorySummaryItem? = uiState.history.firstOrNull { it.id == lastId }
    val detail = uiState.detail?.takeIf { it.id == lastId }

    EnhancedModalBottomSheet(
        visible = uiState.actionTargetId != null,
        onDismiss = { _ -> component.closeActionSheet() },
    ) {
        val copyLabel: String? = item?.num ?: detail?.num
        val isPinned = item?.isPinned ?: detail?.isPinned ?: false
        val context = LocalContext.current
        val clipboard = LocalClipboard.current
        val coroutineScope = rememberCoroutineScope()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp).imePadding(),
        ) {
            Text(
                text = item?.alias?.takeIf { it.isNotBlank() }
                    ?: detail?.alias?.takeIf { it.isNotBlank() }
                    ?: copyLabel.orEmpty(),
                style = MaterialTheme.typography.titleMediumEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))

            if (copyLabel != null) {
                ActionRow(
                    icon = Icons.Outlined.LineCopy,
                    text = stringResource(R.string.express_action_copy_num),
                    onClick = {
                        coroutineScope.launch {
                            clipboard.setClipEntry(
                                ClipEntry(android.content.ClipData.newPlainText("tracking_number", copyLabel))
                            )
                        }
                        component.closeActionSheet()
                        com.wanbaohe.core.ui.utils.helper.AppToastHost.showToast(R.string.express_copied)
                    },
                )
                ActionRow(
                    icon = Icons.Outlined.LineBookmarkBorder,
                    text = stringResource(
                        if (isPinned) R.string.express_action_unpin else R.string.express_action_pin
                    ),
                    onClick = {
                        component.togglePinById(lastId, isPinned)
                        component.closeActionSheet()
                    },
                )
                ActionRow(
                    icon = Icons.Outlined.LineNote,
                    text = stringResource(R.string.express_action_edit_note),
                    onClick = { component.openNoteEditor(lastId) },
                )
                ActionRow(
                    icon = Icons.Outlined.LineShare,
                    text = stringResource(R.string.express_action_share),
                    onClick = {
                        val num = copyLabel
                        val snippet = item?.latestContext ?: detail?.latestContext.orEmpty()
                        val status = detail?.let {
                            context.getString(ExpressStatusMapper.labelRes(it.state, it.latestTraceStatusCode, it.isCheck))
                        }.orEmpty()
                        val body = buildString {
                            append(num)
                            if (status.isNotBlank()) append("\n").append(status)
                            if (snippet.isNotBlank()) append("\n").append(snippet)
                        }
                        runCatching {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, body)
                            }
                            context.startActivity(Intent.createChooser(send, null))
                        }
                        component.closeActionSheet()
                    },
                )
            }

            ActionRow(
                icon = Icons.Outlined.LineDeleteOutline,
                text = stringResource(
                    if (confirmDelete) R.string.express_delete_confirm_again
                    else R.string.express_action_delete
                ),
                isDestructive = true,
                onClick = {
                    if (confirmDelete) {
                        component.deleteItem(lastId)
                    } else {
                        confirmDelete = true
                    }
                },
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    onClick: () -> Unit,
    isDestructive: Boolean = false,
) {
    val contentColor = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    GlassSurface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        style = GlassStyle.Thin,
        shape = ThemeCorners(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor,
            )
        }
    }
}
