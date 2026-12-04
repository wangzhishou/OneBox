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

package com.wanbaohe.draw.di

import android.content.Context
import android.graphics.Bitmap
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ImageTransformer
import com.t8rin.imagetoolbox.core.filters.domain.FilterProvider
import com.wanbaohe.core.ui.widget.editor.DrawBrushCapabilities
import com.wanbaohe.core.ui.widget.editor.DrawBrushCategory
import com.wanbaohe.core.ui.widget.editor.DrawBrushRegistry
import com.wanbaohe.core.ui.widget.editor.EditorInkCanvasDrawer
import com.wanbaohe.draw.data.DrawWorkbenchServiceImpl
import com.wanbaohe.draw.data.strategies.InkBrushStrategy
import com.wanbaohe.draw.data.strategies.PathEffectBrushStrategy
import com.wanbaohe.draw.data.strategies.SpotHealBrushStrategy
import com.wanbaohe.draw.data.strategies.VectorAndCreativeBrushStrategy
import com.wanbaohe.draw.domain.DrawBrush
import com.wanbaohe.draw.domain.DrawWorkbenchService
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DrawWorkbenchModule {

    @Binds
    @Singleton
    abstract fun bindDrawWorkbenchService(
        impl: DrawWorkbenchServiceImpl,
    ): DrawWorkbenchService

    companion object {
        @Provides
        @Singleton
        fun provideDrawBrushRegistry(
            @ApplicationContext context: Context,
            imageGetter: ImageGetter<Bitmap>,
            imageTransformer: ImageTransformer<Bitmap>,
            filterProvider: FilterProvider<Bitmap>,
        ): DrawBrushRegistry {
            val sharedInkDrawer = EditorInkCanvasDrawer()
            return DrawBrushRegistry(
                strategies = listOf(
                    InkBrushStrategy(DrawBrush.ID_INK_PENCIL, sharedInkDrawer),
                    InkBrushStrategy(DrawBrush.ID_INK_PEN, sharedInkDrawer),
                    InkBrushStrategy(DrawBrush.ID_INK_BRUSH, sharedInkDrawer),
                    InkBrushStrategy(DrawBrush.ID_INK_HIGHLIGHTER, sharedInkDrawer),
                    PathEffectBrushStrategy(DrawBrush.ID_PRIVACY_BLUR, imageTransformer, filterProvider),
                    PathEffectBrushStrategy(DrawBrush.ID_PIXELATION, imageTransformer, filterProvider),
                    PathEffectBrushStrategy(DrawBrush.ID_CUSTOM_FILTER, imageTransformer, filterProvider),
                    SpotHealBrushStrategy(imageTransformer, filterProvider),
                    VectorAndCreativeBrushStrategy(
                        id = DrawBrush.ID_NEON,
                        category = DrawBrushCategory.CREATIVE,
                        capabilities = DrawBrushCapabilities(
                            supportsColor = true,
                            supportsAlpha = false,
                            supportsSoftness = true,
                            supportsPathModes = true,
                            supportsLineStyle = true,
                        ),
                        context = context,
                        imageGetter = imageGetter,
                    ),
                    VectorAndCreativeBrushStrategy(
                        id = DrawBrush.ID_TEXT,
                        category = DrawBrushCategory.CREATIVE,
                        capabilities = DrawBrushCapabilities(
                            supportsColor = true,
                            supportsAlpha = true,
                            supportsSoftness = true,
                            supportsPathModes = true,
                            supportsLineStyle = false,
                        ),
                        context = context,
                        imageGetter = imageGetter,
                    ),
                    VectorAndCreativeBrushStrategy(
                        id = DrawBrush.ID_IMAGE_STAMP,
                        category = DrawBrushCategory.CREATIVE,
                        capabilities = DrawBrushCapabilities(
                            supportsColor = false,
                            supportsAlpha = true,
                            supportsSoftness = true,
                            supportsPathModes = true,
                            supportsLineStyle = false,
                            strokeWidthRange = 10f..120f,
                        ),
                        context = context,
                        imageGetter = imageGetter,
                    ),
                    VectorAndCreativeBrushStrategy(
                        id = DrawBrush.ID_VECTOR_PATH,
                        category = DrawBrushCategory.CREATIVE,
                        capabilities = DrawBrushCapabilities(
                            supportsColor = true,
                            supportsAlpha = true,
                            supportsSoftness = true,
                            supportsPathModes = true,
                            supportsLineStyle = true,
                        ),
                        context = context,
                        imageGetter = imageGetter,
                    ),
                    VectorAndCreativeBrushStrategy(
                        id = DrawBrush.ID_ERASER,
                        category = DrawBrushCategory.CREATIVE,
                        capabilities = DrawBrushCapabilities(
                            supportsColor = false,
                            supportsAlpha = false,
                            supportsSoftness = true,
                            supportsPathModes = true,
                            supportsLineStyle = false,
                        ),
                        context = context,
                        imageGetter = imageGetter,
                    ),
                )
            )
        }
    }
}
