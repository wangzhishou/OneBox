package com.wanbaohe.markdown

import com.hrm.markdown.renderer.MarkdownHtml

object OneBoxMarkdownHtml {
    private val DANGEROUS_ATTR_URL_REGEX = Regex(
        pattern = """(?i)(\b(?:href|src)\s*=\s*["'])\s*(?:javascript|vbscript|data\s*:\s*text/html)\s*:[^"']*(["'])""",
    )

    fun render(markdown: String): String = MarkdownHtml.render(markdown)

    /**
     * 安全渲染 Markdown 为 HTML：开启原始 HTML 转义，并清理链接/图片属性中的危险协议，
     * 防止导出或 WebView 预览场景下的 XSS 注入。
     */
    fun renderSafe(markdown: String): String {
        val rendered = MarkdownHtml.render(markdown, escapeHtml = true)
        return DANGEROUS_ATTR_URL_REGEX.replace(rendered) { match ->
            "${match.groupValues[1]}#${match.groupValues[2]}"
        }
    }
}
