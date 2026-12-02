/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.shifenmiao.network.repository

import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.remote.FontCatalogDto
import com.shifenmiao.network.api.ApiService
import com.t8rin.imagetoolbox.core.utils.LocaleUtils
import com.wanbaohe.core.settings.domain.FontCatalogRemoteDataSource
import com.wanbaohe.core.settings.domain.FontCatalogRequest
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class ApiFontCatalogDataSource @Inject constructor(
    private val apiService: ApiService,
) : FontCatalogRemoteDataSource {

    override fun currentRequest(): FontCatalogRequest {
        val locale = LocaleUtils.getCurrentLocaleTag()
        val channel = when (FlavorType.fromName()) {
            FlavorType.GOOGLE -> "google"
            FlavorType.FOSS -> "foss"
            else -> "domestic"
        }
        val region = Locale.forLanguageTag(locale).country
            .ifBlank { Locale.getDefault().country }
            .uppercase(Locale.ROOT)
            .takeIf { it.length == 2 }
            .orEmpty()
        return FontCatalogRequest(locale, channel, region)
    }

    override suspend fun fetch(request: FontCatalogRequest): FontCatalogDto {
        val response = apiService.fetchFontCatalog(
            channel = request.channel,
            region = request.region.takeIf { it.isNotEmpty() },
        )
        if (!response.isSuccessful) throw IOException("Font catalog HTTP ${response.code()}")
        return response.body()?.data ?: throw IOException("Empty font catalog response")
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal interface FontCatalogNetworkModule {
    @Binds
    fun bindFontCatalogRemoteDataSource(
        impl: ApiFontCatalogDataSource,
    ): FontCatalogRemoteDataSource
}
