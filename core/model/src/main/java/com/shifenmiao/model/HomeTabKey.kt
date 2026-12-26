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

package com.shifenmiao.model

enum class HomeTabKey(val slug: String) {
    FAVORITE("favorite"),
    TEXT("text"),
    RECENT("recent"),
    APP("app"),
    AGENT("agent"),
    PROMPT("prompt"),
    WEB("web"),
    BLOG("blog");

    companion object {
        fun fromSlug(slug: String?): HomeTabKey? {
            if (slug.isNullOrBlank()) return null
            val normalized = slug.trim().lowercase()
            return when (normalized) {
                "daily", "today" -> TEXT
                "favorites", "fav", "collection" -> FAVORITE
                "history", "activity", "activity_log", "recent_visits" -> RECENT
                else -> entries.firstOrNull { it.slug == normalized }
            }
        }
    }
}
