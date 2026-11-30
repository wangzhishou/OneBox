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

package com.shifenmiao.marktodo.domain

/**
 * 记住已经见过的分组，并在后续列表刷新里找出新出现的、创建时间最新的那个。
 *
 * 第一次回调只建立基线：打开页面时已经存在的分组不算「刚创建」。
 * 同一次刷新里出现多个新分组时，以 [createdAtMillis] 最大的为准。
 */
internal class CreatedCategoryTracker {
    private var knownIds: Set<String>? = null

    fun newestCreatedId(categories: List<Pair<String, Long>>): String? {
        val incomingIds = categories.mapTo(HashSet(categories.size)) { it.first }
        val baseline = knownIds
        knownIds = incomingIds
        if (baseline == null) return null
        return categories
            .asSequence()
            .filter { (id, _) -> id !in baseline }
            .maxByOrNull { it.second }
            ?.first
    }
}
