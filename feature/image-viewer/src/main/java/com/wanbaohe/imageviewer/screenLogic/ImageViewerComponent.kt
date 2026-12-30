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

package com.wanbaohe.imageviewer.screenLogic

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import androidx.core.net.toUri
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.model.image.ImageViewerInfo
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.settings.domain.ThemeSettingService
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.SaveSuccessNotifier
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.imageviewer.data.ViewerImageService
import dagger.Lazy
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private const val DOWNLOAD_SUBDIR = "Wanbaohe"
private const val DOWNLOAD_WATCH_INTERVAL_MS = 500L
private const val DOWNLOAD_WATCH_TIMEOUT_MS = 120_000L

class ImageViewerComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val imageViewerInfo: ImageViewerInfo?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted private val onNavigate: (Screen) -> Unit,
    @ApplicationContext private val applicationContext: Context,
    private val imageService: ViewerImageService,
    private val themeService: Lazy<ThemeSettingService>,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    fun shareImage(source: String) = prepareImage { imageService.share(source) }

    fun setWallpaper(source: String) = prepareImage { imageService.openWallpaperPreview(source) }

    fun setAppTheme(source: String) = prepareImage {
        themeService.get().createAndApplyImageTheme(source)
        onNavigate(Screen.ThemeSettings)
    }

    private fun prepareImage(action: suspend () -> Unit) {
        if (isImageLoading) return
        _isImageLoading.value = true
        componentScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                AppToastHost.showFailureToast(R.string.something_went_wrong)
            } finally {
                _isImageLoading.value = false
            }
        }
    }

    fun exit() {
        onGoBack()
    }

    /**
     * 跳图层创作编辑当前图片(仅本地图片入口会调到这,网络图先下载)
     */
    fun editImage(imageUrl: String) {
        onNavigate(Screen.MarkupLayers(imageUrl.toUri()))
    }

    fun navigateTo(screen: Screen) {
        onNavigate(screen)
    }

    fun downloadImage(imageUrl: String) {
        componentScope.launch(ioDispatcher) {
            val downloadManager =
                applicationContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val fileName: String
            val downloadId: Long
            try {
                fileName = imageService.fileName(imageUrl)

                val request = DownloadManager.Request(imageUrl.toUri())
                    .setTitle(fileName)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_PICTURES,
                        "$DOWNLOAD_SUBDIR/$fileName"
                    )

                downloadId = downloadManager.enqueue(request)

                AppToastHost.showToast(applicationContext.getString(R.string.download_started))
            } catch (e: Exception) {
                AppToastHost.showFailureToast(e)
                return@launch
            }

            watchDownload(downloadManager, downloadId, fileName)
        }
    }

    /**
     * 轮询 DownloadManager 直到下载结束:成功走标准保存成功提示管线
     * (带「打开」按钮的 toast + 撒花 + ActivityLog),失败弹错误 toast。
     * 组件销毁时 componentScope 取消,轮询随 delay 自然终止。
     */
    private suspend fun watchDownload(
        downloadManager: DownloadManager,
        downloadId: Long,
        fileName: String
    ) {
        val deadline = System.currentTimeMillis() + DOWNLOAD_WATCH_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            val status = runCatching {
                downloadManager.query(DownloadManager.Query().setFilterById(downloadId))
                    ?.use { cursor ->
                        if (!cursor.moveToFirst()) return@use null
                        val index = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        if (index >= 0) cursor.getInt(index) else null
                    }
            }.getOrNull()

            when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    SaveSuccessNotifier.notifyFileSaved(
                        fileUri = downloadManager.getUriForDownloadedFile(downloadId)
                            ?.toString().orEmpty(),
                        fileName = fileName,
                        savingPath = "${Environment.DIRECTORY_PICTURES}/$DOWNLOAD_SUBDIR"
                    )
                    return
                }

                DownloadManager.STATUS_FAILED -> {
                    AppToastHost.showFailureToast(R.string.something_went_wrong)
                    return
                }
            }
            delay(DOWNLOAD_WATCH_INTERVAL_MS)
        }
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            imageViewerInfo: ImageViewerInfo?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): ImageViewerComponent
    }
}
