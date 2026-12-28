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

package com.shifenmiao.storage

import android.os.Parcelable
import com.shifenmiao.core.constants.Constants
import com.shifenmiao.model.money.AppCurrency
import com.shifenmiao.model.theme.ThemeDefaults
import com.tencent.mmkv.MMKV
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.TimeUnit

object AppSharedStorage {

    private val mmkv: MMKV = MMKV.mmkvWithID(MMKVName.APP_SHARED)

    /**
     * 按语言隔离的 MMKV（"app_<locale>"）：存放与分库数据绑定/按语言下发的内容——
     * 条目/分类同步水位线、系统预置 prompt 版本、预置播种 flag（习惯/关键词兜底）、
     * 远程配置检查时间。这些 key 不进 memoryCache，避免跨语言串味（MMKV mmap 直读足够快）。
     */
    private val localeMmkv: MMKV get() = localizedMmkv(MMKVName.APP_SHARED)

    private val memoryCache = mutableMapOf<String, Any>()
    private const val IS_SHOW_POINTS_TIPS = "is_show_points_tips"
    private const val BASE_POINTS = "base_points_float"
    private const val PRIVACY_POLICY_VERSION = "privacy_policy_version"
    private const val IS_ENABLE_SENSOR = "is_enable_sensor"
    private const val ROBOT_CLICK_COUNT = "robot_click_count"
    private const val LAST_UPDATED = "last_updated"
    private const val LAST_PAGE_NUMBER = "last_page_number"
    private const val ITEMS_LAST_SYNC_AT = "items_last_sync_at"
    private const val CATEGORIES_LAST_SYNC_AT = "categories_last_sync_at"
    private const val FULL_SYNC_LAST_AT = "full_sync_last_at"
    private const val LAST_KNOWN_VERSION_CODE = "last_known_version_code"
    private const val PAGE_ENTER_SYNC_AT = "page_enter_sync_at"
    private const val MINI_PROGRAM_REMEMBER_CHOICE = "mini_program_remember_choice"
    private const val IS_EXPANDED_REASONING_CHAT = "is_expanded_reasoning_chat"
    private const val IS_EXPANDED_PROMPT = "is_expanded_chat_prompt"
    private const val IS_EXPANDED_TOOL_CALL = "is_expanded_tool_call"
    private const val IS_DISABLE_ROBOT = "disable_robot"
    private const val STARTUP_TRACE_OVERLAY_ENABLED = "startup_trace_overlay_enabled"
    private const val START_ENTRY_SCREEN_ID = "start_entry_screen_id"
    private const val REMOTE_CONFIG_LAST_CHECK_TIME = "remote_config_last_check_time"
    private const val TOOL_CATALOG_SNAPSHOT_VERSION = "tool_catalog_snapshot_version"
    private const val SYSTEM_PRESET_VERSION = "system_preset_version"
    private const val SKILL_PRESET_VERSION = "skill_preset_version"
    private const val ID_PHOTO_PRESET_CATALOG = "id_photo_preset_catalog"
    private const val HABIT_PRESETS_SEEDED = "habit_presets_seeded"
    private const val LANGUAGE_SWITCH_NOTICE_DISMISSED = "language_switch_notice_dismissed"
    private const val LANGUAGE_USER_CHOSEN = "language_user_chosen"
    private const val UPDATE_PROMPT_DISMISSED_TAG = "update_prompt_dismissed_tag"
    private const val UPDATE_PROMPT_DISMISSED_AT = "update_prompt_dismissed_at"
    private const val CURRENCY_CODE = "currency_code"
    private const val ITEM_KEYWORD_DEFAULTS_SEEDED = "item_keyword_defaults_seeded"
    private const val PALETTE_DEFAULTS_SEEDED = "palette_defaults_seeded"
    private const val PALETTE_TRANSPARENT_SEEDED = "palette_transparent_seeded"
    private const val ONBOARDING_APPEARANCE_VERSION = "onboarding_appearance_version"
    private const val ONBOARDING_HINT_FLAGS = "onboarding_hint_flags"
    private const val PENDING_CATEGORY_DELETIONS = "pending_category_deletions"
    private const val LEGACY_CATEGORY_ID_REMAP = "legacy_category_id_remap"

    /** 当前首次外观定制引导版本；大改版需要重新引导时递增即可 */
    const val CURRENT_ONBOARDING_APPEARANCE_VERSION = 1

    /** 一次性轻提示 bitmask 标记（单 Int 最多承载 32 个轻提示，不新增 key/文件） */
    const val ONBOARDING_HINT_HOME_ROBOT_REVEAL = 1 shl 0
    const val ONBOARDING_HINT_CARD_LONG_PRESS = 1 shl 1

    // ─── 启动关键设置 key（DataStore → MMKV 镜像缓存） ────────────────────────
    private const val S_FONT_SCALE = "s_font_scale"
    private const val S_NIGHT_MODE = "s_night_mode"
    private const val S_DYNAMIC_COLORS = "s_dynamic_colors"
    private const val S_APP_COLOR_TUPLE = "s_app_color_tuple"
    private const val S_AMOLED_MODE = "s_amoled_mode"
    private const val S_COMPACT_HOME_SHORTCUTS = "s_compact_home_shortcuts"
    private const val S_CARD_COLOR_MODE = "s_card_color_mode"
    private const val S_THEME_STYLE = "s_theme_style"
    private const val S_THEME_CONTRAST_LEVEL = "s_theme_contrast_level"
    private const val S_THEME_COLOR_SPEC = "s_theme_color_spec"
    private const val S_IS_EXPRESSIVE_THEME = "s_is_expressive_theme"
    private const val S_INVERT_THEME = "s_invert_theme"
    private const val S_ALLOW_CRASHLYTICS = "s_allow_crashlytics"
    private const val S_SYSTEM_BARS_VISIBILITY = "s_system_bars_visibility"
    private const val S_IS_SYSTEM_BARS_VISIBLE_BY_SWIPE = "s_is_system_bars_visible_by_swipe"
    private const val S_SECURE_MODE = "s_secure_mode"
    private const val S_CLEAR_CACHE_ON_LAUNCH = "s_clear_cache_on_launch"
    private const val S_BORDER_WIDTH = "s_border_width"
    private const val S_SELECTED_FONT = "s_selected_font"
    private const val S_GLASSMORPHISM_ENABLED = "s_glassmorphism_enabled"
    private const val S_LIQUID_GLASS_ENABLED = "s_liquid_glass_enabled"
    private const val S_MESH_GRADIENT_ENABLED = "s_mesh_gradient_enabled"
    private const val S_GRADIENT_STYLE = "s_gradient_style"
    private const val S_GLASS_BASE_ALPHA = "s_glass_base_alpha"
    private const val S_GLASS_BORDER_ALPHA = "s_glass_border_alpha"
    private const val S_DRAW_CONTAINER_SHADOWS = "s_draw_container_shadows"
    private const val S_CUSTOM_BG_IMAGE_URI = "s_custom_bg_image_uri"
    private const val S_ACTIVE_THEME_ID = "s_active_theme_id"
    // 组件圆角跟随主题预设后每套主题可能不同，首帧必须同步，否则会先用默认圆角画一帧再跳变
    private const val S_SHAPES_TYPE_NAME = "s_shapes_type_name"
    private const val S_SHAPES_STRENGTH = "s_shapes_strength"

    private val _isEnableSensor = MutableStateFlow(loadIsEnableSensor())
    val isEnableSensor: StateFlow<Boolean> get() = _isEnableSensor

    private val _isShowPointsTips = MutableStateFlow(loadIsShowPointsTips())
    val isShowPointsTips: StateFlow<Boolean> get() = _isShowPointsTips

    private val _isMiniProgramRememberChoice = MutableStateFlow(loadMiniProgramRememberChoice())
    val isMiniProgramRememberChoice: StateFlow<Boolean> get() = _isMiniProgramRememberChoice

    private val _isExpandedReasoningChat = MutableStateFlow(loadIsExpandedReasoningChat())
    val isExpandedReasoningChat: StateFlow<Boolean> get() = _isExpandedReasoningChat

    private val _isExpandedPrompt = MutableStateFlow(loadIsExpandedPrompt())
    val isExpandedPrompt: StateFlow<Boolean> get() = _isExpandedPrompt

    private val _isExpandedToolCall = MutableStateFlow(loadIsExpandedToolCall())
    val isExpandedToolCall: StateFlow<Boolean> get() = _isExpandedToolCall

    private val _isDisableRobot = MutableStateFlow(loadIsDisableRobot())
    val isDisableRobot: StateFlow<Boolean> get() = _isDisableRobot

    private val _isStartupTraceOverlayEnabled = MutableStateFlow(loadStartupTraceOverlayEnabled())
    val isStartupTraceOverlayEnabled: StateFlow<Boolean> get() = _isStartupTraceOverlayEnabled

    private val _startEntryScreenId = MutableStateFlow(loadStartEntryScreenId())
    val startEntryScreenId: StateFlow<Int?> get() = _startEntryScreenId

    private val _onboardingAppearanceVersion = MutableStateFlow(loadOnboardingAppearanceVersion())
    val onboardingAppearanceVersion: StateFlow<Int> get() = _onboardingAppearanceVersion

    private val _onboardingHintFlags = MutableStateFlow(load(ONBOARDING_HINT_FLAGS, 0) ?: 0)
    val onboardingHintFlags: StateFlow<Int> get() = _onboardingHintFlags

    /**
     * 记账/金额展示币种。未设置过时按渠道+语言推导(国内人民币,海外跟随语言),
     * 用户在「记账 → 设置 → 币种」显式选择后以存储值为准。
     */
    private val _currency = MutableStateFlow(AppCurrency.effective(load(CURRENCY_CODE, "") ?: ""))

    val currency: StateFlow<AppCurrency> get() = _currency

    init {
        // 存量老用户升级判定必须在启动最早期（隐私弹窗写入 / 启动同步写版本号之前）完成，
        // 避免新装用户同意隐私或首启同步后被误判为老用户。
        if (loadOnboardingAppearanceVersion() == 0 &&
            (loadLastKnownVersionCode() > 0 || loadPrivacyPolicyVersion() > 0)
        ) {
            saveOnboardingAppearanceVersion(CURRENT_ONBOARDING_APPEARANCE_VERSION)
            markOnboardingHintShown(ONBOARDING_HINT_HOME_ROBOT_REVEAL)
        }
    }

    fun saveIsDisableRobot(isDisableRobot: Boolean) {
        save(IS_DISABLE_ROBOT, isDisableRobot)
        _isDisableRobot.value = isDisableRobot
    }

    fun loadIsDisableRobot(): Boolean {
        return load(IS_DISABLE_ROBOT, false) ?: false
    }

    fun saveStartupTraceOverlayEnabled(enabled: Boolean) {
        save(STARTUP_TRACE_OVERLAY_ENABLED, enabled)
        _isStartupTraceOverlayEnabled.value = enabled
    }

    fun loadStartupTraceOverlayEnabled(): Boolean {
        return load(STARTUP_TRACE_OVERLAY_ENABLED, false) ?: false
    }

    fun saveIsExpandedPrompt(isExpandedReasoningChat: Boolean) {
        save(IS_EXPANDED_PROMPT, isExpandedReasoningChat)
        _isExpandedPrompt.value = isExpandedReasoningChat
    }

    private fun loadIsExpandedPrompt(): Boolean {
        return load(IS_EXPANDED_PROMPT, true) ?: true
    }

    fun saveIsExpandedReasoningChat(isExpandedReasoningChat: Boolean) {
        save(IS_EXPANDED_REASONING_CHAT, isExpandedReasoningChat)
        _isExpandedReasoningChat.value = isExpandedReasoningChat
    }

    private fun loadIsExpandedReasoningChat(): Boolean {
        return load(IS_EXPANDED_REASONING_CHAT, false) ?: false
    }

    fun saveIsExpandedToolCall(isExpandedToolCall: Boolean) {
        save(IS_EXPANDED_TOOL_CALL, isExpandedToolCall)
        _isExpandedToolCall.value = isExpandedToolCall
    }

    private fun loadIsExpandedToolCall(): Boolean {
        return load(IS_EXPANDED_TOOL_CALL, false) ?: false
    }


    fun saveMiniProgramRememberChoice(rememberChoice: Boolean) {
        save(MINI_PROGRAM_REMEMBER_CHOICE, rememberChoice)
        _isMiniProgramRememberChoice.value = rememberChoice
    }

    fun loadMiniProgramRememberChoice(): Boolean {
        return load(MINI_PROGRAM_REMEMBER_CHOICE, false) ?: false
    }

    fun saveLastUpdated(categoryId: Int, lastTime: Long) {
        val key = "${LAST_UPDATED}_$categoryId"
        save(key, lastTime)
    }

    fun loadLastUpdated(categoryId: Int): Long {
        val key = "${LAST_UPDATED}_$categoryId"
        return load(key, 0L) ?: 0L
    }

    fun clearLastUpdated(categoryId: Int) {
        val key = "${LAST_UPDATED}_$categoryId"
        mmkv.removeValueForKey(key)
        memoryCache.remove(key)
    }

    fun saveLastPageNumber(categoryId: Int, pageNumber: Int) {
        val key = "${LAST_PAGE_NUMBER}_$categoryId"
        save(key, pageNumber, TimeUnit.SECONDS.convert(7, TimeUnit.DAYS).toInt())
    }

    fun loadLastPageNumber(categoryId: Int): Int {
        val key = "${LAST_PAGE_NUMBER}_$categoryId"
        return load(key, 0) ?: 0
    }

    fun clearLastPageNumber(categoryId: Int) {
        val key = "${LAST_PAGE_NUMBER}_$categoryId"
        mmkv.removeValueForKey(key)
        memoryCache.remove(key)
    }

    fun saveItemsLastSyncAt(listType: Int, categoryDocumentId: String?, timestamp: Long) {
        val key = "${ITEMS_LAST_SYNC_AT}_${listType}_${categoryDocumentId?.takeIf { it.isNotBlank() } ?: "0"}"
        val current = localeMmkv.decodeLong(key, 0L)
        if (timestamp > current) {
            localeMmkv.encode(key, timestamp)
        }
    }

    fun loadItemsLastSyncAt(listType: Int, categoryDocumentId: String?): Long {
        val key = "${ITEMS_LAST_SYNC_AT}_${listType}_${categoryDocumentId?.takeIf { it.isNotBlank() } ?: "0"}"
        return localeMmkv.decodeLong(key, 0L)
    }

    fun saveCategoriesLastSyncAt(timestamp: Long) {
        val current = localeMmkv.decodeLong(CATEGORIES_LAST_SYNC_AT, 0L)
        if (timestamp > current) {
            localeMmkv.encode(CATEGORIES_LAST_SYNC_AT, timestamp)
        }
    }

    fun loadCategoriesLastSyncAt(): Long {
        return localeMmkv.decodeLong(CATEGORIES_LAST_SYNC_AT, 0L)
    }

    fun saveFullSyncLastAt(timestamp: Long) {
        localeMmkv.encode(FULL_SYNC_LAST_AT, timestamp)
    }

    fun loadFullSyncLastAt(): Long {
        return localeMmkv.decodeLong(FULL_SYNC_LAST_AT, 0L)
    }

    fun saveLastKnownVersionCode(versionCode: Int) {
        save(LAST_KNOWN_VERSION_CODE, versionCode)
    }

    fun loadLastKnownVersionCode(): Int {
        return load(LAST_KNOWN_VERSION_CODE, 0) ?: 0
    }

    /**
     * 进入列表页增量同步的时间戳，按 listType 维度持久化（杀进程不重置）。
     * 按语言隔离：水位线度量的是按语言分库的 item 表。
     */
    fun savePageEnterSyncAt(listType: Int, timestamp: Long) {
        localeMmkv.encode("${PAGE_ENTER_SYNC_AT}_$listType", timestamp)
    }

    fun loadPageEnterSyncAt(listType: Int): Long {
        return localeMmkv.decodeLong("${PAGE_ENTER_SYNC_AT}_$listType", 0L)
    }

    /**
     * 服务端已下架（publishedAt <= 0）但当时仍有条目引用而暂缓删除的分类 document_id 集合。
     * 按语言隔离；后续任意同步解绑引用后由 ItemSyncManager 延迟清理。
     */
    fun loadPendingCategoryDeletions(): Set<String> {
        return localeMmkv.decodeStringSet(PENDING_CATEGORY_DELETIONS, emptySet())
            ?.filterTo(linkedSetOf()) { it.isNotBlank() }
            ?: emptySet()
    }

    fun savePendingCategoryDeletions(documentIds: Set<String>) {
        if (documentIds.isEmpty()) {
            localeMmkv.removeValueForKey(PENDING_CATEGORY_DELETIONS)
        } else {
            localeMmkv.encode(PENDING_CATEGORY_DELETIONS, documentIds)
        }
    }

    /**
     * 记录 145 → 162 历史重复分类归并产生的 `legacyId -> canonicalId` 映射（按语言隔离），
     * 供 FeatureDatabase 草稿恢复时把旧分类 ID 透明映射到规范分类 ID，避免草稿丢分类。
     */
    fun saveLegacyCategoryIdRemap(remap: Map<Int, Int>) {
        if (remap.isEmpty()) return
        val merged = loadLegacyCategoryIdRemap().toMutableMap()
        merged.putAll(remap)
        val encoded = merged.entries.joinToString(",") { (oldId, newId) -> "$oldId:$newId" }
        localeMmkv.encode(LEGACY_CATEGORY_ID_REMAP, encoded)
    }

    fun loadLegacyCategoryIdRemap(): Map<Int, Int> {
        val raw = localeMmkv.decodeString(LEGACY_CATEGORY_ID_REMAP, "").orEmpty()
        if (raw.isBlank()) return emptyMap()
        val result = mutableMapOf<Int, Int>()
        raw.split(",").forEach { pair ->
            val parts = pair.split(":")
            if (parts.size == 2) {
                val oldId = parts[0].toIntOrNull()
                val newId = parts[1].toIntOrNull()
                if (oldId != null && newId != null && oldId != newId) {
                    result[oldId] = newId
                }
            }
        }
        return result
    }

    /**
     * 清空条目/分类的同步水位线与全量同步时间戳。
     * 用于 App 版本升级后强制全量重拉：服务端按 version_code 过滤条目，
     * 新版本才可见的条目其 updatedAt 可能早于本地水位线，增量同步永远拉不到。
     * 只清当前语言的水位线（水位线已按语言隔离）。
     */
    fun clearSyncTimestamps() {
        val shouldClear: (String) -> Boolean = { key ->
            key.startsWith(ITEMS_LAST_SYNC_AT) ||
                key == CATEGORIES_LAST_SYNC_AT ||
                key == FULL_SYNC_LAST_AT ||
                key == PENDING_CATEGORY_DELETIONS
        }
        val syncKeys = localeMmkv.allKeys()?.filter(shouldClear)?.toTypedArray()
        if (!syncKeys.isNullOrEmpty()) {
            localeMmkv.removeValuesForKeys(syncKeys)
        }
    }

    fun saveIsEnableSensor(isEnableSensor: Boolean) {
        save(IS_ENABLE_SENSOR, isEnableSensor)
        _isEnableSensor.value = isEnableSensor
    }

    fun loadIsEnableSensor(): Boolean {
        return load(IS_ENABLE_SENSOR, false) ?: true
    }

    fun savePrivacyPolicyVersion(version: Int) {
        save(PRIVACY_POLICY_VERSION, version)
    }

    fun loadPrivacyPolicyVersion(): Int {
        return load(PRIVACY_POLICY_VERSION, 0) ?: 0
    }

    fun loadOnboardingAppearanceVersion(): Int {
        return load(ONBOARDING_APPEARANCE_VERSION, 0) ?: 0
    }

    fun saveOnboardingAppearanceVersion(version: Int = CURRENT_ONBOARDING_APPEARANCE_VERSION) {
        save(ONBOARDING_APPEARANCE_VERSION, version)
        _onboardingAppearanceVersion.value = version
    }

    fun shouldShowAppearanceOnboarding(): Boolean {
        return loadOnboardingAppearanceVersion() < CURRENT_ONBOARDING_APPEARANCE_VERSION
    }

    fun hasOnboardingHintShown(flag: Int): Boolean {
        val mask = load(ONBOARDING_HINT_FLAGS, 0) ?: 0
        return (mask and flag) != 0
    }

    fun markOnboardingHintShown(flag: Int) {
        val mask = load(ONBOARDING_HINT_FLAGS, 0) ?: 0
        if ((mask and flag) == 0) {
            val next = mask or flag
            save(ONBOARDING_HINT_FLAGS, next)
            _onboardingHintFlags.value = next
        }
    }

    fun saveIsShowPointsTips(isShowPointsTips: Boolean) {
        save(IS_SHOW_POINTS_TIPS, isShowPointsTips)
        _isShowPointsTips.value = isShowPointsTips
    }

    fun loadIsShowPointsTips(): Boolean {
        return load(IS_SHOW_POINTS_TIPS, false) ?: false
    }

    fun saveBasePoints(basePoints: Float) {
        save(BASE_POINTS, basePoints)
    }

    fun loadBasePoints(): Float {
        return load(BASE_POINTS, Constants.BASE_POINTS_NUM) ?: Constants.BASE_POINTS_NUM
    }

    fun saveRobotClick() {
        val count = load(ROBOT_CLICK_COUNT, 0) ?: 0
        save(ROBOT_CLICK_COUNT, count + 1)
    }

    fun loadHasRobotClicked(): Boolean {
        val count = load(ROBOT_CLICK_COUNT, 0) ?: 0
        return count > 0
    }

    fun loadIsRobotDoubleClick(): Boolean {
        val count = load(ROBOT_CLICK_COUNT, 0) ?: 0
        return count >= 2
    }

    fun saveStartEntryScreenId(screenId: Int) {
        save(START_ENTRY_SCREEN_ID, screenId)
        _startEntryScreenId.value = screenId
    }

    fun loadStartEntryScreenId(): Int? {
        return load(START_ENTRY_SCREEN_ID, Int.MIN_VALUE)
            ?.takeIf { it != Int.MIN_VALUE }
    }

    // ─── Remote Config 检查限流（按语言隔离：远程配置本身按语言下发） ─────────────

    fun saveRemoteConfigLastCheckTime(timestamp: Long = System.currentTimeMillis()) {
        localeMmkv.encode(REMOTE_CONFIG_LAST_CHECK_TIME, timestamp)
    }

    fun loadRemoteConfigLastCheckTime(): Long {
        return localeMmkv.decodeLong(REMOTE_CONFIG_LAST_CHECK_TIME, 0L)
    }

    fun shouldCheckRemoteConfig(intervalMillis: Long = 10 * 60 * 1000): Boolean {
        return System.currentTimeMillis() - loadRemoteConfigLastCheckTime() >= intervalMillis
    }

    /**
     * 工具目录快照版本号 —— 历史上由 ToolCatalogRepository (已删除) 与
     * [com.shifenmiao.ai.agent.tool.AgentToolRegistry.getCatalogVersion] 比对,
     * 不一致时重写 tool_catalog 表 (BUILT_IN 记录).
     *
     * 读写方删除后当前无调用点, 与 tool_catalog 表一样作为遗留保留 (见 ToolCatalogEntity 注释).
     */
    fun saveToolCatalogSnapshotVersion(version: Int) {
        localeMmkv.encode(TOOL_CATALOG_SNAPSHOT_VERSION, version)
    }

    fun loadToolCatalogSnapshotVersion(): Int {
        return localeMmkv.decodeInt(TOOL_CATALOG_SNAPSHOT_VERSION, 0)
    }

    fun <T> save(key: String, value: T) {
        memoryCache[key] = value as Any
        when (value) {
            is String -> mmkv.encode(key, value)
            is Int -> mmkv.encode(key, value)
            is Boolean -> mmkv.encode(key, value)
            is Float -> mmkv.encode(key, value)
            is Long -> mmkv.encode(key, value)
            is Double -> mmkv.encode(key, value.toString()) // MMKV does not directly support Double
            is ByteArray -> mmkv.encode(key, value)
            is Parcelable -> mmkv.encode(key, value)
            else -> throw IllegalArgumentException("Unsupported type")
        }
    }

    fun <T> save(key: String, value: T, expireDurationInSecond: Int) {
        memoryCache[key] = value as Any
        when (value) {
            is String -> mmkv.encode(key, value, expireDurationInSecond)
            is Int -> mmkv.encode(key, value, expireDurationInSecond)
            is Boolean -> mmkv.encode(key, value, expireDurationInSecond)
            is Float -> mmkv.encode(key, value, expireDurationInSecond)
            is Long -> mmkv.encode(key, value, expireDurationInSecond)
            // MMKV does not directly support Double
            is Double -> mmkv.encode(
                key,
                value.toString(),
                expireDurationInSecond
            )

            is ByteArray -> mmkv.encode(key, value, expireDurationInSecond)
            is Parcelable -> mmkv.encode(key, value, expireDurationInSecond)
            else -> throw IllegalArgumentException("Unsupported type")
        }
    }

    private inline fun <reified T> load(key: String, defaultValue: T? = null): T? {
        memoryCache[key]?.let {
            return it as? T
        }
        return when (T::class) {
            String::class -> mmkv.decodeString(key, defaultValue as? String) as? T
            Int::class -> mmkv.decodeInt(key, defaultValue as? Int ?: -1) as? T
            Boolean::class -> mmkv.decodeBool(key, defaultValue as? Boolean ?: false) as? T
            Float::class -> mmkv.decodeFloat(key, defaultValue as? Float ?: -1f) as? T
            Long::class -> mmkv.decodeLong(key, defaultValue as? Long ?: -1L) as? T
            Double::class -> mmkv.decodeString(key)
                ?.toDouble() as? T // MMKV does not directly support Double
            ByteArray::class -> mmkv.decodeBytes(key) as? T
            Parcelable::class -> {
                @Suppress("UNCHECKED_CAST")
                mmkv.decodeParcelable(key, T::class.java as Class<Parcelable>) as? T
            }
            else -> null
        }.also {
            if (it != null) memoryCache[key] = it
        }
    }

    fun clear(key: String) {
        mmkv.remove(key)
        memoryCache.remove(key)
    }

    // ─── 启动关键设置：同步 & 加载 ─────────────────────────────────────────

    /**
     * 启动缓存是否已经被初始化过（至少从 DataStore 同步过一次）。
     * 首次安装 / 升级到新版时为 false。
     */
    /**
     * 将 DataStore 中的启动关键字段一次性同步到 MMKV。
     * 在 [AndroidSettingsManager.settingsState] 首次 emit 及后续变更时调用。
     *
     * @param fontScale          字体缩放
     * @param nightMode          夜间模式 ordinal
     * @param isDynamicColors    动态取色
     * @param appColorTuple      主色字符串
     * @param isAmoledMode       AMOLED 模式
     * @param themeStyle         主题风格
     * @param themeContrastLevel 主题对比度
     * @param isInvertTheme      反色模式
     * @param allowCrashlytics   允许 Crashlytics
     * @param systemBarsVisibility 系统栏可见性 ordinal
     * @param isSystemBarsVisibleBySwipe 系统栏手势
     * @param isSecureMode       安全模式
     * @param clearCacheOnLaunch 启动清缓存
     * @param borderWidth        边框宽度
     * @param selectedFont       字体字符串
     */
    fun syncStartupSettings(
        fontScale: Float?,
        nightMode: Int,
        isDynamicColors: Boolean,
        appColorTuple: String,
        isAmoledMode: Boolean,
        themeStyle: Int,
        cardColorMode: String,
        compactHomeShortcuts: Boolean,
        themeContrastLevel: Double,
        themeColorSpec: Int,
        isExpressiveTheme: Boolean,
        isInvertTheme: Boolean,
        allowCrashlytics: Boolean,
        systemBarsVisibility: Int,
        isSystemBarsVisibleBySwipe: Boolean,
        isSecureMode: Boolean,
        clearCacheOnLaunch: Boolean,
        borderWidth: Float,
        selectedFont: String,
        isGlassmorphismEnabled: Boolean,
        isLiquidGlassEnabled: Boolean,
        isMeshGradientEnabled: Boolean,
        gradientStyleOrdinal: Int,
        glassBaseAlpha: Float,
        glassBorderAlpha: Float,
        drawContainerShadows: Boolean,
        customBackgroundImageUri: String?,
        activeThemeId: String,
        shapesTypeName: String,
        shapesStrength: Float,
    ) {
        save(S_FONT_SCALE, fontScale ?: -1f)
        save(S_NIGHT_MODE, nightMode)
        save(S_DYNAMIC_COLORS, isDynamicColors)
        save(S_APP_COLOR_TUPLE, appColorTuple)
        save(S_AMOLED_MODE, isAmoledMode)
        save(S_THEME_STYLE, themeStyle)
        save(S_CARD_COLOR_MODE, cardColorMode)
        save(S_COMPACT_HOME_SHORTCUTS, compactHomeShortcuts)
        save(S_THEME_CONTRAST_LEVEL, themeContrastLevel)
        save(S_THEME_COLOR_SPEC, themeColorSpec)
        save(S_IS_EXPRESSIVE_THEME, isExpressiveTheme)
        save(S_INVERT_THEME, isInvertTheme)
        save(S_ALLOW_CRASHLYTICS, allowCrashlytics)
        save(S_SYSTEM_BARS_VISIBILITY, systemBarsVisibility)
        save(S_IS_SYSTEM_BARS_VISIBLE_BY_SWIPE, isSystemBarsVisibleBySwipe)
        save(S_SECURE_MODE, isSecureMode)
        save(S_CLEAR_CACHE_ON_LAUNCH, clearCacheOnLaunch)
        save(S_BORDER_WIDTH, borderWidth)
        save(S_SELECTED_FONT, selectedFont)
        save(S_GLASSMORPHISM_ENABLED, isGlassmorphismEnabled)
        save(S_LIQUID_GLASS_ENABLED, isLiquidGlassEnabled)
        save(S_MESH_GRADIENT_ENABLED, isMeshGradientEnabled)
        save(S_GRADIENT_STYLE, gradientStyleOrdinal)
        save(S_GLASS_BASE_ALPHA, glassBaseAlpha)
        save(S_GLASS_BORDER_ALPHA, glassBorderAlpha)
        save(S_DRAW_CONTAINER_SHADOWS, drawContainerShadows)
        save(S_CUSTOM_BG_IMAGE_URI, customBackgroundImageUri ?: "")
        save(S_ACTIVE_THEME_ID, activeThemeId)
        save(S_SHAPES_TYPE_NAME, shapesTypeName)
        save(S_SHAPES_STRENGTH, shapesStrength)
    }

    // ─── 单个启动设置的同步读取方法 ─────────────────────────────────────────

    fun loadStartupFontScale(): Float? {
        val v = load(S_FONT_SCALE, -1f) ?: -1f
        return if (v <= 0f) null else v
    }

    fun loadStartupNightMode(): Int =
        load(S_NIGHT_MODE, 2) ?: 2  // default: System(2)

    fun loadStartupIsDynamicColors(): Boolean =
        load(S_DYNAMIC_COLORS, true) ?: true

    fun loadStartupAppColorTuple(): String =
        load(S_APP_COLOR_TUPLE, "") ?: ""

    fun loadStartupIsAmoledMode(): Boolean =
        load(S_AMOLED_MODE, false) ?: false

    fun loadStartupCompactHomeShortcuts(default: Boolean): Boolean =
        load(S_COMPACT_HOME_SHORTCUTS, default) ?: default

    fun loadStartupCardColorMode(): String? = load(S_CARD_COLOR_MODE, "")

    fun loadStartupThemeStyle(): Int =
        load(S_THEME_STYLE, 0) ?: 0

    fun loadStartupThemeContrastLevel(): Double =
        load(S_THEME_CONTRAST_LEVEL, 0.0) ?: 0.0

    fun loadStartupThemeColorSpec(): Int =
        load(S_THEME_COLOR_SPEC, 0) ?: 0

    fun loadStartupIsExpressiveTheme(): Boolean =
        load(S_IS_EXPRESSIVE_THEME, false) ?: false

    fun loadStartupIsInvertTheme(): Boolean =
        load(S_INVERT_THEME, false) ?: false

    fun loadStartupAllowCrashlytics(): Boolean =
        load(S_ALLOW_CRASHLYTICS, true) ?: true

    fun loadStartupSystemBarsVisibility(): Int =
        load(S_SYSTEM_BARS_VISIBILITY, 0) ?: 0  // default: Auto(0)

    fun loadStartupIsSystemBarsVisibleBySwipe(): Boolean =
        load(S_IS_SYSTEM_BARS_VISIBLE_BY_SWIPE, true) ?: true

    fun loadStartupIsSecureMode(): Boolean =
        load(S_SECURE_MODE, false) ?: false

    fun loadStartupClearCacheOnLaunch(): Boolean =
        load(S_CLEAR_CACHE_ON_LAUNCH, false) ?: false

    fun loadStartupBorderWidth(): Float =
        load(S_BORDER_WIDTH, -1f) ?: -1f

    fun loadStartupSelectedFont(): String =
        load(S_SELECTED_FONT, "0") ?: "0"  // default: System(0)

    /** 与 SettingsState.Default 保持一致: 玻璃透明默认关闭, 首帧前也不闪一下玻璃 */
    fun loadStartupIsGlassmorphismEnabled(): Boolean =
        load(S_GLASSMORPHISM_ENABLED, false) ?: false

    fun loadStartupIsLiquidGlassEnabled(): Boolean =
        load(S_LIQUID_GLASS_ENABLED, false) ?: false

    fun loadStartupIsMeshGradientEnabled(default: Boolean): Boolean =
        load(S_MESH_GRADIENT_ENABLED, default) ?: default

    fun loadStartupGradientStyle(default: Int): Int =
        load(S_GRADIENT_STYLE, default) ?: default

    fun loadStartupGlassBaseAlpha(): Float =
        load(S_GLASS_BASE_ALPHA, 1f) ?: 1f

    fun loadStartupGlassBorderAlpha(): Float =
        load(S_GLASS_BORDER_ALPHA, ThemeDefaults.DEFAULT_GLASS_BORDER_ALPHA)
            ?.takeIf { it.isFinite() }
            ?.coerceIn(0f, 1f) ?: ThemeDefaults.DEFAULT_GLASS_BORDER_ALPHA

    fun loadStartupDrawContainerShadows(): Boolean =
        load(S_DRAW_CONTAINER_SHADOWS, false) ?: false

    fun loadStartupCustomBackgroundImageUri(): String? =
        load(S_CUSTOM_BG_IMAGE_URI, "")?.takeIf { it.isNotEmpty() }

    fun loadStartupActiveThemeId(): String =
        load(S_ACTIVE_THEME_ID, "builtin_dynamic") ?: "builtin_dynamic"

    /**
     * 组件圆角类型名（Rounded / Cut / Squircle / Smooth）。
     * 不存 ShapeType 对象：core/storage 不依赖 core/settings，只能落原始值。
     */
    fun loadStartupShapesTypeName(): String =
        load(S_SHAPES_TYPE_NAME, "Rounded") ?: "Rounded"

    /** 组件圆角强度 0f..2f（1f = 100% 标准圆角），与 AppThemePreset.cornerRadiusScale 同域 */
    fun loadStartupShapesStrength(): Float =
        load(S_SHAPES_STRENGTH, 1f)
            ?.takeIf { it.isFinite() }
            ?.coerceIn(0f, 2f) ?: 1f

    // ─── 系统预置提示词版本（按语言隔离：预置 prompt 写入各语言自己的 Room 库） ──────────

    fun loadSystemPresetVersion(): String =
        localeMmkv.decodeString(SYSTEM_PRESET_VERSION, "") ?: ""

    fun saveSystemPresetVersion(version: String) {
        localeMmkv.encode(SYSTEM_PRESET_VERSION, version)
    }

    // ─── 预置技能版本（按语言隔离：预置 skill 写入各语言自己的 Room 库） ─────────────

    fun loadSkillPresetVersion(): String =
        localeMmkv.decodeString(SKILL_PRESET_VERSION, "") ?: ""

    fun saveSkillPresetVersion(version: String) {
        localeMmkv.encode(SKILL_PRESET_VERSION, version)
    }

    // ─── 证件照预置尺寸目录版本（按语言隔离：预置尺寸写入各语言自己的 Room 库） ──────────
    //
    // 证件照预置尺寸随语言环境不同（zh-CN 一寸/二寸、ja 履歴書、en 美加英欧…），
    // 而 FeatureDatabase 按语言分库，因此各语言库要各自判断"库里播的是哪一版目录"：
    // 空值或不等于当前目录 id（如老版本播的中国规格）时整表重播。

    fun loadIdPhotoPresetCatalogId(): String =
        localeMmkv.decodeString(ID_PHOTO_PRESET_CATALOG, "") ?: ""

    fun saveIdPhotoPresetCatalogId(catalogId: String) {
        localeMmkv.encode(ID_PHOTO_PRESET_CATALOG, catalogId)
    }

    // ─── 习惯打卡预置播种 flag（按语言隔离：预置习惯写入各语言自己的 Room 库） ──────────

    /** 预置习惯在当前语言库是否已播种过(每种语言各播一次,该语言下用户删光也不再播) */
    fun loadHabitPresetsSeeded(): Boolean =
        localeMmkv.decodeBool(HABIT_PRESETS_SEEDED, false)

    fun saveHabitPresetsSeeded(seeded: Boolean) {
        localeMmkv.encode(HABIT_PRESETS_SEEDED, seeded)
    }

    // ─── 默认调色板播种 flag（全局：调色板是跨语言的用户数据） ─────────────

    /** 「默认调色板」是否已经播种过；播过之后再删掉也不会重新补回来 */
    fun loadPaletteDefaultsSeeded(): Boolean =
        load(PALETTE_DEFAULTS_SEEDED, false) ?: false

    fun savePaletteDefaultsSeeded(seeded: Boolean) {
        mmkv.encode(PALETTE_DEFAULTS_SEEDED, seeded)
        memoryCache[PALETTE_DEFAULTS_SEEDED] = seeded
    }

    /** 老版本已播种的默认调色板是否补过透明色；只补一次，之后用户删掉不再补 */
    fun loadPaletteTransparentSeeded(): Boolean =
        load(PALETTE_TRANSPARENT_SEEDED, false) ?: false

    fun savePaletteTransparentSeeded(seeded: Boolean) {
        mmkv.encode(PALETTE_TRANSPARENT_SEEDED, seeded)
        memoryCache[PALETTE_TRANSPARENT_SEEDED] = seeded
    }

    // ─── 语言切换重启提醒 ──────────────────────────────────────────────────

    /** 语言选择页"切换语言后将重启"提醒是否已被用户勾选不再提醒（全局偏好，不随语言隔离） */
    fun loadLanguageSwitchNoticeDismissed(): Boolean =
        load(LANGUAGE_SWITCH_NOTICE_DISMISSED, false) ?: false

    fun saveLanguageSwitchNoticeDismissed(dismissed: Boolean) {
        save(LANGUAGE_SWITCH_NOTICE_DISMISSED, dismissed)
    }

    /**
     * 用户是否已在应用内语言选择页显式选择过语言（含"跟随系统"）。
     * 全局偏好，不随语言隔离；英文兜底（AppApplication.applyEnglishFallbackLocaleIfNeeded）
     * 只在未选择过时生效——否则"跟随系统"+非中文系统的用户会被每次冷启动强制成英文。
     */
    fun loadLanguageUserChosen(): Boolean =
        load(LANGUAGE_USER_CHOSEN, false) ?: false

    // ─── 条目搜索关键词兜底表(一次性回填,按语言隔离:回填的是各语言自己的 item 表) ────

    fun isItemKeywordDefaultsSeeded(): Boolean =
        localeMmkv.decodeBool(ITEM_KEYWORD_DEFAULTS_SEEDED, false)

    fun markItemKeywordDefaultsSeeded() {
        localeMmkv.encode(ITEM_KEYWORD_DEFAULTS_SEEDED, true)
    }

    // ─── 记账/金额展示币种 ─────────────────────────────────────────────────

    fun saveCurrency(currency: AppCurrency) {
        save(CURRENCY_CODE, currency.code)
        _currency.value = currency
    }

    fun saveLanguageUserChosen(chosen: Boolean) {
        save(LANGUAGE_USER_CHOSEN, chosen)
    }

    // ─── 开源版本更新提醒（弹窗冷却，按 tag 记录） ──────────────────────────

    /** 用户最近一次点"稍后"的新版本 tag；空串 = 没有点过。 */
    fun loadUpdatePromptDismissedTag(): String =
        load(UPDATE_PROMPT_DISMISSED_TAG, "") ?: ""

    /** 用户最近一次点"稍后"的时间戳（毫秒）；0 = 没有点过。 */
    fun loadUpdatePromptDismissedAt(): Long =
        load(UPDATE_PROMPT_DISMISSED_AT, 0L) ?: 0L

    fun saveUpdatePromptDismissed(tag: String, at: Long) {
        save(UPDATE_PROMPT_DISMISSED_TAG, tag)
        save(UPDATE_PROMPT_DISMISSED_AT, at)
    }
}
