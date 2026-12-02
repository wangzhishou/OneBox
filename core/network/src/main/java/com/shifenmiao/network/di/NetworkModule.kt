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

package com.shifenmiao.network.di

import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.model.ModelProvider
import com.shifenmiao.network.BuildConfig
import com.shifenmiao.network.NetworkBuilder
import com.shifenmiao.network.NetworkBuilder.cache
import com.shifenmiao.network.api.AnthropicCompatibleService
import com.shifenmiao.network.api.ApiService
import com.shifenmiao.network.api.BaiduImageProcessApiService
import com.shifenmiao.network.api.BoardGameEngineService
import com.shifenmiao.network.api.DocConvertApiService
import com.shifenmiao.network.api.JevService
import com.shifenmiao.network.api.OpenAICompatibleService
import com.shifenmiao.network.api.OpenAIWithApiKeyService
import com.shifenmiao.network.api.OwnProxyAIService
import com.shifenmiao.network.api.XiangqiEngineService
import com.shifenmiao.network.downloader.HtmlDownloader
import com.shifenmiao.network.downloader.OkHttpHtmlDownloader
import com.shifenmiao.network.interceptor.AuthInterceptor
import com.shifenmiao.network.interceptor.CacheInterceptor
import com.shifenmiao.network.interceptor.DynamicBaseUrlInterceptor
import com.shifenmiao.network.interceptor.ErrorHandlingInterceptor
import com.shifenmiao.network.interceptor.GlobalParamsInterceptor
import com.shifenmiao.network.interceptor.UnauthorizedInterceptor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
object NetworkModule {

    @Singleton
    @Provides
    fun provideHtmlDownloader(): HtmlDownloader {
        return OkHttpHtmlDownloader()
    }


    @Singleton
    @Provides
    @Named("DynamicBaseUrlInterceptor")
    fun provideDynamicBaseUrlInterceptor(): DynamicBaseUrlInterceptor {
        return DynamicBaseUrlInterceptor {
            NetworkBuilder.getBaseUrl()
        }
    }

    @Singleton
    @Provides
    @Named("DefaultOkHttpClient")
    fun provideOkHttpClient(
        @Named("DynamicBaseUrlInterceptor") dynamicBaseUrlInterceptor: DynamicBaseUrlInterceptor
    ) = OkHttpClient.Builder()
        .cache(cache)
        .addInterceptor(dynamicBaseUrlInterceptor)
        .addInterceptor(AuthInterceptor()) // 请求头带上鉴权信息
        .addInterceptor(GlobalParamsInterceptor()) // 如果需要添加拦截器
        .addInterceptor(CacheInterceptor())
        .addInterceptor(UnauthorizedInterceptor())
        .addInterceptor(ErrorHandlingInterceptor())
        .connectTimeout(NetworkBuilder.getTimeOut(), TimeUnit.MINUTES)
        .readTimeout(NetworkBuilder.getTimeOut(), TimeUnit.MINUTES)
        .writeTimeout(NetworkBuilder.getTimeOut(), TimeUnit.MINUTES)
        .addInterceptor(NetworkBuilder.provideSseSafeHttpLoggingInterceptor())
        .build()

    @Singleton
    @Provides
    @Named("OkHttpClientForBaiduOcr")
    fun provideOkHttpClientForBaiduOcr() = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor()) // 请求头带上鉴权信息
        .addInterceptor(GlobalParamsInterceptor()) // 如果需要添加拦截器
        .addInterceptor(CacheInterceptor())
        .addInterceptor(UnauthorizedInterceptor())
        .addInterceptor(ErrorHandlingInterceptor())
        .connectTimeout(NetworkBuilder.getTimeOut(), TimeUnit.MINUTES)
        .readTimeout(NetworkBuilder.getTimeOut(), TimeUnit.MINUTES)
        .writeTimeout(NetworkBuilder.getTimeOut(), TimeUnit.MINUTES)
        .addInterceptor(ErrorHandlingInterceptor())
        .addInterceptor(NetworkBuilder.provideHttpLoggingInterceptor())
        .build()

    @Singleton
    @Provides
    @Named("OpenAICompatibleOkHttpClient")
    // 直连 OpenAI-compatible 请求通过 OpenAICompatibleService 的 @Header("Authorization")
    // 按引擎配置单独传递鉴权信息；这里不要挂 AuthInterceptor，避免在用户未配置
    // provider token 时把 App 登录 token / 远端 accessToken 发到第三方直连地址。
    //
    // 流式 SSE 友好的超时配置：
    //  - connectTimeout 30s：建连阶段不应过长；
    //  - readTimeout 60s：作为"两次 chunk 之间最大空闲"。OkHttp 对 SSE 的 readTimeout
    //    指的是 socket 单次 read 的最大空闲时间，而不是整次响应的总时长；服务端只要保持
    //    定期发送 chunk（哪怕是 keep-alive 注释行）就不会超时；
    //  - writeTimeout 30s：上传体不大，30s 足够；
    //  - callTimeout 0：不限制整次请求的总时长（长回答可能持续数分钟）；
    //  - pingInterval 20s：HTTP/2 下主动 PING，便于尽早发现半开连接；
    //  - retryOnConnectionFailure true：建连/IO 抖动时由 OkHttp 自动重试一次。
    fun provideOpenAICompatibleOkHttpClient(): OkHttpClient {
        val appVersion = BuildConfig.VersionName
            .takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) }
            ?: BuildConfig.VersionCode

        return OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "OneBox/$appVersion (Android ${android.os.Build.VERSION.SDK_INT})")
                .build()
            chain.proceed(request)
        }
        .addInterceptor(ErrorHandlingInterceptor())
        .addInterceptor(NetworkBuilder.provideSseSafeHttpLoggingInterceptor())
        .build()
    }

    // Gson → kotlinx.serialization 迁移完成(阶段⑤b):全站统一 kotlinx converter
    @Singleton
    @Provides
    @Named("DefaultRetrofit")
    fun provideDefaultRetrofit(@Named("DefaultOkHttpClient") okHttpClient: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(NetworkBuilder.getBaseUrl())
            .addConverterFactory(ModelProvider.AppJson.asConverterFactory("application/json".toMediaType()))
            .client(okHttpClient)
            .build()
    }

    @Singleton
    @Provides
    @Named("OpenAICompatibleRetrofit")
    fun provideOpenAICompatibleRetrofit(
        @Named("OpenAICompatibleOkHttpClient") okHttpClient: OkHttpClient
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl(UrlConstants.OPENAI_BASE_URL)
            .addConverterFactory(ModelProvider.AppJson.asConverterFactory("application/json".toMediaType()))
            .client(okHttpClient)
            .build()
    }

    // BaiduOcrRetrofit 仅服务 DocConvertApiService / BaiduImageProcessApiService
    @Singleton
    @Provides
    @Named("BaiduOcrRetrofit")
    fun provideBaiduOcrRetrofit(@Named("OkHttpClientForBaiduOcr") okHttpClient: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(UrlConstants.BAIDU_OCR_BASE_URL.ifBlank { "http://localhost/" })
            .addConverterFactory(ModelProvider.AppJson.asConverterFactory("application/json".toMediaType()))
            .client(okHttpClient)
            .build()
    }

    @Provides
    @Singleton
    fun provideApiService(@Named("DefaultRetrofit") retrofit: Retrofit): ApiService =
        retrofit.create(ApiService::class.java)

    @Provides
    @Singleton
    fun provideDocConvertApiService(@Named("BaiduOcrRetrofit") retrofit: Retrofit): DocConvertApiService =
        retrofit.create(DocConvertApiService::class.java)

    @Provides
    @Singleton
    fun provideBaiduImageProcessApiService(@Named("BaiduOcrRetrofit") retrofit: Retrofit): BaiduImageProcessApiService =
        retrofit.create(BaiduImageProcessApiService::class.java)


    @Provides
    @Singleton
    fun provideOpenAICompatibleService(
        @Named("OpenAICompatibleRetrofit") retrofit: Retrofit
    ): OpenAICompatibleService = retrofit.create(OpenAICompatibleService::class.java)

    @Provides
    @Singleton
    fun provideOwnProxyAIService(@Named("DefaultRetrofit") retrofit: Retrofit): OwnProxyAIService =
        retrofit.create(OwnProxyAIService::class.java)

    @Provides
    @Singleton
    @Named("JevProxyService")
    // 代理路由走 DefaultRetrofit: AuthInterceptor 注入 App 登录 JWT
    fun provideJevProxyService(@Named("DefaultRetrofit") retrofit: Retrofit): JevService =
        retrofit.create(JevService::class.java)

    @Provides
    @Singleton
    fun provideXiangqiEngineService(@Named("DefaultRetrofit") retrofit: Retrofit): XiangqiEngineService =
        retrofit.create(XiangqiEngineService::class.java)

    @Provides
    @Singleton
    fun provideBoardGameEngineService(@Named("DefaultRetrofit") retrofit: Retrofit): BoardGameEngineService =
        retrofit.create(BoardGameEngineService::class.java)

    @Provides
    @Singleton
    @Named("JevDirectService")
    // 直连 typesafe.ai 走 OpenAICompatibleRetrofit: 不挂 AuthInterceptor,
    // 避免把 App 登录 JWT 泄露给第三方, 用户 key 由 @Header 按引擎配置传递
    fun provideJevDirectService(@Named("OpenAICompatibleRetrofit") retrofit: Retrofit): JevService =
        retrofit.create(JevService::class.java)

    @Provides
    @Singleton
    fun provideOpenAIWithApiKeyService(
        @Named("OpenAICompatibleRetrofit") retrofit: Retrofit
    ): OpenAIWithApiKeyService = retrofit.create(OpenAIWithApiKeyService::class.java)

    @Provides
    @Singleton
    fun provideAnthropicCompatibleService(
        @Named("OpenAICompatibleRetrofit") retrofit: Retrofit
    ): AnthropicCompatibleService = retrofit.create(AnthropicCompatibleService::class.java)


}
