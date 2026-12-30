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

package com.wanbaohe.core.storage

/**
 * 旧目录根类型，供首次访问时执行一次性原子迁移。
 */
enum class LegacyRoot {
    FILES_DIR,
    CACHE_DIR,
}

/**
 * 历史遗留目录描述符。
 */
data class LegacyDirRef(
    val root: LegacyRoot,
    val relativePath: String,
)

/**
 * 全 App 唯一目录注册清单。
 *
 * 业务与基础模块不得直接拼接 `context.filesDir` / `context.cacheDir` / `getExternalFilesDir`，
 * 必须在此登记后通过 [AppStorageRegistry.dir] 获取目录。
 */
enum class StorageDirectory(
    val tier: StorageTier,
    val relativePath: String,
    val includedInUserBackup: Boolean = false,
    val legacyDirs: List<LegacyDirRef> = emptyList(),
) {
    // ── Tier 1: 用户持久资产 (filesDir) ────────────────────────────────────
    TEXT_CARD_PROJECTS(
        tier = StorageTier.USER_DATA,
        relativePath = "text-card",
        includedInUserBackup = true,
    ),
    IMAGE_STUDIO_PROJECTS(
        tier = StorageTier.USER_DATA,
        relativePath = "image-studio",
        includedInUserBackup = true,
    ),
    SIGNATURES(
        tier = StorageTier.USER_DATA,
        relativePath = "signatures",
        includedInUserBackup = true,
    ),
    THEME_BACKGROUNDS(
        tier = StorageTier.USER_DATA,
        relativePath = "theme-backgrounds",
        includedInUserBackup = true,
    ),
    CUSTOM_FONTS(
        tier = StorageTier.USER_DATA,
        relativePath = "customFonts",
        includedInUserBackup = true,
    ),
    OCR_HISTORY(
        tier = StorageTier.USER_DATA,
        relativePath = "ocr_history",
        includedInUserBackup = true,
    ),
    EDITOR_MEDIA(
        tier = StorageTier.USER_DATA,
        relativePath = "editor-media",
        includedInUserBackup = true,
    ),
    HOUSEHOLD_PHOTOS(
        tier = StorageTier.USER_DATA,
        relativePath = "household_item_photos",
        includedInUserBackup = true,
    ),
    WATERMARK_PRESETS(
        tier = StorageTier.USER_DATA,
        relativePath = "image-watermark",
        includedInUserBackup = true,
    ),
    DUEL_AVATARS(
        tier = StorageTier.USER_DATA,
        relativePath = "duel_avatars",
        includedInUserBackup = true,
    ),
    AI_DETECT_THUMBS(
        tier = StorageTier.USER_DATA,
        relativePath = "ai_detect_thumbs",
        includedInUserBackup = true,
    ),
    ICHING_HISTORY(
        tier = StorageTier.USER_DATA,
        relativePath = "iching",
        includedInUserBackup = true,
    ),
    VOICE_STUDIO_AUDIO(
        tier = StorageTier.USER_DATA,
        relativePath = "voice_studio",
        includedInUserBackup = true,
    ),

    /** 预留给私密空间（加密相册），与 FileProvider 隔离且默认不进明文自动备份。 */
    PRIVATE_VAULT(
        tier = StorageTier.USER_DATA,
        relativePath = "user/vault",
        includedInUserBackup = false,
    ),

    /** 本地全量备份包及 history.json，不纳入自身递归备份。 */
    BACKUPS(
        tier = StorageTier.USER_DATA,
        relativePath = "backup",
        includedInUserBackup = false,
    ),

    // ── Tier 2: 端侧模型与编译期推理缓存 (noBackupFilesDir) ─────────────────
    LLM_MODELS(
        tier = StorageTier.MODELS,
        relativePath = "models/llm",
        legacyDirs = listOf(LegacyDirRef(LegacyRoot.FILES_DIR, "local_models")),
    ),

    /**
     * LiteRT GPU/XNNPack 编译缓存（单模型可达 ~1.8GB）。
     * 必须落 `noBackupFilesDir` 而非 `cacheDir`：避免被系统 `installd` 按配额秒清，
     * 同时自动排除出 Android 云备份。
     */
    LLM_INFERENCE_CACHE(
        tier = StorageTier.MODELS,
        relativePath = "models/llm-cache",
        legacyDirs = listOf(LegacyDirRef(LegacyRoot.FILES_DIR, "litertlm_cache")),
    ),
    OCR_MODELS(
        tier = StorageTier.MODELS,
        relativePath = "models/ocr",
        legacyDirs = listOf(LegacyDirRef(LegacyRoot.FILES_DIR, "ocr_models")),
    ),
    CUTOUT_MODELS(
        tier = StorageTier.MODELS,
        relativePath = "models/cutout",
        legacyDirs = listOf(LegacyDirRef(LegacyRoot.FILES_DIR, "cutout_models")),
    ),
    BOARD_WEIGHTS(tier = StorageTier.MODELS, relativePath = "models/board"),
    XIANGQI_WEIGHTS(
        tier = StorageTier.MODELS,
        relativePath = "models/xiangqi",
        legacyDirs = listOf(LegacyDirRef(LegacyRoot.FILES_DIR, "local_engines")),
    ),

    // ── Tier 2b: 可重下资源 (noBackupFilesDir) ─────────────────────────────
    DOWNLOADED_FONTS(
        tier = StorageTier.RESOURCES,
        relativePath = "resources/fonts",
        legacyDirs = listOf(
            LegacyDirRef(LegacyRoot.FILES_DIR, "fonts/downloaded"),
            LegacyDirRef(LegacyRoot.FILES_DIR, "textcard/fonts"),
        ),
    ),
    TEXT_CARD_PAPERS(
        tier = StorageTier.RESOURCES,
        relativePath = "resources/papers",
        legacyDirs = listOf(LegacyDirRef(LegacyRoot.FILES_DIR, "textcard/papers")),
    ),
    REMOTE_RESOURCES(
        tier = StorageTier.RESOURCES,
        relativePath = "resources/remote",
        legacyDirs = listOf(LegacyDirRef(LegacyRoot.FILES_DIR, "remoteResources")),
    ),
    POETRY_DATA(
        tier = StorageTier.RESOURCES,
        relativePath = "resources/poetry",
    ),

    // ── Tier 3: 可随时回收缓存与临时目录 (cacheDir) ─────────────────────────
    SPEECH_TEMP(
        tier = StorageTier.CACHE,
        relativePath = "speech_temp",
    ),
    TTS_CACHE(
        tier = StorageTier.CACHE,
        relativePath = "tts",
        legacyDirs = listOf(LegacyDirRef(LegacyRoot.FILES_DIR, "tts")),
    ),
    IMAGE_CACHE(
        tier = StorageTier.CACHE,
        relativePath = "image",
    ),
    FONT_CATALOG_CACHE(
        tier = StorageTier.CACHE,
        relativePath = "font-catalog",
    ),
    LOGS(
        tier = StorageTier.CACHE,
        relativePath = "logs",
    ),
    SHARE_STAGING(
        tier = StorageTier.CACHE,
        relativePath = "share",
    ),
    TMP(
        tier = StorageTier.CACHE,
        relativePath = "tmp",
    ),
    VIDEO_TOOLS_TEMP(
        tier = StorageTier.CACHE,
        relativePath = "video_tools_temp",
    ),
    VIDEO_THUMBNAILS(
        tier = StorageTier.CACHE,
        relativePath = "video_thumbnails",
    ),
    BROWSER_TAB_THUMBS(
        tier = StorageTier.CACHE,
        relativePath = "browser_tab_thumbs",
    ),
    UI_AUTOMATION_SCREENSHOTS(
        tier = StorageTier.CACHE,
        relativePath = "ui_automation_screenshots",
    ),
    CAMERA_WATERMARK_CAPTURES(
        tier = StorageTier.CACHE,
        relativePath = "camera-watermark/captures",
    ),

    // ── Tier 4: App 私有外部工作区 (getExternalFilesDir(null)/workspace) ───
    WORKSPACE_ROOT(
        tier = StorageTier.WORKSPACE,
        relativePath = "workspace",
    ),
    ;

    companion object {
        /** 纳入应用内备份包 (`BackupEngine`) 的用户目录相对路径列表（相对于 `filesDir`）。 */
        fun userBackupRelativeDirs(): List<String> =
            entries
                .filter { it.tier == StorageTier.USER_DATA && it.includedInUserBackup }
                .map { it.relativePath }
    }
}
