/*
 * ImageToolbox is an image editor for android
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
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

package com.wanbaohe.limitsresize.data

import android.graphics.Bitmap
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageScaler
import com.t8rin.imagetoolbox.core.domain.image.model.ImageScaleMode
import com.wanbaohe.limitsresize.domain.LimitsImageScaler
import com.wanbaohe.limitsresize.domain.LimitsResizeType
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class AndroidLimitsImageScaler @Inject constructor(
    private val imageScaler: ImageScaler<Bitmap>,
    dispatchersHolder: DispatchersHolder
) : DispatchersHolder by dispatchersHolder,
    LimitsImageScaler<Bitmap>,
    ImageScaler<Bitmap> by imageScaler {

    override suspend fun scaleImage(
        image: Bitmap,
        width: Int,
        height: Int,
        resizeType: LimitsResizeType,
        imageScaleMode: ImageScaleMode
    ): Bitmap? = withContext(defaultDispatcher) {
        resizeType.calculateOutputSize(
            imageWidth = image.width,
            imageHeight = image.height,
            width = width,
            height = height,
        )?.let { (targetWidth, targetHeight) ->
            if (resizeType is LimitsResizeType.Recode &&
                targetWidth == image.width && targetHeight == image.height
            ) {
                image
            } else {
                scaleImage(
                    image = image,
                    width = targetWidth,
                    height = targetHeight,
                    imageScaleMode = imageScaleMode
                )
            }
        }
    }

}