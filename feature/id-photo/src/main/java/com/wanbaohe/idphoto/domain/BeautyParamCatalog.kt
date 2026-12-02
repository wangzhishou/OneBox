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

/** 单选枚举参数的候选项（id 为 null 表示保持原状） */
data class BeautyChoiceOption(
    val id: String?,
    @StringRes val labelRes: Int,
)

/** 美化参数的交互控件形态 */
sealed interface BeautyControl {
    /** 离散强度：关闭(0) / 轻度(1) / 适中(2) / 明显(3) */
    data object Intensity : BeautyControl

    /** 双向调节：负向(-1) / 默认(0) / 正向(+1) */
    data class Bipolar(
        @StringRes val negativeLabelRes: Int,
        @StringRes val neutralLabelRes: Int,
        @StringRes val positiveLabelRes: Int,
    ) : BeautyControl

    /** 开关项 */
    data object Switch : BeautyControl

    /** 单选枚举项（如换正装、棚拍打光、眼镜处理） */
    data class SingleChoice(
        val options: List<BeautyChoiceOption>,
    ) : BeautyControl
}

/**
 * 证件照 AI 语义化美化单项参数定义（适配生成式图像编辑，移除易“换脸”的精细五官几何变形项）。
 */
data class BeautyParamSpec(
    val key: String,
    @StringRes val labelRes: Int,
    @StringRes val descRes: Int,
    val control: BeautyControl = BeautyControl.Intensity,
)

data class BeautyParamGroup(
    @StringRes val titleRes: Int,
    val specs: List<BeautyParamSpec>,
)

object BeautyParamKeys {
    // 光影与正装（生成式编辑核心增益能力）
    const val ATTIRE = "attire"
    const val STUDIO_LIGHTING = "studio_lighting"
    const val GLASSES = "glasses"

    // 皮肤调整
    const val FACE_SMOOTH = "face_smooth"
    const val SKIN_WHITE = "skin_white"
    const val SKIN_RED = "skin_red"
    const val FACE_COLOR_SAME = "face_color_same"
    const val SKIN_PREFER = "skin_prefer"

    // 祛除瑕疵
    const val REMOVE_FACE_FLAW = "remove_face_flaw"
    const val REMOVE_DARK_CIRCLES = "remove_dark_circles"
    const val REMOVE_WRINKLES = "remove_wrinkles"
    const val REMOVE_LAUGH_LINE = "remove_laugh_line"
    const val REMOVE_NECK_WRINKLES = "remove_neck_wrinkles"
    const val REMOVE_DOUBLE_CHIN = "remove_double_chin"
    const val REMOVE_FACE_GLOSSY = "remove_face_glossy"
    const val REMOVE_FACE_MOLES = "remove_face_moles"

    // 自然微调
    const val FACE_THIN = "face_thin"
    const val FACE_SYMMETRY = "face_symmetry"
    const val EYE_SCALE = "eye_scale"
    const val POSTURE_STRAIGHTEN = "posture_straighten"

    // 眼睛增强
    const val SHINY_EYE = "shiny_eye"
    const val EYE_GAZE_CENTER = "eye_gaze_center"

    // 头发调整
    const val REMOVE_BURST_HAIR = "remove_burst_hair"
    const val REMOVE_WHITE_HAIR = "remove_white_hair"
    const val FILL_HAIR_PART = "fill_hair_part"

    // 牙齿美化
    const val TEETH_WHITE = "teeth_white"
}

object BeautyChoiceIds {
    // 正装选项
    const val ATTIRE_DARK_SUIT = "dark_suit"
    const val ATTIRE_WHITE_SHIRT = "white_shirt"
    const val ATTIRE_BUSINESS_CASUAL = "business_casual"

    // 棚拍打光选项
    const val LIGHTING_SOFT_EVEN = "soft_even"
    const val LIGHTING_STUDIO_DIMENSIONAL = "studio_dimensional"

    // 眼镜处理选项
    const val GLASSES_REMOVE_GLARE = "remove_glare"
    const val GLASSES_REMOVE_GLASSES = "remove_glasses"
}

val BEAUTY_PARAM_CATALOG: List<BeautyParamGroup> = listOf(
    BeautyParamGroup(
        titleRes = R.string.id_photo_beauty_group_studio,
        specs = listOf(
            BeautyParamSpec(
                key = BeautyParamKeys.ATTIRE,
                labelRes = R.string.id_photo_bp_attire,
                descRes = R.string.id_photo_bp_desc_attire,
                control = BeautyControl.SingleChoice(
                    options = listOf(
                        BeautyChoiceOption(null, R.string.id_photo_bp_choice_keep),
                        BeautyChoiceOption(BeautyChoiceIds.ATTIRE_DARK_SUIT, R.string.id_photo_bp_attire_dark_suit),
                        BeautyChoiceOption(BeautyChoiceIds.ATTIRE_WHITE_SHIRT, R.string.id_photo_bp_attire_white_shirt),
                        BeautyChoiceOption(BeautyChoiceIds.ATTIRE_BUSINESS_CASUAL, R.string.id_photo_bp_attire_business_casual),
                    )
                ),
            ),
            BeautyParamSpec(
                key = BeautyParamKeys.STUDIO_LIGHTING,
                labelRes = R.string.id_photo_bp_studio_lighting,
                descRes = R.string.id_photo_bp_desc_studio_lighting,
                control = BeautyControl.SingleChoice(
                    options = listOf(
                        BeautyChoiceOption(null, R.string.id_photo_bp_choice_keep),
                        BeautyChoiceOption(BeautyChoiceIds.LIGHTING_SOFT_EVEN, R.string.id_photo_bp_lighting_soft_even),
                        BeautyChoiceOption(BeautyChoiceIds.LIGHTING_STUDIO_DIMENSIONAL, R.string.id_photo_bp_lighting_studio_dimensional),
                    )
                ),
            ),
            BeautyParamSpec(
                key = BeautyParamKeys.GLASSES,
                labelRes = R.string.id_photo_bp_glasses,
                descRes = R.string.id_photo_bp_desc_glasses,
                control = BeautyControl.SingleChoice(
                    options = listOf(
                        BeautyChoiceOption(null, R.string.id_photo_bp_choice_keep),
                        BeautyChoiceOption(BeautyChoiceIds.GLASSES_REMOVE_GLARE, R.string.id_photo_bp_glasses_remove_glare),
                        BeautyChoiceOption(BeautyChoiceIds.GLASSES_REMOVE_GLASSES, R.string.id_photo_bp_glasses_remove_glasses),
                    )
                ),
            ),
        )
    ),
    BeautyParamGroup(
        titleRes = R.string.id_photo_beauty_group_skin,
        specs = listOf(
            BeautyParamSpec(BeautyParamKeys.FACE_SMOOTH, R.string.id_photo_bp_face_smooth, R.string.id_photo_bp_desc_face_smooth),
            BeautyParamSpec(BeautyParamKeys.SKIN_WHITE, R.string.id_photo_bp_skin_white, R.string.id_photo_bp_desc_skin_white),
            BeautyParamSpec(BeautyParamKeys.SKIN_RED, R.string.id_photo_bp_skin_red, R.string.id_photo_bp_desc_skin_red),
            BeautyParamSpec(BeautyParamKeys.FACE_COLOR_SAME, R.string.id_photo_bp_face_color_same, R.string.id_photo_bp_desc_face_color_same),
            BeautyParamSpec(
                key = BeautyParamKeys.SKIN_PREFER,
                labelRes = R.string.id_photo_bp_skin_prefer,
                descRes = R.string.id_photo_bp_desc_skin_prefer,
                control = BeautyControl.Bipolar(
                    negativeLabelRes = R.string.id_photo_bp_tone_cool,
                    neutralLabelRes = R.string.id_photo_bp_level_off,
                    positiveLabelRes = R.string.id_photo_bp_tone_warm,
                ),
            ),
        )
    ),
    BeautyParamGroup(
        titleRes = R.string.id_photo_beauty_group_flaw,
        specs = listOf(
            BeautyParamSpec(BeautyParamKeys.REMOVE_FACE_FLAW, R.string.id_photo_bp_remove_face_flaw, R.string.id_photo_bp_desc_remove_face_flaw),
            BeautyParamSpec(BeautyParamKeys.REMOVE_DARK_CIRCLES, R.string.id_photo_bp_remove_dark_circles, R.string.id_photo_bp_desc_remove_dark_circles),
            BeautyParamSpec(BeautyParamKeys.REMOVE_WRINKLES, R.string.id_photo_bp_remove_wrinkles, R.string.id_photo_bp_desc_remove_wrinkles),
            BeautyParamSpec(BeautyParamKeys.REMOVE_LAUGH_LINE, R.string.id_photo_bp_remove_laugh_line, R.string.id_photo_bp_desc_remove_laugh_line),
            BeautyParamSpec(BeautyParamKeys.REMOVE_NECK_WRINKLES, R.string.id_photo_bp_remove_neck_wrinkles, R.string.id_photo_bp_desc_remove_neck_wrinkles),
            BeautyParamSpec(BeautyParamKeys.REMOVE_DOUBLE_CHIN, R.string.id_photo_bp_remove_double_chin, R.string.id_photo_bp_desc_remove_double_chin),
            BeautyParamSpec(BeautyParamKeys.REMOVE_FACE_GLOSSY, R.string.id_photo_bp_remove_face_glossy, R.string.id_photo_bp_desc_remove_face_glossy),
            BeautyParamSpec(BeautyParamKeys.REMOVE_FACE_MOLES, R.string.id_photo_bp_remove_face_moles, R.string.id_photo_bp_desc_remove_face_moles, BeautyControl.Switch),
        )
    ),
    BeautyParamGroup(
        titleRes = R.string.id_photo_beauty_group_reshape,
        specs = listOf(
            BeautyParamSpec(BeautyParamKeys.FACE_THIN, R.string.id_photo_bp_face_thin, R.string.id_photo_bp_desc_face_thin),
            BeautyParamSpec(BeautyParamKeys.FACE_SYMMETRY, R.string.id_photo_bp_face_symmetry, R.string.id_photo_bp_desc_face_symmetry),
            BeautyParamSpec(BeautyParamKeys.EYE_SCALE, R.string.id_photo_bp_eye_scale, R.string.id_photo_bp_desc_eye_scale),
            BeautyParamSpec(BeautyParamKeys.POSTURE_STRAIGHTEN, R.string.id_photo_bp_posture_straighten, R.string.id_photo_bp_desc_posture_straighten, BeautyControl.Switch),
        )
    ),
    BeautyParamGroup(
        titleRes = R.string.id_photo_beauty_group_eye,
        specs = listOf(
            BeautyParamSpec(BeautyParamKeys.SHINY_EYE, R.string.id_photo_bp_shiny_eye, R.string.id_photo_bp_desc_shiny_eye),
            BeautyParamSpec(BeautyParamKeys.EYE_GAZE_CENTER, R.string.id_photo_bp_eye_gaze_center, R.string.id_photo_bp_desc_eye_gaze_center, BeautyControl.Switch),
        )
    ),
    BeautyParamGroup(
        titleRes = R.string.id_photo_beauty_group_hair,
        specs = listOf(
            BeautyParamSpec(BeautyParamKeys.REMOVE_BURST_HAIR, R.string.id_photo_bp_remove_burst_hair, R.string.id_photo_bp_desc_remove_burst_hair),
            BeautyParamSpec(BeautyParamKeys.REMOVE_WHITE_HAIR, R.string.id_photo_bp_remove_white_hair, R.string.id_photo_bp_desc_remove_white_hair),
            BeautyParamSpec(BeautyParamKeys.FILL_HAIR_PART, R.string.id_photo_bp_fill_hair_part, R.string.id_photo_bp_desc_fill_hair_part),
        )
    ),
    BeautyParamGroup(
        titleRes = R.string.id_photo_beauty_group_teeth,
        specs = listOf(
            BeautyParamSpec(BeautyParamKeys.TEETH_WHITE, R.string.id_photo_bp_teeth_white, R.string.id_photo_bp_desc_teeth_white),
        )
    ),
)
