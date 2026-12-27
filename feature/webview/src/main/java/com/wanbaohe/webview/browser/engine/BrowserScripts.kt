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

package com.wanbaohe.webview.browser.engine

/**
 * 浏览器极简内置脚本集（总计 < 3KB，零第三方库依赖）：
 * - 强制允许双指缩放（覆盖 `user-scalable=no` 提升无障碍可读性）；
 * - 解除禁止复制 / 粘贴 / 右键菜单限制；
 * - 提取高清 `<link rel="icon">` / `apple-touch-icon` 图标；
 * - 提取当前选中文字与网页源码（供划词 AI / 开发者工具使用）；
 * - `blob:` 下载链接前端转 Base64 桥接。
 */
internal object BrowserScripts {

    const val FORCE_ZOOM_SCRIPT = """
        (function(){
          try {
            var meta = document.querySelector('meta[name="viewport"]');
            if (!meta) {
              meta = document.createElement('meta');
              meta.name = 'viewport';
              (document.head || document.documentElement).appendChild(meta);
            }
            var content = meta.getAttribute('content') || 'width=device-width, initial-scale=1.0';
            content = content
              .replace(/user-scalable\s*=\s*(no|0)/gi, 'user-scalable=yes')
              .replace(/maximum-scale\s*=\s*[0-9.]+/gi, 'maximum-scale=5.0');
            if (!/user-scalable/i.test(content)) content += ', user-scalable=yes';
            if (!/maximum-scale/i.test(content)) content += ', maximum-scale=5.0';
            meta.setAttribute('content', content);
          } catch (e) {}
        })();
    """

    const val UNLOCK_COPY_PASTE_SCRIPT = """
        (function(){
          try {
            if (window.__oneboxCopyUnlocked) return;
            window.__oneboxCopyUnlocked = true;
            var style = document.createElement('style');
            style.id = 'onebox-unlock-copy';
            style.textContent = '*, *::before, *::after { -webkit-user-select: text !important; user-select: text !important; -webkit-touch-callout: default !important; }';
            (document.head || document.documentElement).appendChild(style);
            ['copy','cut','paste','selectstart','contextmenu'].forEach(function(evt){
              document.addEventListener(evt, function(e){ e.stopPropagation(); }, true);
            });
          } catch (e) {}
        })();
    """

    const val EXTRACT_BEST_FAVICON_SCRIPT = """
        (function(){
          try {
            var links = Array.from(document.querySelectorAll('link[rel*="icon"]'));
            if (!links.length) return '';
            links.sort(function(a, b) {
              var ra = (a.rel || '').toLowerCase();
              var rb = (b.rel || '').toLowerCase();
              var sa = ra.indexOf('apple-touch-icon') >= 0 ? 180 : (parseInt(a.getAttribute('sizes') || '32', 10) || 32);
              var sb = rb.indexOf('apple-touch-icon') >= 0 ? 180 : (parseInt(b.getAttribute('sizes') || '32', 10) || 32);
              return sb - sa;
            });
            return links[0].href || '';
          } catch (e) { return ''; }
        })();
    """

    const val EXTRACT_SELECTED_TEXT_SCRIPT = """
        (function(){
          try { return (window.getSelection ? window.getSelection().toString() : '').trim(); }
          catch (e) { return ''; }
        })();
    """

    const val EXTRACT_PAGE_SOURCE_SCRIPT = """
        (function(){
          try {
            var html = document.documentElement ? document.documentElement.outerHTML : '';
            return html.length > 60000 ? html.slice(0, 60000) + '\n<!-- truncated -->' : html;
          } catch (e) { return ''; }
        })();
    """

    const val EXTRACT_PAGE_TRANSLATE_EXCERPT_SCRIPT = """
        (function(){
          try {
            var el = document.querySelector('article, main, [role="main"]') || document.body;
            var text = el && el.innerText ? el.innerText : '';
            return text.replace(/\n{3,}/g, '\n\n').trim().slice(0, 3600);
          } catch (e) { return ''; }
        })();
    """

    fun buildBlobFetchScript(blobUrl: String, fileName: String, mimeType: String): String {
        val safeUrl = org.json.JSONObject.quote(blobUrl)
        val safeName = org.json.JSONObject.quote(fileName)
        val safeMime = org.json.JSONObject.quote(mimeType)
        return """
            (function(){
              try {
                fetch($safeUrl).then(function(r){ return r.blob(); }).then(function(b){
                  var reader = new FileReader();
                  reader.onloadend = function(){
                    if (window.OneBoxBlobBridge && reader.result) {
                      window.OneBoxBlobBridge.onBlobData(String(reader.result), $safeName, $safeMime);
                    }
                  };
                  reader.readAsDataURL(b);
                }).catch(function(){});
              } catch (e) {}
            })();
        """.trimIndent()
    }
}
