/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2025 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.t8rin.imagetoolbox.feature.media_picker.presentation.components

import android.Manifest
import android.net.Uri
import android.os.Build
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.model.event.PermissionRationale
import com.shifenmiao.model.event.PermissionRequest
import com.shifenmiao.model.remote.CanShowPermission
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoLibrary
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.t8rin.imagetoolbox.feature.media_picker.domain.model.AllowedMedia
import com.t8rin.imagetoolbox.feature.media_picker.presentation.screenLogic.MediaPickerComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.permission.PermissionUtils.askUserToRequestPermissionExplicitly
import com.wanbaohe.core.ui.utils.permission.PermissionUtils.hasMediaImagesAccess
import com.wanbaohe.core.ui.utils.permission.PermissionUtils.isPartialMediaImagesAccess
import com.wanbaohe.core.ui.utils.permission.PermissionUtils.markPermissionRequested
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.utils.provider.rememberCurrentLifecycleEvent
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBar
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.core.ui.widget.text.marquee
import java.util.Locale

@Composable
fun MediaPickerRootContentEmbeddable(
    component: MediaPickerComponent,
    onPicked: (List<Uri>) -> Unit,
    modifier: Modifier = Modifier,
    allowedMedia: AllowedMedia = AllowedMedia.Photos(null),
    allowMultiple: Boolean = true,
    title: String? = null,
    onBack: (() -> Unit)? = null
) {
    val context = LocalComponentActivity.current

    val requiredPermissions = remember {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> listOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> listOf(
                Manifest.permission.READ_MEDIA_IMAGES
            )

            else -> listOf(
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
        }
    }

    var isPermissionAllowed by remember {
        mutableStateOf(context.hasMediaImagesAccess())
    }
    var isPartialAccess by remember {
        mutableStateOf(context.isPartialMediaImagesAccess())
    }
    // 遵循 ContextUtils 约定：不在进入页时仅凭历史标记就提前锁死“前往设置”，
    // 始终先真实发起一次系统请求，仅当系统回调确认不再弹框且仍未获权时再切换为去设置引导。
    var isPermissionPermanentlyDenied by remember {
        mutableStateOf(false)
    }
    var initializedMedia by remember {
        mutableStateOf(false)
    }
    // MediaPickerActivity 是独立 Activity（非 AppActivity），
    // 不能把用途说明弹窗发到 AppEventBus 让后台的 AppActivity 渲染，必须在当前窗口内自闭环。
    var pendingRationalePermissions by remember {
        mutableStateOf<List<String>?>(null)
    }

    fun syncPermissionState(forceRefresh: Boolean) {
        val allowed = context.hasMediaImagesAccess()
        val partial = context.isPartialMediaImagesAccess()
        val stateChanged = allowed != isPermissionAllowed || partial != isPartialAccess
        isPermissionAllowed = allowed
        isPartialAccess = partial
        if (allowed) {
            isPermissionPermanentlyDenied = false
            if (forceRefresh || stateChanged || !initializedMedia) {
                initializedMedia = true
                component.init(allowedMedia)
            }
        }
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val allowed = context.hasMediaImagesAccess()
        syncPermissionState(forceRefresh = true)
        if (!allowed) {
            isPermissionPermanentlyDenied = requiredPermissions.none { permission ->
                ActivityCompat.shouldShowRequestPermissionRationale(context, permission)
            }
        }
    }

    val systemPhotoPickerSingle = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.takeIf { it != Uri.EMPTY }?.let { onPicked(listOf(it)) }
    }
    val systemPhotoPickerMultiple = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        uris.takeIf { it.isNotEmpty() }?.let(onPicked)
    }
    val fallbackDocumentSingle = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.takeIf { it != Uri.EMPTY }?.let { onPicked(listOf(it)) }
    }
    val fallbackDocumentMultiple = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.takeIf { it.isNotEmpty() }?.let(onPicked)
    }

    fun launchSystemPicker() {
        val normalizedPhotoMime = (allowedMedia as? AllowedMedia.Photos)
            ?.ext
            ?.takeIf { it.isNotBlank() && it != "*" }
            ?.let { ext ->
                MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(ext.trimStart('.').lowercase(Locale.ROOT))
                    ?.takeIf { it.startsWith("image/") }
            }
        val visualType = when (allowedMedia) {
            is AllowedMedia.Photos -> normalizedPhotoMime
                ?.let { ActivityResultContracts.PickVisualMedia.SingleMimeType(it) }
                ?: ActivityResultContracts.PickVisualMedia.ImageOnly

            AllowedMedia.Videos -> ActivityResultContracts.PickVisualMedia.VideoOnly
            AllowedMedia.Both -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
        }
        val request = PickVisualMediaRequest(visualType)
        runCatching {
            if (allowMultiple) {
                systemPhotoPickerMultiple.launch(request)
            } else {
                systemPhotoPickerSingle.launch(request)
            }
        }.onFailure {
            val mimeTypes = when (allowedMedia) {
                is AllowedMedia.Photos -> arrayOf(normalizedPhotoMime ?: "image/*")
                AllowedMedia.Videos -> arrayOf("video/*")
                AllowedMedia.Both -> arrayOf("image/*", "video/*")
            }
            runCatching {
                if (allowMultiple) {
                    fallbackDocumentMultiple.launch(mimeTypes)
                } else {
                    fallbackDocumentSingle.launch(mimeTypes)
                }
            }.onFailure(AppToastHost::handleFileSystemFailure)
        }
    }

    fun launchPermissionRequest(permissions: List<String>) {
        permissions.forEach { context.markPermissionRequested(it) }
        mediaPermissionLauncher.launch(permissions.toTypedArray())
    }

    fun requestMediaPermissions(
        permissions: List<String>,
        skipRationale: Boolean = false
    ) {
        if (!skipRationale && CanShowPermission.getConfigByFlavor().canShow) {
            pendingRationalePermissions = permissions
        } else {
            launchPermissionRequest(permissions)
        }
    }

    val managePartialAccess: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // 用户已在部分授权态下主动点击「选择更多」，页面内已清晰展示当前权限状态，
            // 直接拉起 Android 14+ 系统选图管理面板，避免额外弹窗打断。
            requestMediaPermissions(
                permissions = listOf(
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                ),
                skipRationale = true,
            )
        }
    }

    // 仅在 ON_RESUME 时静默同步权限（避免 ON_CREATE/ON_START/ON_PAUSE/ON_STOP 重复触发加载与闪烁）
    val lifecycleEvent = rememberCurrentLifecycleEvent()
    LaunchedEffect(lifecycleEvent) {
        if (lifecycleEvent == Lifecycle.Event.ON_RESUME) {
            syncPermissionState(forceRefresh = false)
        }
    }

    pendingRationalePermissions?.let { permissions ->
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { pendingRationalePermissions = null },
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            ),
            title = {
                Text(
                    text = PermissionRationale.title(
                        context = context,
                        // 使用 PermissionRequest.ALL 让 PermissionRationale 按实际申请的媒体权限推导专用文案，
                        // 避免 STORAGE 枚举写死的“修改存储权限/保存文件”文案误导用户与合规审核。
                        permissionRequest = PermissionRequest.ALL,
                        permissions = permissions
                    )
                )
            },
            text = {
                Text(
                    text = PermissionRationale.description(
                        context = context,
                        permissionRequest = PermissionRequest.ALL,
                        permissions = permissions
                    )
                )
            },
            confirmButton = {
                OnePrimaryButton(
                    text = stringResource(CoreR.string.button_request_permission),
                    onClick = {
                        pendingRationalePermissions = null
                        launchPermissionRequest(permissions)
                    }
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(CoreR.string.button_cancel),
                    onClick = { pendingRationalePermissions = null }
                )
            }
        )
    }

    val content: @Composable (PaddingValues) -> Unit = {
        AnimatedContent(
            targetState = isPermissionAllowed,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = it.calculateTopPadding())
        ) { havePermissions ->
            if (havePermissions) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MediaPickerHavePermissions(
                        allowedMedia = allowedMedia,
                        allowMultiple = allowMultiple,
                        component = component,
                        onPicked = onPicked,
                        isPartialAccess = isPartialAccess,
                        onManagePartialAccess = managePartialAccess,
                        onUseSystemPicker = ::launchSystemPicker,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GlassSurface(
                        style = GlassStyle.Regular,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        borderWidth = 0.dp,
                        shape = ShapeDefaults.extraLarge,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineImage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(20.dp)
                                .size(48.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(id = R.string.no_permissions),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(id = CoreR.string.media_picker_no_permission_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    GlassTonalButton(
                        onClick = {
                            if (isPermissionPermanentlyDenied) {
                                context.askUserToRequestPermissionExplicitly()
                            } else {
                                requestMediaPermissions(requiredPermissions)
                            }
                        },
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = GlassStyle.Medium,
                        borderWidth = 0.dp,
                    ) {
                        Icon(
                            imageVector = if (isPermissionPermanentlyDenied) {
                                Icons.Outlined.LineSettings
                            } else {
                                Icons.Outlined.LineShield
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                id = if (isPermissionPermanentlyDenied) {
                                    CoreR.string.media_picker_open_settings
                                } else {
                                    R.string.request
                                }
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    GlassTonalButton(
                        onClick = ::launchSystemPicker,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        style = GlassStyle.Regular,
                        borderWidth = 0.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LinePhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = CoreR.string.media_picker_use_system_picker)
                        )
                    }
                }
            }
        }
    }

    Box(modifier = modifier) {
        if (onBack == null) {
            content(PaddingValues())
        } else {
            Scaffold(
                topBar = {
                    EnhancedTopAppBar(
                        title = {
                            Text(
                                text = title?.takeIf { it.isNotBlank() } ?: if (allowMultiple) {
                                    stringResource(R.string.pick_multiple_media)
                                } else {
                                    stringResource(R.string.pick_single_media)
                                },
                                modifier = Modifier.marquee()
                            )
                        },
                        navigationIcon = {
                            GlassIconButton(
                                onClick = onBack,
                                showBackground = false
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineChevronLeft,
                                    contentDescription = stringResource(R.string.close)
                                )
                            }
                        },
                        actions = {
                        },
                        drawHorizontalStroke = component.albumsState.collectAsState().value.albums.size <= 1
                    )
                },
                content = content
            )
        }
    }
}