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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.imageviewer.components

import android.Manifest
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import coil3.compose.AsyncImagePainter
import com.shifenmiao.common.ui.ImageViewerBaseScreen
import com.shifenmiao.common.ui.ViewerActionButton
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.core.R as OneBoxRes
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.wanbaohe.base.ui.page.PageIndicator
import com.wanbaohe.core.ui.utils.content.FileAccessGuidance
import com.wanbaohe.core.ui.utils.content.rememberFileAccessController
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.imageviewer.screenLogic.ImageViewerComponent
import net.engawapg.lib.zoomable.rememberZoomState
import net.engawapg.lib.zoomable.toggleScale
import net.engawapg.lib.zoomable.zoomable

private const val MaxZoomScale = 5f
private const val DoubleTapZoomScale = 2.5f

@Composable
fun ImageViewerScreen(
    imageViewerComponent: ImageViewerComponent
) {
    val images = imageViewerComponent.imageViewerInfo?.images
    val initialIndex = imageViewerComponent.imageViewerInfo?.initialIndex ?: 0

    if (images.isNullOrEmpty()) {
        LaunchedEffect(Unit) {
            imageViewerComponent.exit()
        }
        return
    }

    val immersiveModeState = rememberImmersiveModeState()
    val pagerState = rememberPagerState(initialPage = initialIndex.coerceIn(images.indices)) { images.size }
    val resolvedSources = remember(images) { mutableStateMapOf<Int, String>() }
    var selectedSource by remember(images) { mutableStateOf<String?>(null) }
    var toolsTargetUri by remember(images) { mutableStateOf<Uri?>(null) }
    var showToolsSheet by remember(images) { mutableStateOf(false) }
    val currentPage = pagerState.currentPage
    val currentSource = resolvedSources[currentPage] ?: images[currentPage]
    fun showActions(source: String) {
        if (!imageViewerComponent.isImageLoading) selectedSource = source
    }

    ImageViewerBaseScreen(
        onDismiss = imageViewerComponent::exit,
        immersiveModeState = immersiveModeState,
        title = {
            PageIndicator(
                pageCount = images.size,
                currentPage = currentPage
            )
        },
        actions = {
            ViewerActionButton(onClick = { showActions(currentSource) }) {
                Icon(
                    imageVector = Icons.Outlined.LineMore,
                    contentDescription = stringResource(OneBoxRes.string.card_more_actions),
                )
            }
        }
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            key = { images[it] },
            beyondViewportPageCount = 1
        ) { index ->
            ZoomableImagePage(
                imageUrl = images[index],
                onTap = { immersiveModeState.toggle() },
                onLongPress = ::showActions,
                onSourceResolved = { resolvedSources[index] = it },
            )
        }
        if (imageViewerComponent.isImageLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }
    }

    ImageActionsSheet(
        visible = selectedSource != null,
        source = selectedSource ?: currentSource,
        onDismiss = { selectedSource = null },
        onDownload = imageViewerComponent::downloadImage,
        onEdit = imageViewerComponent::editImage,
        onOpenTools = { source ->
            toolsTargetUri = source.toUri()
            showToolsSheet = true
        },
        onShare = imageViewerComponent::shareImage,
        onSetWallpaper = imageViewerComponent::setWallpaper,
        onSetAppTheme = imageViewerComponent::setAppTheme,
    )

    toolsTargetUri?.let { targetUri ->
        ProcessImagesPreferenceSheet(
            uris = listOf(targetUri),
            visible = showToolsSheet,
            onDismiss = { showToolsSheet = false },
            onNavigate = imageViewerComponent::navigateTo,
        )
    }
}

@Composable
private fun ZoomableImagePage(
    imageUrl: String,
    onTap: () -> Unit,
    onLongPress: (String) -> Unit,
    onSourceResolved: (String) -> Unit,
) {
    val zoomState = rememberZoomState(maxScale = MaxZoomScale)
    var isLoading by remember { mutableStateOf(true) }
    var isError by remember { mutableStateOf(false) }

    // file:// 直开无权限时走统一授权引导(媒体权限 / SAF 文件夹,含已授权静默恢复)
    val accessController = rememberFileAccessController(
        uriString = imageUrl,
        isLoadFailed = isError,
        mediaReadPermission = Manifest.permission.READ_MEDIA_IMAGES
    )

    val source = accessController.effectiveUriString
    LaunchedEffect(source) {
        if (source != imageUrl) onSourceResolved(source)
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        key(accessController.retrySignal) {
            Picture(
                model = source,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                shape = RectangleShape,
                showTransparencyChecker = false,
                shimmerEnabled = false,
                crossfadeEnabled = true,
                modifier = Modifier
                    .fillMaxSize()
                    .imageLongPress(source, onLongPress)
                    .zoomable(
                        zoomState = zoomState,
                        onTap = { onTap() },
                        onDoubleTap = { position ->
                            zoomState.toggleScale(
                                targetScale = DoubleTapZoomScale,
                                position = position
                            )
                        }
                    ),
                onState = { state ->
                    isLoading = state is AsyncImagePainter.State.Loading
                    isError = state is AsyncImagePainter.State.Error
                }
            )
        }

        AnimatedVisibility(
            visible = isLoading,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        AnimatedVisibility(
            visible = isError,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            when {
                // 静默检查已持久化的授权,期间不闪错误图标
                accessController.isCheckingPersistedGrants -> Unit
                accessController.isGuidanceVisible -> FileAccessGuidance(accessController)
                else -> {
                    Icon(
                        imageVector = Icons.Outlined.LineError,
                        contentDescription = stringResource(OneBoxRes.string.viewer_error_generic),
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}

// 只观察单指静止长按，翻页、双击和缩放由 Pager 与 zoomable 处理。
private fun Modifier.imageLongPress(source: String, onLongPress: (String) -> Unit) =
    pointerInput(source) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val cancelled = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Final).changes.singleOrNull() ?: break
                    if (!change.pressed || change.isConsumed || change.id != down.id) break
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                }
            }
            if (cancelled == null) onLongPress(source)
        }
    }
