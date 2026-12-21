/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source. The com.t8rin.* package name is retained
 * only for compatibility with the existing upstream module layout.
 *
 * Origin: OneBox original work (upstream package name retained)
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

package com.t8rin.imagetoolbox.feature.settings.data

import android.net.Uri
import com.shifenmiao.database.theme.dao.ThemePresetDao
import com.shifenmiao.database.theme.entity.ThemePresetEntity
import com.t8rin.imagetoolbox.core.domain.coroutines.AppScope
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.settings.domain.ThemeRepository
import com.t8rin.imagetoolbox.core.settings.domain.model.AppThemePreset
import com.t8rin.imagetoolbox.core.settings.domain.model.GradientBackgroundStyle
import com.t8rin.imagetoolbox.core.settings.domain.model.NightMode
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidThemeRepository @Inject constructor(
    private val themePresetDao: ThemePresetDao,
    private val storage: AppStorageRegistry,
    private val dispatchers: DispatchersHolder,
    appScope: AppScope,
) : ThemeRepository {

    /**
     * 单例内共享的热流 —— 各 UI 入口(抽屉/弹窗/显示设置)直接拿到最近一次的列表,
     * 避免每次打开都先渲染纯内置列表一帧再跳动。
     */
    private val themesFlow: StateFlow<List<AppThemePreset>> = themePresetDao.observeAll()
        .map { userEntities ->
            AppThemePreset.builtinThemes + userEntities.map { it.toDomain() }
        }
        .stateIn(appScope, SharingStarted.Eagerly, AppThemePreset.builtinThemes)

    override fun observeAllThemes(): Flow<List<AppThemePreset>> = themesFlow

    override val themesSnapshot: List<AppThemePreset> get() = themesFlow.value

    override suspend fun getAllThemes(): List<AppThemePreset> {
        return AppThemePreset.builtinThemes + themePresetDao.getAll().map { it.toDomain() }
    }

    override suspend fun saveUserTheme(preset: AppThemePreset) {
        // upsert 时保留原创建时间, 避免编辑后 createdAt 被重置成当前时间
        val existing = themePresetDao.getById(preset.id)
        themePresetDao.upsert(
            preset.toEntity(createdAt = existing?.createdAt ?: System.currentTimeMillis())
        )
        if (existing?.customBackgroundImageUri != preset.customBackgroundImageUri) {
            deleteUnusedBackground(existing?.customBackgroundImageUri)
        }
    }

    override suspend fun deleteUserTheme(id: String) {
        val background = themePresetDao.getById(id)?.customBackgroundImageUri
        themePresetDao.deleteById(id)
        deleteUnusedBackground(background)
    }

    // 复制的主题共用背景文件。只回收主题目录中已无预设引用的文件，绝不删除用户原图。
    private suspend fun deleteUnusedBackground(source: String?) {
        if (source == null) return
        val uri = Uri.parse(source)
        if (uri.scheme != "file") return
        val name = uri.lastPathSegment ?: return
        if (!name.startsWith("user_") || !name.endsWith(".webp") || '/' in name) return
        try {
            withContext(dispatchers.ioDispatcher) {
                val file = storage.file(StorageDirectory.THEME_BACKGROUNDS, name, createParent = false)
                if (Uri.fromFile(file) == uri && !themePresetDao.usesBackground(source)) {
                    file.delete()
                }
            }
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
        }
    }

    private fun ThemePresetEntity.toDomain(): AppThemePreset = AppThemePreset(
        id = id,
        name = name,
        colorTupleString = colorTupleString,
        nightMode = NightMode.fromOrdinal(nightMode) ?: NightMode.System,
        isDynamicColors = isDynamicColors,
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        isLiquidGlassEnabled = isLiquidGlassEnabled,
        isMeshGradientBackgroundEnabled = isMeshGradientBackgroundEnabled,
        gradientBackgroundStyle = GradientBackgroundStyle.fromOrdinal(gradientBackgroundStyle),
        glassBaseAlpha = glassBaseAlpha,
        glassBorderAlpha = glassBorderAlpha,
        drawContainerShadows = drawContainerShadows,
        cornerRadiusScale = cornerRadiusScale,
        customBackgroundImageUri = customBackgroundImageUri,
        isBuiltin = false,
    )

    private fun AppThemePreset.toEntity(createdAt: Long): ThemePresetEntity = ThemePresetEntity(
        id = id,
        name = name,
        colorTupleString = colorTupleString,
        nightMode = nightMode.ordinal,
        isDynamicColors = isDynamicColors,
        isGlassmorphismEnabled = isGlassmorphismEnabled,
        isLiquidGlassEnabled = isLiquidGlassEnabled,
        isMeshGradientBackgroundEnabled = isMeshGradientBackgroundEnabled,
        gradientBackgroundStyle = gradientBackgroundStyle.ordinal2,
        glassBaseAlpha = glassBaseAlpha,
        glassBorderAlpha = glassBorderAlpha,
        drawContainerShadows = drawContainerShadows,
        cornerRadiusScale = cornerRadiusScale,
        customBackgroundImageUri = customBackgroundImageUri,
        createdAt = createdAt,
        updatedAt = System.currentTimeMillis(),
    )
}
