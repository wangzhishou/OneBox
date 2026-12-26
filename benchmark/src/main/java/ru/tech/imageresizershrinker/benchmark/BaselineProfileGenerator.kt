/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.shifenmiao.app.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import java.util.regex.Pattern

/** 在独立的中英文设备上运行 :app:generateBaselineProfile。 */
class BaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun startup() = baselineProfileRule.collect(
        packageName = APP_ID,
        includeInStartupProfile = true,
        filterPredicate = ::isAppRule,
    ) {
        openHome()
    }

    @Test
    fun homeScroll() = baselineProfileRule.collect(
        packageName = APP_ID,
        includeInStartupProfile = false,
        filterPredicate = ::isAppRule,
    ) {
        val grid = openHome()
        if (!grid.isScrollable) return@collect
        grid.setGestureMargin(device.displayWidth / 8)
        val text = By.text(Pattern.compile(".+"))
        val initial = grid.findObjects(text).map { it.text }
        val canScrollMore = grid.fling(Direction.DOWN)
        device.waitForIdle()
        check(canScrollMore || (initial.isNotEmpty() && grid.findObjects(text).map { it.text } != initial)) {
            "Home catalog did not scroll"
        }
        grid.fling(Direction.UP)
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.openHome(): UiObject2 {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()
        // 首次启动只匹配完整按钮文案，避免误点拒绝或协议正文；
        // 点完隐私同意后，外观引导弹窗会在 OVERLAY_MOUNTED 之后异步入场，需短超时等待避免漏点。
        val agreeButton = device.findObject(By.text(Pattern.compile("同意协议并继续|Agree & Continue")))
        val agreedPrivacy = agreeButton != null
        agreeButton?.let {
            it.click()
            device.waitForIdle()
        }
        val skipSelector = By.text(Pattern.compile("跳过|Skip"))
        val skipButton = if (agreedPrivacy) {
            device.wait(Until.findObject(skipSelector), 2_000L)
        } else {
            device.findObject(skipSelector)
        }
        skipButton?.let {
            it.click()
            device.waitForIdle()
        }
        // 只采集已加载的工具网格，排除骨架屏、横向 Pager 和弹窗。
        return checkNotNull(device.wait(Until.findObject(By.res("home_catalog_1")), 10_000L)) {
            "Expected the loaded home tools catalog"
        }
    }

    // 依赖库自带的 Profile 由 AGP 合并，这里只补充应用自身的代码。
    private fun isAppRule(rule: String): Boolean {
        val owner = rule.substringAfter('L')
        return owner.startsWith("com/wanbaohe/") || owner.startsWith("com/shifenmiao/") ||
            owner.startsWith("com/t8rin/imagetoolbox/")
    }

    private companion object {
        const val APP_ID = "com.shifenmiao.app"
    }
}
