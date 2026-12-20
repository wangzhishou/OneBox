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

package com.shifenmiao.common.components.comments

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.shifenmiao.common.R
import com.shifenmiao.common.ai.AIPromptExecutor
import com.shifenmiao.common.ai.TextTranslationService
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.network.model.comment.Comment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** 与弹窗同生命周期。每行独立订阅，滚出屏幕后仍能复用译文。 */
internal class CommentTranslations(
    private val scope: CoroutineScope,
    private val service: TextTranslationService,
    private val notifyError: (String) -> Unit,
) {
    private data class Key(val id: Int, val text: String, val language: String)
    private val entries = mutableMapOf<Key, Entry>()

    fun entry(comment: Comment, language: String): Entry? {
        if (comment.blocked || comment.removed || comment.content.isBlank()) return null
        return entries.getOrPut(Key(comment.id, comment.content, language)) {
            Entry(comment.content, language)
        }
    }

    inner class Entry(private val original: String, private val language: String) {
        var loading by mutableStateOf(false)
            private set
        var expanded by mutableStateOf(false)
            private set
        var text by mutableStateOf("")
            private set
        var failed by mutableStateOf(false)
            private set

        fun toggle() {
            if (loading) return
            if (text.isNotEmpty()) {
                expanded = !expanded
                return
            }
            val mode = AIPromptExecutor.EngineMode.FAST
            service.runWithAccessGate("comment_translation", mode) {
                if (loading || text.isNotEmpty()) return@runWithAccessGate
                loading = true
                scope.launch {
                    try {
                        val result = service.translate(
                            text = original,
                            targetLanguage = language,
                            billingDesc = AppContext.getString(R.string.comment_translate),
                            mode = mode,
                        )
                        failed = !result.isSuccess || result.content.isBlank()
                        if (failed) {
                            val message = when {
                                result.isBlocked -> result.errorMessage.orEmpty().ifBlank {
                                    AppContext.getString(com.shifenmiao.core.R.string.no_points)
                                }
                                result.isSuccess -> AppContext.getString(com.shifenmiao.core.R.string.ai_empty_response_error)
                                else -> AppContext.getString(com.shifenmiao.core.R.string.create_ai_chat_prompt_error_service_unavailable)
                            }
                            notifyError(message)
                        } else {
                            text = result.content.trim()
                            expanded = true
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        failed = true
                        notifyError(AppContext.getString(com.shifenmiao.core.R.string.comment_network_error))
                    } finally {
                        loading = false
                    }
                }
            }
        }
    }
}
