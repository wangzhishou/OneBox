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

/** 编译后的生成式图像编辑提示词对 */
data class BuiltBeautyPrompt(
    val prompt: String,
    val negativePrompt: String,
)

/**
 * 证件照美化参数 → 语义化提示词编译器（纯函数、无副作用，兼容所有支持图片编辑的大模型）。
 *
 * 设计原则：
 * 1. 身份锁定优先：强制保留人物核心身份特征与可辨识度，严禁换脸。
 * 2. 精确放宽无冲突：按启用的几何/姿态/视线/服装项精准放宽对应约束，其余项独立锁定。
 * 3. 跨模型自包含：将核心禁止事项同步写入主 prompt，确保不支持 `negative_prompt` 的模型同样遵守约束。
 */
object IdPhotoBeautyPromptBuilder {

    fun build(params: IdPhotoBeautyParams): BuiltBeautyPrompt {
        val attire = params.choice(BeautyParamKeys.ATTIRE)
        val lighting = params.choice(BeautyParamKeys.STUDIO_LIGHTING)
        val glasses = params.choice(BeautyParamKeys.GLASSES)

        val changeFaceContour = params.isEnabled(BeautyParamKeys.FACE_THIN) ||
            params.isEnabled(BeautyParamKeys.FACE_SYMMETRY)
        val changeFeatureScale = params.isEnabled(BeautyParamKeys.EYE_SCALE) ||
            params.isEnabled(BeautyParamKeys.FACE_SYMMETRY)
        val changePosture = params.isEnabled(BeautyParamKeys.POSTURE_STRAIGHTEN)
        val centerGaze = params.isEnabled(BeautyParamKeys.EYE_GAZE_CENTER)

        // 1. 面部身份与几何锁定（按启用项精确放宽，避免与微调指令冲突）
        val identityAnchor = buildList {
            add("人物原有身份特征与年龄辨识度")
            if (!changeFeatureScale) add("五官比例")
            if (!changeFaceContour) add("脸型骨相")
        }.joinToString("、")

        // 2. 独立拆分表情、头肩姿态、眼神视线、发型、服装与背景锁定
        val preservedParts = buildList {
            add("面部表情")
            if (!changePosture) add("头肩姿态")
            if (!centerGaze) add("眼神视线")
            add("发型主体")
            if (attire == null) add("服装")
            add("构图与背景颜色")
        }.joinToString("、")

        val sections = buildList {
            buildSkinClause(params)?.let { add("皮肤质感：$it") }
            buildFlawClause(params)?.let { add("瑕疵修复：$it") }
            buildReshapeClause(params)?.let { add("自然微调：$it") }
            buildEyeAndGlassesClause(params, glasses)?.let { add("眼部与眼镜：$it") }
            buildHairClause(params)?.let { add("头发整理：$it") }
            buildTeethClause(params)?.let { add("牙齿细节：$it") }
            buildLightingClause(lighting)?.let { add("影棚打光：$it") }
            buildAttireClause(attire)?.let { add("正装替换：$it") }
        }

        val negativeItems = buildList {
            add("换脸")
            add("不像本人")
            add("过度磨皮")
            add("塑料感皮肤")
            add("网红锥子脸")
            add("画面模糊")
            add("畸变")
            add("改变背景颜色")
            add("水印")
            add("文字")
            if (!changeFeatureScale && !changeFaceContour) add("五官变形")
            if (attire == null) add("更换服装")
        }

        val prompt = buildString {
            append("对输入的证件照人像进行专业照相馆级真实精修。")
            append("严格保留")
            append(identityAnchor)
            append("，严禁换脸；")
            if (changeFaceContour || changeFeatureScale) {
                append("在确保一眼可辨认出本人的前提下，仅对下方明确指定的局部做克制微调；")
            }
            append("除下方明确指定的调整项外，保持原人物的")
            append(preservedParts)
            append("完全不变。\n")
            if (sections.isNotEmpty()) {
                append("具体精修要求：\n")
                sections.forEach { line ->
                    append("- ")
                    append(line)
                    append('\n')
                }
            }
            // 内联禁止事项，保证混元等不透传 negative_prompt 的模型同样生效
            append("禁止事项：严禁")
            append(negativeItems.joinToString("、"))
            append("。\n")
            append("输出高清、真实自然、保留细腻肤质与毛孔、无塑料感和过度磨皮痕迹的专业证件照成片。")
        }

        return BuiltBeautyPrompt(
            prompt = prompt,
            negativePrompt = negativeItems.joinToString(", "),
        )
    }

    private fun buildSkinClause(params: IdPhotoBeautyParams): String? {
        val clauses = buildList {
            intensityAdj(params.level(BeautyParamKeys.FACE_SMOOTH))?.let { adj ->
                add("${adj}磨皮平滑肤质并保留真实皮肤纹理")
            }
            intensityAdj(params.level(BeautyParamKeys.SKIN_WHITE))?.let { adj ->
                add("${adj}提亮美白肤色使其通透自然")
            }
            intensityAdj(params.level(BeautyParamKeys.SKIN_RED))?.let { adj ->
                add("${adj}增加健康红润气色")
            }
            intensityAdj(params.level(BeautyParamKeys.FACE_COLOR_SAME))?.let { adj ->
                add("${adj}均匀面部与颈部肤色过渡")
            }
            when (params.level(BeautyParamKeys.SKIN_PREFER)) {
                IdPhotoBeautyParams.TONE_COOL -> add("肤色调性略微偏清透冷白")
                IdPhotoBeautyParams.TONE_WARM -> add("肤色调性略微偏柔和暖自然")
            }
        }
        return clauses.takeIf { it.isNotEmpty() }?.joinToString("，", postfix = "。")
    }

    private fun buildFlawClause(params: IdPhotoBeautyParams): String? {
        val clauses = buildList {
            intensityAdj(params.level(BeautyParamKeys.REMOVE_FACE_FLAW))?.let { adj ->
                add("${adj}祛除脸部痘痘、痘印、色斑等皮肤瑕疵")
            }
            intensityAdj(params.level(BeautyParamKeys.REMOVE_DARK_CIRCLES))?.let { adj ->
                add("${adj}淡化眼下黑眼圈与眼袋")
            }
            intensityAdj(params.level(BeautyParamKeys.REMOVE_WRINKLES))?.let { adj ->
                add("${adj}淡化眼周细纹与额头抬头纹")
            }
            intensityAdj(params.level(BeautyParamKeys.REMOVE_LAUGH_LINE))?.let { adj ->
                add("${adj}淡化鼻翼两侧法令纹")
            }
            intensityAdj(params.level(BeautyParamKeys.REMOVE_NECK_WRINKLES))?.let { adj ->
                add("${adj}淡化颈部细纹")
            }
            intensityAdj(params.level(BeautyParamKeys.REMOVE_DOUBLE_CHIN))?.let { adj ->
                add("${adj}柔和淡化双下巴阴影使下颌线更利落")
            }
            intensityAdj(params.level(BeautyParamKeys.REMOVE_FACE_GLOSSY))?.let { adj ->
                add("${adj}消除额头、鼻梁与面颊多余油光")
            }
            if (params.isEnabled(BeautyParamKeys.REMOVE_FACE_MOLES)) {
                add("自然祛除面部明显的痣")
            }
        }
        return clauses.takeIf { it.isNotEmpty() }?.joinToString("，", postfix = "。")
    }

    private fun buildReshapeClause(params: IdPhotoBeautyParams): String? {
        val clauses = buildList {
            intensityAdj(params.level(BeautyParamKeys.FACE_THIN))?.let { adj ->
                add("${adj}收紧两侧下颌线条实现自然瘦脸，切勿做成尖锐锥子脸")
            }
            intensityAdj(params.level(BeautyParamKeys.FACE_SYMMETRY))?.let { adj ->
                add("${adj}微调左右脸部对称度")
            }
            intensityAdj(params.level(BeautyParamKeys.EYE_SCALE))?.let { adj ->
                add("${adj}自然放大双眼并保持原有眼型")
            }
            if (params.isEnabled(BeautyParamKeys.POSTURE_STRAIGHTEN)) {
                add("轻微矫正歪头与高低肩，使头肩端正平直居中")
            }
        }
        return clauses.takeIf { it.isNotEmpty() }?.joinToString("，", postfix = "。")
    }

    private fun buildEyeAndGlassesClause(
        params: IdPhotoBeautyParams,
        glassesChoice: String?,
    ): String? {
        val clauses = buildList {
            intensityAdj(params.level(BeautyParamKeys.SHINY_EYE))?.let { adj ->
                add("${adj}提亮眼神光并消除眼白红血丝，让双眸清澈有神")
            }
            if (params.isEnabled(BeautyParamKeys.EYE_GAZE_CENTER)) {
                add("自然微调视线使其平视正前方镜头")
            }
            when (glassesChoice) {
                BeautyChoiceIds.GLASSES_REMOVE_GLARE ->
                    add("彻底消除眼镜镜片上的反光、眩光与倒影，保持镜框完整清晰且眼部通透")
                BeautyChoiceIds.GLASSES_REMOVE_GLASSES ->
                    add("自然摘除眼镜并真实还原被镜框与镜片遮挡的眼周皮肤与鼻梁细节")
            }
        }
        return clauses.takeIf { it.isNotEmpty() }?.joinToString("，", postfix = "。")
    }

    private fun buildHairClause(params: IdPhotoBeautyParams): String? {
        val clauses = buildList {
            intensityAdj(params.level(BeautyParamKeys.REMOVE_BURST_HAIR))?.let { adj ->
                add("${adj}清理头顶、鬓角及边缘杂乱飞翘的碎发，保持发型轮廓整洁")
            }
            intensityAdj(params.level(BeautyParamKeys.REMOVE_WHITE_HAIR))?.let { adj ->
                add("${adj}遮盖零星白发并还原自然发色")
            }
            intensityAdj(params.level(BeautyParamKeys.FILL_HAIR_PART))?.let { adj ->
                add("${adj}自然填充偏宽的发缝并轻微增加发顶蓬松度")
            }
        }
        return clauses.takeIf { it.isNotEmpty() }?.joinToString("，", postfix = "。")
    }

    private fun buildTeethClause(params: IdPhotoBeautyParams): String? {
        val adj = intensityAdj(params.level(BeautyParamKeys.TEETH_WHITE)) ?: return null
        return "若照片露出牙齿，${adj}提亮美白牙齿并柔和修饰明显牙渍，保持自然光泽；若闭口则保持嘴唇不变。"
    }

    private fun buildLightingClause(lightingChoice: String?): String? = when (lightingChoice) {
        BeautyChoiceIds.LIGHTING_SOFT_EVEN ->
            "重塑为专业照相馆均匀柔光照明，消除阴阳脸、鼻下生硬阴影与过曝区域，面部明暗过渡柔和自然。"
        BeautyChoiceIds.LIGHTING_STUDIO_DIMENSIONAL ->
            "重塑为高端棚拍立体人像布光，主光柔和、面部立体有层次、眼神光清晰，肤质通透高级。"
        else -> null
    }

    private fun buildAttireClause(attireChoice: String?): String? = when (attireChoice) {
        BeautyChoiceIds.ATTIRE_DARK_SUIT ->
            "将人物上衣自然替换为合身挺括的深色正式西装外套搭配整洁白色衬衫，肩线与领口贴合原人物体型和脖颈过渡，光影与色温完全一致。"
        BeautyChoiceIds.ATTIRE_WHITE_SHIRT ->
            "将人物上衣自然替换为挺括干净的经典白色有领衬衫，领口端正、肩颈贴合自然，光影与原图保持一致。"
        BeautyChoiceIds.ATTIRE_BUSINESS_CASUAL ->
            "将人物上衣自然替换为简洁得体的深色纯色圆领/V领职业装，材质挺括有质感，肩颈过渡自然且光影一致。"
        else -> null
    }

    private fun intensityAdj(level: Int): String? = when (level) {
        IdPhotoBeautyParams.LEVEL_SUBTLE -> "极轻微"
        IdPhotoBeautyParams.LEVEL_MODERATE -> "适度自然地"
        IdPhotoBeautyParams.LEVEL_STRONG -> "明显但保持真实感地"
        else -> null
    }
}
