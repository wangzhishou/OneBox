/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.watermark.template.domain

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 图片水印与相机水印共享的单一真相创作者偏好（署名、最近模板）：
 * - 通过 [observeSignature] 实时推送变更，不再发生旧组件回写覆盖新署名；
 * - 记录一次性迁移标记，允许用户显式清空署名且不被旧数据复活。
 */
class WatermarkCreatorPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    fun loadSignature(): String = prefs.getString(KEY_SIGNATURE, "").orEmpty()

    /**
     * 仅执行一次旧版署名迁移；一旦迁过或用户写入过，空串即表示明确清空，绝不回落旧值。
     */
    fun loadSignatureWithLegacyMigration(legacyProvider: () -> String): String {
        if (prefs.contains(KEY_SIGNATURE) || prefs.getBoolean(KEY_LEGACY_MIGRATED, false)) {
            return prefs.getString(KEY_SIGNATURE, "").orEmpty()
        }
        val legacy = legacyProvider().trim()
        prefs.edit()
            .putString(KEY_SIGNATURE, legacy)
            .putBoolean(KEY_LEGACY_MIGRATED, true)
            .apply()
        return legacy
    }

    fun saveSignature(signature: String) {
        prefs.edit()
            .putString(KEY_SIGNATURE, signature.trim())
            .putBoolean(KEY_LEGACY_MIGRATED, true)
            .apply()
    }

    fun observeSignature(): Flow<String> = callbackFlow {
        trySend(loadSignature())
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_SIGNATURE) {
                trySend(loadSignature())
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    fun loadRecentTemplateId(): String? =
        prefs.getString(KEY_RECENT_TEMPLATE, null)?.takeIf(String::isNotBlank)

    fun saveRecentTemplateId(id: String?) {
        val editor = prefs.edit()
        if (id.isNullOrBlank()) editor.remove(KEY_RECENT_TEMPLATE)
        else editor.putString(KEY_RECENT_TEMPLATE, id)
        editor.apply()
    }

    companion object {
        /** 显式空白画布哨兵（与“未指定模板”区分）：相机无水印精修时进入纯空白编辑台。 */
        const val PRESET_BLANK = "blank_canvas"

        private const val PREFS_NAME = "onebox_watermark_creator_prefs"
        private const val KEY_SIGNATURE = "creator_signature"
        private const val KEY_LEGACY_MIGRATED = "signature_legacy_migrated"
        private const val KEY_RECENT_TEMPLATE = "recent_template_id"
    }
}
