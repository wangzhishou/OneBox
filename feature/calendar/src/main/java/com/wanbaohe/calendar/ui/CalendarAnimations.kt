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

package com.wanbaohe.calendar.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem



/**
 * 日历 Tab 骨架屏加载占位
 *
 * 纯扁平色块，颜色跟随 MaterialTheme 自适应亮/暗主题
 */
@Composable
fun CalendarTabSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
    ) {
        // 模拟 SelectedDayCard
        SkeletonBlock(height = 250, shape = ThemeCorners(16.dp))
        Spacer(modifier = Modifier.height(12.dp))
        // 模拟月导航栏
        SkeletonBlock(height = 304, shape = ThemeCorners(OneBoxDesignSystem.mediumRadius))
        Spacer(modifier = Modifier.height(8.dp))
        // 模拟星期标题行
        Spacer(modifier = Modifier.height(4.dp))
        // 模拟宜忌双卡
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SkeletonBlock(
                height = 120,
                shape = ThemeCorners(16.dp),
                modifier = Modifier.weight(1f)
            )
            SkeletonBlock(
                height = 120,
                shape = ThemeCorners(16.dp),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * 八字 Tab 骨架屏
 */
@Composable
fun BaZiTabSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        SkeletonBlock(height = 44, shape = ThemeCorners(OneBoxDesignSystem.mediumRadius))
        Spacer(modifier = Modifier.height(8.dp))
        SkeletonBlock(height = 52, shape = ThemeCorners(OneBoxDesignSystem.mediumRadius))
        Spacer(modifier = Modifier.height(12.dp))
        SkeletonBlock(height = 200, shape = ThemeCorners(16.dp))
        Spacer(modifier = Modifier.height(16.dp))
        SkeletonBlock(height = 160, shape = ThemeCorners(16.dp))
        Spacer(modifier = Modifier.height(16.dp))
        SkeletonBlock(height = 140, shape = ThemeCorners(16.dp))
    }
}

/**
 * 扁平色块占位 — 纯单色，无渐变/shimmer
 *
 * 使用 [MaterialTheme.colorScheme.surfaceContainer] 自动适配亮暗主题
 */
@Composable
private fun SkeletonBlock(
    height: Int,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height.dp)
            .glassBackground(
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainer
            )
    )
}
