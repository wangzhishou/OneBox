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

package com.wanbaohe.camera

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import com.wanbaohe.core.crop.CropBitmapRenderer
import com.wanbaohe.core.crop.model.CropAspectPreset
import com.wanbaohe.core.crop.model.CropCapabilities
import com.wanbaohe.core.crop.model.CropSpec
import com.wanbaohe.core.crop.model.NormalizedRect
import com.wanbaohe.core.crop.ui.UnifiedCropEditor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun PhotoEditScreen(
    bitmap: Bitmap,
    aspectRatio: CameraAspectRatio,
    isProcessing: Boolean,
    onCropStart: () -> Unit,
    onCropped: (Bitmap) -> Unit,
    onError: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val initialSpec = remember(bitmap, aspectRatio) {
        val ratio = aspectRatio.value
        if (ratio == null || aspectRatio == CameraAspectRatio.FREE ||
            aspectRatio == CameraAspectRatio.ORIGINAL || aspectRatio == CameraAspectRatio.FULL_SCREEN
        ) {
            CropSpec()
        } else {
            val containerAspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
            val width: Float
            val height: Float
            if (ratio <= containerAspect) {
                height = 1f
                width = ratio / containerAspect
            } else {
                width = 1f
                height = containerAspect / ratio
            }
            CropSpec(
                aspectRatio = ratio,
                cropRect = NormalizedRect(
                    left = (1f - width) / 2f,
                    top = (1f - height) / 2f,
                    right = (1f + width) / 2f,
                    bottom = (1f + height) / 2f,
                ),
            )
        }
    }
    val capabilities = remember {
        CropCapabilities(
            enableAspectRatio = true,
            enableRotateFlip = true,
            enableMask = false,
            enableFreeCorners = false,
            aspectRatioPresets = listOf(
                CropAspectPreset.Free,
                CropAspectPreset("1:1", 1f),
                CropAspectPreset("4:3", 4f / 3f),
                CropAspectPreset("16:9", 16f / 9f),
                CropAspectPreset("9:16", 9f / 16f),
            ),
        )
    }

    UnifiedCropEditor(
        bitmap = bitmap,
        initialSpec = initialSpec,
        capabilities = capabilities,
        title = stringResource(R.string.camera_crop_title),
        onCancel = onBack,
        onConfirmSpec = { spec ->
            if (!isProcessing) {
                onCropStart()
                scope.launch {
                    try {
                        onCropped(CropBitmapRenderer.apply(bitmap, spec))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Throwable) {
                        onError()
                    }
                }
            }
        },
    )
}
