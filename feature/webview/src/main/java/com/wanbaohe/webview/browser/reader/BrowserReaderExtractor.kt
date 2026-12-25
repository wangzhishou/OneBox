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
 */

package com.wanbaohe.webview.browser.reader

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ReaderBlock(
    val type: String = "p", // "h2", "h3", "p", "quote", "li", "code", "img"
    val text: String = "",
    val src: String = "",
)

@Serializable
data class ReaderArticle(
    val title: String = "",
    val byline: String = "",
    val siteName: String = "",
    val blocks: List<ReaderBlock> = emptyList(),
)

/**
 * 轻量纯净阅读模式正文提取器（零外部依赖，约 2KB 内联 JS）。
 *
 * 不修改原页面 DOM、不打断 WebView 前进/后退历史，提取结构化段落后交由原生 Compose 排版渲染。
 */
object BrowserReaderExtractor {
    private val json = Json { ignoreUnknownKeys = true }

    val extractionScript: String = """
        (function() {
          try {
            var title = (document.querySelector('meta[property="og:title"]') || {}).content
              || (document.querySelector('h1') || {}).innerText
              || document.title || '';
            var siteName = (document.querySelector('meta[property="og:site_name"]') || {}).content
              || location.hostname.replace(/^www\./, '');
            var byline = (document.querySelector('meta[name="author"]') || {}).content
              || (document.querySelector('[rel="author"], .author, .byline') || {}).innerText || '';

            var candidates = Array.from(document.querySelectorAll('article, main, [role="main"], .post-content, .article-content, .entry-content, .markdown-body, #content, section, div'));
            var best = document.body;
            var bestScore = 0;
            for (var i = 0; i < candidates.length; i++) {
              var el = candidates[i];
              if (!el || el.offsetHeight < 120) continue;
              var cls = ((el.className || '') + ' ' + (el.id || '')).toLowerCase();
              if (/nav|header|footer|sidebar|comment|menu|popup|modal|banner|ad-/.test(cls)) continue;
              var ps = el.querySelectorAll('p');
              var textLen = 0;
              for (var j = 0; j < ps.length; j++) {
                textLen += (ps[j].innerText || '').trim().length;
              }
              var tagBonus = (el.tagName === 'ARTICLE' || el.tagName === 'MAIN') ? 1.45 : 1.0;
              var score = textLen * tagBonus;
              if (score > bestScore) {
                bestScore = score;
                best = el;
              }
            }

            var blocks = [];
            var seen = {};
            var nodes = best.querySelectorAll('h1, h2, h3, p, blockquote, li, pre, img');
            for (var k = 0; k < nodes.length && blocks.length < 180; k++) {
              var n = nodes[k];
              if (n.closest && n.closest('nav, footer, aside, script, style, .comment, .comments')) continue;
              var tag = n.tagName;
              if (tag === 'IMG') {
                var src = n.currentSrc || n.src || '';
                var w = n.naturalWidth || n.width || 0;
                var h = n.naturalHeight || n.height || 0;
                if (src && src.indexOf('http') === 0 && (w === 0 || w >= 180) && (h === 0 || h >= 100)) {
                  if (!seen[src]) {
                    seen[src] = true;
                    blocks.push({ type: 'img', text: n.alt || '', src: src });
                  }
                }
                continue;
              }
              var txt = (n.innerText || '').replace(/\s+/g, ' ').trim();
              if (txt.length < (tag === 'H2' || tag === 'H3' ? 2 : 16)) continue;
              if (tag === 'H1' && txt === title.trim()) continue;
              var key = tag + ':' + txt.slice(0, 60);
              if (seen[key]) continue;
              seen[key] = true;
              var type = tag === 'H2' || tag === 'H1' ? 'h2'
                : tag === 'H3' ? 'h3'
                : tag === 'BLOCKQUOTE' ? 'quote'
                : tag === 'LI' ? 'li'
                : tag === 'PRE' ? 'code'
                : 'p';
              blocks.push({ type: type, text: txt, src: '' });
            }

            return JSON.stringify({
              title: title.trim(),
              byline: byline.trim().slice(0, 80),
              siteName: siteName.trim(),
              blocks: blocks
            });
          } catch (e) {
            return '';
          }
        })();
    """.trimIndent()

    fun parseResult(rawEvalResult: String?): ReaderArticle? {
        if (rawEvalResult.isNullOrBlank() || rawEvalResult == "null" || rawEvalResult == "\"\"") {
            return null
        }
        return runCatching {
            // evaluateJavascript wraps string return values in JSON quotes
            val unwrapped = if (rawEvalResult.startsWith("\"") && rawEvalResult.endsWith("\"")) {
                json.decodeFromString<String>(rawEvalResult)
            } else {
                rawEvalResult
            }
            if (unwrapped.isBlank()) return null
            val article = json.decodeFromString<ReaderArticle>(unwrapped)
            article.takeIf { it.blocks.isNotEmpty() }
        }.getOrNull()
    }
}
