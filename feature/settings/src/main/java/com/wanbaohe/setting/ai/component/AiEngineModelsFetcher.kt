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

package com.wanbaohe.setting.ai.component

import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.model.ai.AuthType
import com.shifenmiao.model.ai.openai.OpenAIModelItem
import com.shifenmiao.network.AiRequestUrlResolver
import com.shifenmiao.network.api.AnthropicCompatibleService
import com.shifenmiao.network.api.OpenAICompatibleService
import com.shifenmiao.network.api.OpenAIWithApiKeyService
import okhttp3.HttpUrl.Companion.toHttpUrl
import javax.inject.Inject

/**
 * 拉取服务商模型列表（GET `{base}/{version}/models`），新增页与详情页共用。
 *
 * 先合成最终请求地址，再从完整 path 推导版本前缀，覆盖版本段位于 base URL
 * （如 `{base}/api/v3` + `chat/completions`）或完整 URL 路径中的情况。
 * 没有版本段时退回接口所在目录；path 为空且 base 不含版本段时追加 `models`。
 */
internal class AiEngineModelsFetcher @Inject constructor(
    private val openAICompatibleService: OpenAICompatibleService,
    private val openAIWithApiKeyService: OpenAIWithApiKeyService,
    private val anthropicCompatibleService: AnthropicCompatibleService,
) {

    suspend fun fetch(engine: AiEngine): Result<List<OpenAIModelItem>> = runCatching {
        val url = buildModelsListUrl(engine)
        val response = when {
            engine.requestProtocol == AiRequestProtocol.ANTHROPIC_COMPATIBLE -> {
                val token = engine.authorizationCode.takeIf { it.isNotBlank() }
                val apiKey = token.takeIf { engine.authType == AuthType.API_KEY }
                val authorization = token
                    .takeIf { engine.authType == AuthType.BEARER }
                    ?.let { "Bearer $it" }
                anthropicCompatibleService.listModels(
                    url = url,
                    apiKey = apiKey,
                    authorization = authorization,
                )
            }

            engine.authType == AuthType.NONE -> openAICompatibleService.listModels(
                url = url,
                authorization = null,
            )

            engine.authType == AuthType.API_KEY -> openAIWithApiKeyService.listModels(
                url = url,
                apiKey = engine.authorizationCode,
            )

            else -> openAICompatibleService.listModels(
                url = url,
                authorization = engine.authorizationCode
                    .takeIf { it.isNotBlank() }
                    ?.let { "Bearer $it" },
            )
        }
        check(response.isSuccessful) { "HTTP ${response.code()}" }
        response.body()?.data.orEmpty()
    }

    private fun buildModelsListUrl(engine: AiEngine): String {
        val configuredPath = StringUtils.normalizeApiPath(engine.requestPath)
        val requestTarget = AiRequestUrlResolver.joinUrl(
            baseUrl = StringUtils.normalizeApiBaseUrl(engine.requestUrl),
            path = configuredPath,
        )
        require(StringUtils.isValidUrl(requestTarget)) { "Invalid API URL: $requestTarget" }
        val requestUrl = requestTarget.toHttpUrl()
        val pathSegments = requestUrl.encodedPathSegments.filter { it.isNotBlank() }
        val versionIndex = pathSegments.indexOfLast { VERSION_SEGMENT.matches(it) }
        val modelsPathSegments = when {
            versionIndex >= 0 -> pathSegments.take(versionIndex + 1)
            configuredPath.isBlank() -> pathSegments
            else -> pathSegments.dropLast(1)
        } + "models"
        val modelsPath = modelsPathSegments.joinToString("/")
        val origin = requestUrl.newBuilder()
            .encodedPath("/")
            .query(null)
            .fragment(null)
            .build()
            .toString()
        val querySuffix = requestUrl.encodedQuery?.let { "?$it" }.orEmpty()
        return AiRequestUrlResolver.joinUrl(origin, modelsPath) + querySuffix
    }

    private companion object {
        private val VERSION_SEGMENT = Regex("^v\\d+(?:beta\\d*|alpha\\d*)?$", RegexOption.IGNORE_CASE)
    }
}
