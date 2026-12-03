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
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.shifenmiao.demo.iconaudit

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.wanbaohe.base.ui.icon.IconRegistry
import java.util.IdentityHashMap

/**
 * 去重后的项目图标条目：把指向同一 [ImageVector] 实例的多个注册别名折叠为一条，
 * 避免同一个坏图标被重复计数，同时直接保留底层矢量名方便定位源文件。
 */
@Immutable
data class ProjectIconEntry(
    val id: String,
    val vectorName: String,
    val shortVectorName: String,
    val primaryKey: String,
    val aliases: List<String>,
    val vector: ImageVector,
) {
    /** 搜索匹配：覆盖主 key、所有别名和真实矢量名 */
    fun matchesQuery(query: String): Boolean {
        if (query.isBlank()) return true
        return primaryKey.contains(query, ignoreCase = true) ||
            vectorName.contains(query, ignoreCase = true) ||
            aliases.any { it.contains(query, ignoreCase = true) }
    }
}

/**
 * 项目全量图标列表（按底层 [ImageVector] 实例去重），供规范审查工具遍历。
 *
 * 直接复用 [IconRegistry] 注册表，新增图标只要注册进 `ImageVectorMap`，这里自动覆盖。
 */
object AllProjectIcons {
    val totalRegistryKeys: Int by lazy { IconRegistry.allKeys.size }

    val entries: List<ProjectIconEntry> by lazy {
        val byVector = IdentityHashMap<ImageVector, MutableList<String>>()
        val orderedVectors = ArrayList<ImageVector>(IconRegistry.allKeys.size)

        for (key in IconRegistry.allKeys) {
            val vector = IconRegistry.resolve(key) ?: continue
            val keys = byVector[vector]
            if (keys == null) {
                byVector[vector] = mutableListOf(key)
                orderedVectors.add(vector)
            } else {
                keys.add(key)
            }
        }

        orderedVectors.mapIndexed { index, vector ->
            val keys = byVector[vector].orEmpty()
            val primaryKey = keys.first()
            val rawName = vector.name.ifBlank { primaryKey }
            val shortName = rawName.substringAfterLast('.')
            ProjectIconEntry(
                id = "$rawName#$index",
                vectorName = rawName,
                shortVectorName = shortName,
                primaryKey = primaryKey,
                aliases = keys.drop(1),
                vector = vector,
            )
        }.sortedBy { it.primaryKey.lowercase() }
    }
}
