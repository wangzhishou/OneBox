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

package com.wanbaohe.colortools.domain

import android.content.Context
import android.util.Log
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.t8rin.imagetoolbox.core.domain.model.ColorPalette
import com.t8rin.imagetoolbox.core.resources.R as CoreResourcesR
import com.t8rin.imagetoolbox.core.settings.domain.SettingsManager
import com.wanbaohe.colortools.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 调色板领域服务（无 UI 依赖）。
 *
 * UI（[com.wanbaohe.colortools.presentation.screenLogic.ColorToolsComponent]）与
 * AI Agent 工具共用本服务，通过 [Mutex] 串行化 DataStore 的 read-modify-write，
 * 并在成功写操作后统一写入 [ActivityLogRecorder]。
 */
@Singleton
class ColorPaletteService @Inject constructor(
    private val settingsManager: SettingsManager,
    private val activityLogRecorder: ActivityLogRecorder,
    @ApplicationContext private val context: Context
) {
    private val writeMutex = Mutex()

    suspend fun listPalettes(): List<ColorPalette> =
        settingsManager.getSettingsState().customPalettes

    /**
     * 切换当前选中调色板：同样纳入 [writeMutex]，且非空 id 须确认仍存在，
     * 避免与并发删除竞争把已删 id 写回。
     */
    suspend fun selectPalette(paletteId: String?) = writeMutex.withLock {
        if (paletteId == null) {
            settingsManager.setSelectedPaletteId(null)
            return@withLock
        }
        val palettes = settingsManager.getSettingsState().customPalettes
        if (palettes.any { it.id == paletteId }) {
            settingsManager.setSelectedPaletteId(paletteId)
        }
    }

    suspend fun createPalette(
        rawName: String,
        colors: List<Int> = emptyList(),
        selectAfterCreate: Boolean = true,
        actorType: String = ACTOR_USER,
        source: String = SOURCE_UI
    ): PaletteCreateResult = writeMutex.withLock {
        val name = rawName.trim().take(ColorPalette.MAX_NAME_LENGTH)
        if (name.isEmpty()) return PaletteCreateResult.InvalidName

        val palettes = settingsManager.getSettingsState().customPalettes
        if (palettes.any { it.name.equals(name, ignoreCase = true) }) {
            return PaletteCreateResult.DuplicateName
        }
        if (palettes.size >= ColorPalette.MAX_PALETTES) {
            return PaletteCreateResult.PaletteLimitReached
        }

        val normalizedColors = colors.distinct().take(ColorPalette.MAX_COLORS)
        val palette = ColorPalette(
            id = UUID.randomUUID().toString(),
            name = name,
            colors = normalizedColors,
            updatedAtMillis = System.currentTimeMillis()
        )
        settingsManager.setCustomPalettes(palettes + palette)
        if (selectAfterCreate) {
            settingsManager.setSelectedPaletteId(palette.id)
        }
        recordLogSafely(
            paletteId = palette.id,
            paletteName = palette.name,
            actorType = actorType,
            actionType = ACTION_CREATE,
            source = source,
            title = context.getString(R.string.activity_log_palette_created, palette.name),
            description = colorCountSummary(palette.colors.size)
        )
        PaletteCreateResult.Success(palette)
    }

    suspend fun renamePalette(
        paletteId: String,
        rawName: String,
        actorType: String = ACTOR_USER,
        source: String = SOURCE_UI
    ): PaletteRenameResult = writeMutex.withLock {
        val name = rawName.trim().take(ColorPalette.MAX_NAME_LENGTH)
        if (name.isEmpty()) return PaletteRenameResult.InvalidName

        val palettes = settingsManager.getSettingsState().customPalettes
        val existing = palettes.firstOrNull { it.id == paletteId }
            ?: return PaletteRenameResult.NotFound
        if (palettes.any { it.id != paletteId && it.name.equals(name, ignoreCase = true) }) {
            return PaletteRenameResult.DuplicateName
        }
        val updated = existing.copy(
            name = name,
            updatedAtMillis = System.currentTimeMillis()
        )
        settingsManager.setCustomPalettes(
            palettes.map { if (it.id == paletteId) updated else it }
        )
        recordLogSafely(
            paletteId = updated.id,
            paletteName = updated.name,
            actorType = actorType,
            actionType = ACTION_UPDATE,
            source = source,
            title = context.getString(R.string.activity_log_palette_updated, updated.name),
            description = colorCountSummary(updated.colors.size)
        )
        PaletteRenameResult.Success(updated)
    }

    suspend fun addColor(
        paletteId: String,
        argb: Int,
        actorType: String = ACTOR_USER,
        source: String = SOURCE_UI
    ): PaletteAddColorResult = writeMutex.withLock {
        val palettes = settingsManager.getSettingsState().customPalettes
        val existing = palettes.firstOrNull { it.id == paletteId }
            ?: return PaletteAddColorResult.NotFound
        if (existing.contains(argb)) return PaletteAddColorResult.AlreadyExists
        if (existing.colors.size >= ColorPalette.MAX_COLORS) {
            return PaletteAddColorResult.PaletteFull
        }

        val updated = existing.prepending(argb)
        settingsManager.setCustomPalettes(
            palettes.map { if (it.id == paletteId) updated else it }
        )
        recordLogSafely(
            paletteId = updated.id,
            paletteName = updated.name,
            actorType = actorType,
            actionType = ACTION_UPDATE,
            source = source,
            title = context.getString(R.string.activity_log_palette_updated, updated.name),
            description = colorCountSummary(updated.colors.size)
        )
        PaletteAddColorResult.Success(updated)
    }

    suspend fun addColors(
        paletteId: String,
        argbs: List<Int>,
        actorType: String = ACTOR_USER,
        source: String = SOURCE_UI
    ): PaletteBatchAddResult = writeMutex.withLock {
        val palettes = settingsManager.getSettingsState().customPalettes
        val existing = palettes.firstOrNull { it.id == paletteId }
            ?: return PaletteBatchAddResult.NotFound
        val room = ColorPalette.MAX_COLORS - existing.colors.size
        if (room <= 0) return PaletteBatchAddResult.PaletteFull

        val uniqueIncoming = argbs.distinct()
        val toAdd = uniqueIncoming.filterNot { existing.contains(it) }.take(room)
        if (toAdd.isEmpty()) return PaletteBatchAddResult.AlreadyContainsAll

        val updated = existing.prependingAll(toAdd)
        settingsManager.setCustomPalettes(
            palettes.map { if (it.id == paletteId) updated else it }
        )
        recordLogSafely(
            paletteId = updated.id,
            paletteName = updated.name,
            actorType = actorType,
            actionType = ACTION_UPDATE,
            source = source,
            title = context.getString(R.string.activity_log_palette_updated, updated.name),
            description = colorCountSummary(updated.colors.size)
        )
        PaletteBatchAddResult.Success(
            palette = updated,
            addedCount = toAdd.size,
            requestedCount = uniqueIncoming.size
        )
    }

    suspend fun removeColor(
        paletteId: String,
        argb: Int,
        actorType: String = ACTOR_USER,
        source: String = SOURCE_UI
    ): ColorPalette? = writeMutex.withLock {
        val palettes = settingsManager.getSettingsState().customPalettes
        val existing = palettes.firstOrNull { it.id == paletteId } ?: return null
        if (!existing.contains(argb)) return existing

        val updated = existing.removing(argb)
        settingsManager.setCustomPalettes(
            palettes.map { if (it.id == paletteId) updated else it }
        )
        recordLogSafely(
            paletteId = updated.id,
            paletteName = updated.name,
            actorType = actorType,
            actionType = ACTION_UPDATE,
            source = source,
            title = context.getString(R.string.activity_log_palette_updated, updated.name),
            description = colorCountSummary(updated.colors.size)
        )
        updated
    }

    /**
     * 按名称新建或更新调色板（供 AI `palette_save` 及批量保存复用）。
     *
     * @param append 为 true 时将新色置顶合入已有色板（与 [ColorPalette.prependingAll] 一致）；
     *               为 false 时覆盖原有颜色。
     */
    suspend fun savePaletteByName(
        rawName: String,
        colors: List<Int>,
        append: Boolean,
        actorType: String = ACTOR_AGENT,
        source: String = SOURCE_AGENT_SAVE
    ): PaletteSaveResult = writeMutex.withLock {
        val name = rawName.trim().take(ColorPalette.MAX_NAME_LENGTH)
        if (name.isEmpty()) return PaletteSaveResult.InvalidName

        val uniqueIncoming = colors.distinct()
        if (uniqueIncoming.isEmpty()) return PaletteSaveResult.EmptyColors

        val palettes = settingsManager.getSettingsState().customPalettes
        val existing = palettes.firstOrNull { it.name.equals(name, ignoreCase = true) }
        if (existing == null && palettes.size >= ColorPalette.MAX_PALETTES) {
            return PaletteSaveResult.PaletteLimitReached
        }

        val now = System.currentTimeMillis()
        val normalizedColors = uniqueIncoming.take(ColorPalette.MAX_COLORS)
        val updated: ColorPalette
        val addedCount: Int
        val truncated: Boolean
        when {
            existing == null -> {
                updated = ColorPalette(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    colors = normalizedColors,
                    updatedAtMillis = now
                )
                addedCount = normalizedColors.size
                truncated = normalizedColors.size < uniqueIncoming.size
            }

            append -> {
                val eligibleNewCount = uniqueIncoming.count { !existing.contains(it) }
                updated = existing.prependingAll(uniqueIncoming, now)
                    .copy(name = name, updatedAtMillis = now)
                addedCount = updated.colors.size - existing.colors.size
                truncated = addedCount < eligibleNewCount
            }

            else -> {
                updated = existing.copy(
                    name = name,
                    colors = normalizedColors,
                    updatedAtMillis = now
                )
                addedCount = normalizedColors.size
                truncated = normalizedColors.size < uniqueIncoming.size
            }
        }

        val newPalettes = if (existing == null) {
            palettes + updated
        } else {
            palettes.map { if (it.id == existing.id) updated else it }
        }
        settingsManager.setCustomPalettes(newPalettes)

        val created = existing == null
        recordLogSafely(
            paletteId = updated.id,
            paletteName = updated.name,
            actorType = actorType,
            actionType = if (created) ACTION_CREATE else ACTION_UPDATE,
            source = source,
            title = context.getString(
                if (created) R.string.activity_log_palette_created else R.string.activity_log_palette_updated,
                updated.name
            ),
            description = colorCountSummary(updated.colors.size)
        )
        PaletteSaveResult.Success(
            palette = updated,
            created = created,
            requestedCount = uniqueIncoming.size,
            addedCount = addedCount,
            truncated = truncated
        )
    }

    suspend fun deletePalette(
        id: String? = null,
        name: String? = null,
        actorType: String = ACTOR_USER,
        source: String = SOURCE_UI
    ): PaletteDeleteResult = writeMutex.withLock {
        val trimmedId = id?.trim().orEmpty()
        val trimmedName = name?.trim().orEmpty()
        if (trimmedId.isEmpty() && trimmedName.isEmpty()) {
            return PaletteDeleteResult.MissingTarget
        }

        val palettes = settingsManager.getSettingsState().customPalettes
        val target = if (trimmedId.isNotEmpty()) {
            palettes.firstOrNull { it.id == trimmedId }
        } else {
            palettes.firstOrNull { it.name.equals(trimmedName, ignoreCase = true) }
        } ?: return PaletteDeleteResult.NotFound(existingPalettes = palettes)

        val remaining = palettes.filterNot { it.id == target.id }
        settingsManager.setCustomPalettes(remaining)

        val currentSelectedId = settingsManager.getSettingsState().selectedPaletteId
        if (currentSelectedId == target.id) {
            settingsManager.setSelectedPaletteId(remaining.firstOrNull()?.id)
        }

        recordLogSafely(
            paletteId = target.id,
            paletteName = target.name,
            actorType = actorType,
            actionType = ACTION_DELETE,
            source = source,
            title = context.getString(R.string.activity_log_palette_deleted, target.name),
            description = colorCountSummary(target.colors.size)
        )
        PaletteDeleteResult.Success(deleted = target, remainingCount = remaining.size)
    }

    private fun colorCountSummary(count: Int): String =
        context.resources.getQuantityString(CoreResourcesR.plurals.color_count, count, count)

    private suspend fun recordLogSafely(
        paletteId: String,
        paletteName: String,
        actorType: String,
        actionType: String,
        source: String,
        title: String,
        description: String
    ) {
        try {
            activityLogRecorder.recordColorPalette(
                paletteId = paletteId,
                paletteName = paletteName,
                actorType = actorType,
                actionType = actionType,
                source = source,
                title = title,
                description = description,
                appTitle = context.getString(CoreResourcesR.string.color_tools)
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Failed to record color palette activity log", error)
        }
    }

    companion object {
        private const val TAG = "ColorPaletteService"
        const val ACTOR_USER = "USER"
        const val ACTOR_AGENT = "AGENT"
        const val SOURCE_UI = "color_tools_ui"
        const val SOURCE_AGENT_SAVE = "palette_save"
        const val SOURCE_AGENT_DELETE = "palette_delete"
        private const val ACTION_CREATE = "CREATE"
        private const val ACTION_UPDATE = "UPDATE"
        private const val ACTION_DELETE = "DELETE"
    }
}

sealed interface PaletteCreateResult {
    data class Success(val palette: ColorPalette) : PaletteCreateResult
    data object InvalidName : PaletteCreateResult
    data object DuplicateName : PaletteCreateResult
    data object PaletteLimitReached : PaletteCreateResult
}

sealed interface PaletteRenameResult {
    data class Success(val palette: ColorPalette) : PaletteRenameResult
    data object InvalidName : PaletteRenameResult
    data object DuplicateName : PaletteRenameResult
    data object NotFound : PaletteRenameResult
}

sealed interface PaletteAddColorResult {
    data class Success(val palette: ColorPalette) : PaletteAddColorResult
    data object NotFound : PaletteAddColorResult
    data object AlreadyExists : PaletteAddColorResult
    data object PaletteFull : PaletteAddColorResult
}

sealed interface PaletteBatchAddResult {
    data class Success(
        val palette: ColorPalette,
        val addedCount: Int,
        val requestedCount: Int
    ) : PaletteBatchAddResult
    data object NotFound : PaletteBatchAddResult
    data object PaletteFull : PaletteBatchAddResult
    data object AlreadyContainsAll : PaletteBatchAddResult
}

sealed interface PaletteSaveResult {
    data class Success(
        val palette: ColorPalette,
        val created: Boolean,
        val requestedCount: Int,
        val addedCount: Int,
        val truncated: Boolean
    ) : PaletteSaveResult
    data object InvalidName : PaletteSaveResult
    data object EmptyColors : PaletteSaveResult
    data object PaletteLimitReached : PaletteSaveResult
}

sealed interface PaletteDeleteResult {
    data class Success(val deleted: ColorPalette, val remainingCount: Int) : PaletteDeleteResult
    data object MissingTarget : PaletteDeleteResult
    data class NotFound(val existingPalettes: List<ColorPalette>) : PaletteDeleteResult
}
