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

package com.wanbaohe.idphoto.domain

import androidx.annotation.StringRes
import com.wanbaohe.idphoto.R

/**
 * AI 人像美化预设档位：每档对应一组语义化 [IdPhotoBeautyParams]，
 * 经 [IdPhotoBeautyPromptBuilder] 编译为编辑提示词并交由生成式图片编辑管线处理。
 */
enum class BeautyLevel(
    @StringRes val labelRes: Int,
    val params: IdPhotoBeautyParams,
) {
    LIGHT(
        labelRes = R.string.id_photo_beauty_light,
        params = IdPhotoBeautyParams(
            levels = mapOf(
                BeautyParamKeys.FACE_SMOOTH to IdPhotoBeautyParams.LEVEL_SUBTLE,
                BeautyParamKeys.SKIN_WHITE to IdPhotoBeautyParams.LEVEL_SUBTLE,
                BeautyParamKeys.REMOVE_FACE_FLAW to IdPhotoBeautyParams.LEVEL_SUBTLE,
                BeautyParamKeys.REMOVE_FACE_GLOSSY to IdPhotoBeautyParams.LEVEL_SUBTLE,
                BeautyParamKeys.REMOVE_BURST_HAIR to IdPhotoBeautyParams.LEVEL_SUBTLE,
            )
        )
    ),
    STANDARD(
        labelRes = R.string.id_photo_beauty_standard,
        params = IdPhotoBeautyParams(
            levels = mapOf(
                BeautyParamKeys.FACE_SMOOTH to IdPhotoBeautyParams.LEVEL_MODERATE,
                BeautyParamKeys.SKIN_WHITE to IdPhotoBeautyParams.LEVEL_SUBTLE,
                BeautyParamKeys.SKIN_RED to IdPhotoBeautyParams.LEVEL_SUBTLE,
                BeautyParamKeys.REMOVE_FACE_FLAW to IdPhotoBeautyParams.LEVEL_MODERATE,
                BeautyParamKeys.REMOVE_DARK_CIRCLES to IdPhotoBeautyParams.LEVEL_MODERATE,
                BeautyParamKeys.REMOVE_FACE_GLOSSY to IdPhotoBeautyParams.LEVEL_MODERATE,
                BeautyParamKeys.SHINY_EYE to IdPhotoBeautyParams.LEVEL_SUBTLE,
                BeautyParamKeys.REMOVE_BURST_HAIR to IdPhotoBeautyParams.LEVEL_MODERATE,
            ),
            choices = mapOf(
                BeautyParamKeys.STUDIO_LIGHTING to BeautyChoiceIds.LIGHTING_SOFT_EVEN,
            )
        )
    ),
    DEEP(
        labelRes = R.string.id_photo_beauty_deep,
        params = IdPhotoBeautyParams(
            levels = mapOf(
                BeautyParamKeys.FACE_SMOOTH to IdPhotoBeautyParams.LEVEL_MODERATE,
                BeautyParamKeys.SKIN_WHITE to IdPhotoBeautyParams.LEVEL_MODERATE,
                BeautyParamKeys.SKIN_RED to IdPhotoBeautyParams.LEVEL_MODERATE,
                BeautyParamKeys.FACE_COLOR_SAME to IdPhotoBeautyParams.LEVEL_MODERATE,
                BeautyParamKeys.REMOVE_FACE_FLAW to IdPhotoBeautyParams.LEVEL_STRONG,
                BeautyParamKeys.REMOVE_DARK_CIRCLES to IdPhotoBeautyParams.LEVEL_STRONG,
                BeautyParamKeys.REMOVE_LAUGH_LINE to IdPhotoBeautyParams.LEVEL_MODERATE,
                BeautyParamKeys.REMOVE_FACE_GLOSSY to IdPhotoBeautyParams.LEVEL_MODERATE,
                BeautyParamKeys.SHINY_EYE to IdPhotoBeautyParams.LEVEL_MODERATE,
                BeautyParamKeys.REMOVE_BURST_HAIR to IdPhotoBeautyParams.LEVEL_MODERATE,
            ),
            choices = mapOf(
                BeautyParamKeys.STUDIO_LIGHTING to BeautyChoiceIds.LIGHTING_STUDIO_DIMENSIONAL,
            )
        )
    ),
}
