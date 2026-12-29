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

package com.wanbaohe.textcard.domain.model

import com.wanbaohe.textcard.domain.render.CardLayout

enum class TextCardRole {
    Title, Body, Author, Source
}

enum class TextCardContentMode {
    PlainText, Markdown
}

enum class TextCardOutputMode {
    Pages, LongImage
}

enum class TextCardExportFormat {
    Jpg, Png, Webp
}

data class TextCardDocument(
    val title: TextBlock = TextBlock(
        id = ROLE_TITLE,
        content = "",
        baseSizeRatio = CardLayout.TITLE_BASE_SIZE_RATIO,
        baseTopRatio = CardLayout.CONTENT_PADDING_RATIO,
        lineSpacingMultiplier = 1.28f,
        letterSpacingEm = 0.02f,
        isBold = true,
        color = 0xFF1A1816,
    ),
    val body: TextBlock = TextBlock(
        id = ROLE_BODY,
        content = "",
        baseSizeRatio = CardLayout.BODY_BASE_SIZE_RATIO,
        baseTopRatio = CardLayout.BODY_BASE_TOP_RATIO,
        lineSpacingMultiplier = 1.58f,
        letterSpacingEm = 0.025f,
        color = 0xFF24211E,
    ),
    val author: TextBlock = TextBlock(
        id = ROLE_AUTHOR,
        content = "",
        baseSizeRatio = 0.028f,
        baseTopRatio = 0f,
        letterSpacingEm = 0.03f,
        alignment = CardTextAlignment.Right,
        color = 0xFF5C564E,
        alpha = 0.88f,
    ),
    val source: TextBlock = TextBlock(
        id = ROLE_SOURCE,
        content = "",
        baseSizeRatio = 0.023f,
        baseTopRatio = 0f,
        letterSpacingEm = 0.025f,
        alignment = CardTextAlignment.Right,
        color = 0xFF6E685F,
        alpha = 0.72f,
    ),
    val canvas: CanvasSpec = CanvasSpec.Portrait,
    val background: BackgroundSpec = BackgroundSpec.Paper(PaperKind.Letter),
    val backgroundOpacity: Float = 1f,
    val userCustomizedTextColor: Boolean = false,
    val templateId: String = CardArchetype.EditorialLetter.id,
    val showPageNumber: Boolean = true,
    val contentMode: TextCardContentMode = TextCardContentMode.PlainText,
    val outputMode: TextCardOutputMode = TextCardOutputMode.Pages,
    val exportFormat: TextCardExportFormat = TextCardExportFormat.Png,
    val exportQuality: Int = 90,
    val annotations: List<TextCardAnnotation> = emptyList(),
) {
    val archetype: CardArchetype
        get() = CardArchetype.fromId(templateId)

    fun effectiveContentInsets(): ContentInsets = when (background) {
        is BackgroundSpec.Stationery -> if (background.insets == ContentInsets.Default) {
            archetype.defaultInsets
        } else {
            background.insets
        }
        else -> archetype.defaultInsets
    }

    val isMarkdownMode: Boolean
        get() = contentMode == TextCardContentMode.Markdown

    val textBlocks: List<TextBlock>
        get() = listOf(title, body, author, source)

    val hasContent: Boolean
        get() = textBlocks.any { it.content.isNotBlank() } || annotations.isNotEmpty()

    val requiresStitchedLongImage: Boolean
        get() = annotations.isNotEmpty() ||
            (background is BackgroundSpec.Stationery &&
                background.longImageMode != LongImageMode.Tile &&
                !background.usesNineSlice)

    fun block(role: TextCardRole): TextBlock = when (role) {
        TextCardRole.Title -> title
        TextCardRole.Body -> body
        TextCardRole.Author -> author
        TextCardRole.Source -> source
    }

    fun updateBlock(
        role: TextCardRole,
        transform: (TextBlock) -> TextBlock,
    ): TextCardDocument {
        val previous = block(role)
        val updated = transform(previous)
        val document = when (role) {
            TextCardRole.Title -> copy(title = updated)
            TextCardRole.Body -> copy(body = updated)
            TextCardRole.Author -> copy(author = updated)
            TextCardRole.Source -> copy(source = updated)
        }
        return document.copy(
            annotations = document.adjustAnnotationAnchors(role, previous.content, updated.content)
        )
    }

    fun emptyBodySegment(): TextCardSegment {
        val insets = effectiveContentInsets()
        val arch = archetype
        val top = if (arch.opticalVerticalCenter) {
            canvas.height * 0.36f
        } else {
            (canvas.height * insets.top).coerceAtMost(canvas.height * 0.3f)
        }
        val extraLeft = arch.bodyLeftExtraInset
        val contentWidthRatio = (1f - insets.left - insets.right - extraLeft).coerceAtLeast(0.1f)
        return TextCardSegment(
            block = body.copy(
                baseTopRatio = top / canvas.width,
                widthRatio = body.widthRatio.coerceAtMost(contentWidthRatio),
                widthManuallySet = true,
            ),
            role = TextCardRole.Body,
            sourceStart = 0,
            sourceEnd = 0,
        )
    }

    fun displayName(): String = title.content.lineSequence().firstOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: body.content.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() }
        ?: "Text card"

    companion object {
        const val ROLE_TITLE = "title"
        const val ROLE_BODY = "body"
        const val ROLE_AUTHOR = "author"
        const val ROLE_SOURCE = "source"
        const val ROLE_PAGE_NUMBER = "page_number"
        const val MANUAL_PAGE_BREAK = '\u000C'
        const val MAX_LONG_IMAGE_SIDE = 16384
        const val MAX_LONG_IMAGE_PIXELS = 24_000_000L
    }
}
