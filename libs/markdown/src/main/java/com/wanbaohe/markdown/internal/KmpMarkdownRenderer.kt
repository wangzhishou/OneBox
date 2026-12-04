package com.wanbaohe.markdown.internal

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.hrm.codehigh.renderer.CodeLayout
import com.hrm.latex.renderer.model.LatexConfig
import com.hrm.latex.renderer.model.LatexTheme
import com.hrm.markdown.renderer.Markdown
import com.hrm.markdown.renderer.MarkdownBlockSlot
import com.hrm.markdown.renderer.MarkdownComponents
import com.hrm.markdown.renderer.MarkdownDefaults
import com.hrm.markdown.renderer.MarkdownInteractions
import com.hrm.markdown.renderer.MarkdownTypography
import com.hrm.markdown.runtime.MarkdownDirectivePlugin
import com.wanbaohe.core.ui.widget.image.ImageGalleryViewer
import com.wanbaohe.diagram.oneBoxCardDiagramTheme
import com.wanbaohe.diagram.oneBoxDiagramTheme
import com.wanbaohe.markdown.LocalOneBoxMarkdownCodeStyle
import com.wanbaohe.markdown.OneBoxMarkdownCodeBlockInfo
import com.wanbaohe.markdown.OneBoxMarkdownCodeStyle
import com.wanbaohe.markdown.OneBoxMarkdownComponents
import com.wanbaohe.markdown.OneBoxMarkdownSelectionActions
import com.wanbaohe.markdown.OneBoxMarkdownSelectionInfo
import com.wanbaohe.markdown.OneBoxMarkdownState
import com.wanbaohe.markdown.oneBoxMarkdownCodeStyle
import com.wanbaohe.markdown.toEngineColors

@Composable
internal fun KmpMarkdownRenderer(
    markdown: String,
    modifier: Modifier,
    state: OneBoxMarkdownState,
    isStreaming: Boolean,
    enableScroll: Boolean,
    externalScrollState: ScrollState?,
    enableSelection: Boolean,
    onLinkClick: ((String) -> Unit)?,
    textStyle: TextStyle?,
    contentColor: Color?,
    blockSpacing: Dp?,
    isDarkSurface: Boolean?,
    useGlassSurface: Boolean,
    components: OneBoxMarkdownComponents,
    directivePlugins: List<MarkdownDirectivePlugin>,
) {
    var imagePreview by remember { mutableStateOf<ImagePreview?>(null) }
    val interactions = remember(onLinkClick) {
        MarkdownInteractions(
            onLinkClick = onLinkClick,
            onImageClick = { event ->
                val gallery = event.gallery
                val images = gallery.images.map { it.image.url }.ifEmpty { listOf(event.image.url) }
                imagePreview = ImagePreview(
                    images = images,
                    index = gallery.initialIndex.coerceIn(0, images.lastIndex),
                )
            },
        )
    }
    val engineComponents = remember(components, useGlassSurface) {
        MarkdownComponents(
            header = components.header,
            footer = components.footer,
            // 始终挂 header：库自带的 Copy 只区分中文和其他语言，其它语种一律英文。
            // 调用方没给 header 时，用已有的 string/copy，覆盖全部已打包语言。
            // 卡片静态导出场景通过 showCodeBlockHeader = false 关闭交互头栏。
            codeBlockHeader = if (components.showCodeBlockHeader) {
                MarkdownBlockSlot(CODE_BLOCK_HEADER_HEIGHT) { code ->
                    val info = OneBoxMarkdownCodeBlockInfo(
                        code = code.code,
                        language = code.language,
                        title = code.title,
                    )
                    val header = components.codeBlockHeader
                    if (header != null) header(info) else OneBoxMarkdownCopyHeader(info)
                }
            } else {
                // 必须传零高度空槽而不是 null：引擎在 slot == null 时会打开内置 Copy 按钮，
                // 卡片预览与导出图要彻底关掉交互头栏，空槽既不占布局高度也不渲染按钮。
                MarkdownBlockSlot(0.dp) { _ -> }
            },
            blockSurface = { _, content ->
                OneBoxMarkdownBlockSurface(useGlassSurface = useGlassSurface, content = content)
            },
            inlineCode = { info ->
                OneBoxMarkdownInlineCode(info = info, useGlassSurface = useGlassSurface)
            },
            selectionToolbar = components.selectionToolbar?.let { toolbar ->
                { info, actions ->
                    toolbar(
                        OneBoxMarkdownSelectionInfo(
                            text = info.text,
                            boundsInWindow = info.boundsInWindow,
                        ),
                        OneBoxMarkdownSelectionActions(
                            onCopy = actions::copySelection,
                            onSelectAll = actions::selectAll,
                            onDismiss = actions::dismiss,
                        ),
                    )
                }
            },
        )
    }
    val defaultTypography = MarkdownDefaults.typography()
    val defaultColors = MarkdownDefaults.material3Colors()
    val defaultLayout = MarkdownDefaults.layout()
    val formulaColor = contentColor ?: LocalContentColor.current
    val formulaTheme = remember(formulaColor) {
        LatexTheme.light(color = formulaColor, backgroundColor = Color.Transparent)
    }
    val latexConfig = remember(textStyle, formulaTheme) {
        LatexConfig(
            fontSize = textStyle?.fontSize?.takeIf { it.isSpecified } ?: 20.sp,
            theme = formulaTheme,
            accessibilityEnabled = true,
        )
    }
    val colorScheme = MaterialTheme.colorScheme
    val effectiveIsDark = isDarkSurface ?: (colorScheme.surfaceContainer.luminance() < 0.5f)
    val markdownColors = remember(defaultColors, contentColor, colorScheme) {
        defaultColors.copy(
            text = contentColor ?: defaultColors.text,
            heading = contentColor ?: defaultColors.heading,
            blockQuoteText = contentColor ?: defaultColors.blockQuoteText,
            blockQuoteBorder = contentColor?.copy(alpha = 0.45f) ?: defaultColors.blockQuoteBorder,
            listBullet = contentColor ?: defaultColors.listBullet,
            divider = contentColor?.copy(alpha = 0.22f) ?: defaultColors.divider,
            tableBorder = contentColor?.copy(alpha = 0.24f) ?: defaultColors.tableBorder,
            tableHeaderBackground = Color.Transparent,
            containerBackground = Color.Transparent,
            containerHeaderBackground = Color.Transparent,
            admonitions = defaultColors.admonitions.mapValues { (_, colors) ->
                colors.copy(backgroundColor = Color.Transparent)
            },
        )
    }
    val markdownLayout = remember(defaultLayout, blockSpacing) {
        defaultLayout.copy(
            blockSpacing = blockSpacing ?: defaultLayout.blockSpacing,
            blockCornerRadius = 12.dp,
            // 库默认 24dp，手机正文里项目符号会离开正文左缘约一字半。收到 8dp，嵌套列表每层也跟着收。
            listIndent = 8.dp,
        )
    }
    val diagramTheme = remember(colorScheme, isDarkSurface, contentColor) {
        if (isDarkSurface != null && contentColor != null) {
            oneBoxCardDiagramTheme(isDark = isDarkSurface, contentColor = contentColor)
        } else {
            oneBoxDiagramTheme(colorScheme)
        }
    }
    val codeStyle = remember(colorScheme, effectiveIsDark, isDarkSurface, contentColor) {
        if (isDarkSurface != null && contentColor != null) {
            OneBoxMarkdownCodeStyle(
                surface = if (effectiveIsDark) {
                    Color.White.copy(alpha = 0.08f)
                } else {
                    Color.Black.copy(alpha = 0.05f)
                },
                content = contentColor,
                secondaryContent = contentColor.copy(alpha = 0.65f),
            )
        } else {
            oneBoxMarkdownCodeStyle(isDark = effectiveIsDark)
                .copy(surface = colorScheme.surfaceContainer)
        }
    }
    val codeColors = remember(codeStyle, effectiveIsDark) {
        codeStyle.toEngineColors(isDark = effectiveIsDark)
    }
    val codeShape = MaterialTheme.shapes.medium
    // 行内代码固定 6dp 圆角：不跟随主题的方角设置，避免出现直角小方块。
    val inlineCodeShape = RoundedCornerShape(6.dp)
    val codeLayout = remember(codeShape, inlineCodeShape) {
        CodeLayout(shape = codeShape, inlineShape = inlineCodeShape)
    }
    val defaultCodeTypography = MarkdownDefaults.codeTypography()
    val bodyTextStyle = textStyle ?: MaterialTheme.typography.bodyLarge
    val typography = remember(defaultTypography, bodyTextStyle, textStyle) {
        if (textStyle == null) {
            defaultTypography.copy(text = bodyTextStyle)
        } else {
            defaultTypography.scaledToBody(bodyTextStyle)
        }
    }
    val codeScale = remember(bodyTextStyle) {
        if (bodyTextStyle.fontSize.isSpecified) {
            (bodyTextStyle.fontSize.value / 16f).coerceIn(0.55f, 3f)
        } else 1f
    }
    val codeLineHeight = bodyTextStyle.lineHeight.takeIf { it.isSpecified }
        ?: defaultCodeTypography.text.lineHeight
    val codeTypography = remember(defaultCodeTypography, codeLineHeight, codeScale, textStyle) {
        if (textStyle == null) {
            defaultCodeTypography.copy(
                // 代码块正文跟正文行高对齐；行内代码保持自身行高，32sp 会把背景撑高、文字偏下。
                text = defaultCodeTypography.text.copy(lineHeight = codeLineHeight),
                inlineCode = defaultCodeTypography.inlineCode,
            )
        } else {
            defaultCodeTypography.copy(
                text = defaultCodeTypography.text.copy(
                    fontSize = (defaultCodeTypography.text.fontSize.value * codeScale).sp,
                    lineHeight = codeLineHeight,
                ),
                inlineCode = defaultCodeTypography.inlineCode.copy(
                    fontSize = (defaultCodeTypography.inlineCode.fontSize.value * codeScale).sp,
                ),
            )
        }
    }

    CompositionLocalProvider(LocalOneBoxMarkdownCodeStyle provides codeStyle) {
        Markdown(
            markdown = markdown,
            modifier = modifier,
            colors = markdownColors,
            typography = typography,
            layout = markdownLayout,
            latexConfig = latexConfig,
            diagramTheme = diagramTheme,
            codeColors = codeColors,
            codeTypography = codeTypography,
            codeLayout = codeLayout,
            state = state.engineState,
            isStreaming = isStreaming,
            enableScroll = enableScroll,
            externalScrollState = externalScrollState,
            enableSelection = enableSelection,
            interactions = interactions,
            components = engineComponents,
            directivePlugins = directivePlugins,
        )
    }

    imagePreview?.let { preview ->
        ImageGalleryViewer(
            images = preview.images,
            initialIndex = preview.index,
            onDismiss = { imagePreview = null },
        )
    }
}

private fun MarkdownTypography.scaledToBody(bodyStyle: TextStyle): MarkdownTypography {
    val scale = if (bodyStyle.fontSize.isSpecified) {
        (bodyStyle.fontSize.value / 16f).coerceIn(0.5f, 4f)
    } else 1f
    val family = bodyStyle.fontFamily
    val letterSpacing = bodyStyle.letterSpacing
    fun TextStyle.adapt(multiplier: Float): TextStyle = copy(
        fontSize = (16f * multiplier * scale).sp,
        lineHeight = if (bodyStyle.lineHeight.isSpecified) {
            (bodyStyle.lineHeight.value * multiplier).sp
        } else {
            (24f * multiplier * scale).sp
        },
        fontFamily = family ?: fontFamily,
        letterSpacing = if (letterSpacing.isSpecified) letterSpacing else this.letterSpacing,
    )
    return copy(
        h1 = h1.adapt(1.38f),
        h2 = h2.adapt(1.24f),
        h3 = h3.adapt(1.12f),
        h4 = h4.adapt(1.04f),
        h5 = h5.adapt(0.96f),
        h6 = h6.adapt(0.92f),
        text = bodyStyle,
    )
}

private data class ImagePreview(
    val images: List<String>,
    val index: Int,
)

private val CODE_BLOCK_HEADER_HEIGHT = 48.dp
