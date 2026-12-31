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

package com.shifenmiao.common.robot

import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.logic.AppComponent
import com.wanbaohe.common.robot.ASSISTANT_VISUAL_BOTTOM_FRACTION
import com.wanbaohe.common.robot.ASSISTANT_VISUAL_HEAD_TOP_FRACTION
import com.wanbaohe.core.ui.utils.navigation.Screen

object RobotController {
    /**
     * 搜索按钮左/右缘，坐标系与 [updateRobotPosition] 里的 positionInRoot 一致。
     * 未测量（横屏没有搜索按钮）时为 NaN，X 退回固定右边距。
     */
    private var searchAnchorLeftPx = Float.NaN
    private var searchAnchorRightPx = Float.NaN

    /** 机器人容器与搜索按钮之间的水平间距，使其落在左侧标题与右上角操作按钮之间的视觉重心。 */
    private val searchButtonGap = 20.dp

    fun updateSearchAnchor(leftPx: Float, rightPx: Float) {
        searchAnchorLeftPx = leftPx
        searchAnchorRightPx = rightPx
    }

    fun clearSearchAnchor() {
        searchAnchorLeftPx = Float.NaN
        searchAnchorRightPx = Float.NaN
    }

    /**
     * Updates the robot's position based on the app bar coordinates.
     *
     * 在首页大标题栏（LargeTopAppBar）下，机器人停靠在搜索按钮朝标题一侧（LTR 在搜索按钮左侧、
     * RTL 在右侧），纵向居中于展开态标题栏内容区，自然衔接左上标题与右上按钮之间的留白区域。
     */
    fun updateRobotPosition(
        coordinates: LayoutCoordinates,
        localDensity: Density,
        collapsedFraction: Float,
        topOffsetPx: Float = 0f,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        endMargin: Dp = 16.dp,
        appComponent: AppComponent,
        screenName: String = "",
        currentScreen: String = ""
    ) {
        if (currentScreen != screenName) {
            return
        }
        if (!coordinates.isAttached) return

        val robotState = appComponent.robotState.value
        val shouldShow = if (!robotState.hasBeenDragged) {
            !robotState.disabled && collapsedFraction < 0.95f
        } else {
            null
        }

        val rootCoordinates = coordinates.findRootCoordinates()
        val positionInRoot = coordinates.positionInRoot()

        with(localDensity) {
            val screenWidth = rootCoordinates.size.width.toFloat()
            val screenHeight = rootCoordinates.size.height.toFloat()

            // coordinates.size.height 已包含状态栏 inset（topOffsetPx），剥离后得到纯 AppBar 内容高度
            val measuredAppBarHeightPx = coordinates.size.height.toFloat()
            val isLargeAppBar = currentScreen == Screen.NewApp().simpleName
            val collapsedHeightPx = if (isLargeAppBar) {
                TopAppBarDefaults.LargeAppBarCollapsedHeight.toPx()
            } else {
                TopAppBarDefaults.TopAppBarExpandedHeight.toPx()
            }
            val expandedDefaultPx = if (isLargeAppBar) {
                TopAppBarDefaults.LargeAppBarExpandedHeight.toPx()
            } else {
                TopAppBarDefaults.TopAppBarExpandedHeight.toPx()
            }
            val measuredContentHeightPx = (measuredAppBarHeightPx - topOffsetPx).coerceAtLeast(collapsedHeightPx)
            val expandedContentHeightPx = maxOf(measuredContentHeightPx, expandedDefaultPx)
            val currentContentHeightPx = expandedContentHeightPx +
                (collapsedHeightPx - expandedContentHeightPx) * collapsedFraction.coerceIn(0f, 1f)

            val appBarTop = positionInRoot.y
            val appBarLeft = positionInRoot.x
            val appBarRight = positionInRoot.x + coordinates.size.width

            // FloatingRobot 容器已与气泡解耦，真实布局宽高均为 robotState.size
            val robotBodySize = appComponent.robotState.value.size.toPx()

            // 视觉中心对齐纯 AppBar 内容区的垂直中线（微偏下 12dp 贴近标题基线），
            // 与状态栏高度解耦，确保助手落在标题与右上按钮之间的视觉重心
            val contentTop = appBarTop + topOffsetPx
            val targetCenterY = contentTop + currentContentHeightPx / 2f + 12.dp.toPx()
            val visualCenterFraction = (ASSISTANT_VISUAL_HEAD_TOP_FRACTION + ASSISTANT_VISUAL_BOTTOM_FRACTION) / 2f
            val targetTopLeftY = targetCenterY - robotBodySize * visualCenterFraction

            // 与 FloatingRobotDragController 使用完全一致的宽高映射区间
            val minX = -robotBodySize / 2f
            val maxX = screenWidth - robotBodySize / 2f
            val xRange = (maxX - minX).takeIf { it > 0f } ?: 1f

            val minY = -robotBodySize / 2f
            val maxY = screenHeight - robotBodySize / 2f
            val yRange = (maxY - minY).takeIf { it > 0f } ?: 1f

            val finalY = targetTopLeftY.coerceIn(minY, maxY)
            val percentY = ((finalY - minY) / yRange).coerceIn(0f, 1f)

            // X 优先紧贴搜索按钮朝标题的一侧并留出间距；无搜索按钮（如横屏）时停靠尾侧边距
            val anchorLeft = searchAnchorLeftPx
            val anchorRight = searchAnchorRightPx
            val targetTopLeftX = if (
                !anchorLeft.isNaN() &&
                !anchorRight.isNaN() &&
                anchorRight > anchorLeft &&
                anchorLeft >= appBarLeft - 1f &&
                anchorRight <= appBarRight + 8.dp.toPx()
            ) {
                val gapPx = searchButtonGap.toPx()
                val searchCenterX = (anchorLeft + anchorRight) / 2f
                val appBarCenterX = (appBarLeft + appBarRight) / 2f
                if (searchCenterX >= appBarCenterX) {
                    (anchorLeft - gapPx) - robotBodySize
                } else {
                    anchorRight + gapPx
                }
            } else {
                val endMarginPx = endMargin.toPx()
                if (layoutDirection == LayoutDirection.Rtl) {
                    appBarLeft + endMarginPx
                } else {
                    appBarRight - endMarginPx - robotBodySize
                }
            }

            val finalX = targetTopLeftX.coerceIn(minX, maxX)
            val percentX = ((finalX - minX) / xRange).coerceIn(0f, 1f)

            // 单次原子更新坐标、可见性与初始化标记，彻底消除甩出顶部归位时的 1 帧旧坐标跳动
            appComponent.updateRobotAppBarLayout(
                visible = shouldShow,
                offsetXPercent = percentX,
                offsetYPercent = percentY,
                isInitialized = true,
                hasComputedInitialPosition = true,
            )
        }
    }

    /**
     * 将全局可全屏拖拽悬浮机器人直接停靠到首页右上角透明占位槽位中心：
     * - 无需圆环与盒体装饰，冷启动第一帧即直接落位于右上角（不飞入、不躲藏）；
     * - 按槽位尺寸自动计算等比停靠缩放（`dockScale`），同时缩紧外框热区避免误抢下方抽屉或邻近按钮点击；
     * - 一旦用户拖离，以中心锚点零跳变恢复 `1.0f` 全尺寸自由拖拽；
     * - 完整保留首启气泡引导（`AssistantTipRegistry`）、每日物语气泡、点击呼唤助手与长按放风筝快捷菜单。
     */
    fun updateRobotDockSlot(
        slotCoordinates: LayoutCoordinates,
        localDensity: Density,
        appComponent: AppComponent,
    ) {
        if (!slotCoordinates.isAttached) return
        val rootCoordinates = slotCoordinates.findRootCoordinates()
        updateRobotDockSlot(
            slotTopLeftInRoot = slotCoordinates.positionInRoot(),
            slotSize = slotCoordinates.size,
            screenSize = rootCoordinates.size,
            localDensity = localDensity,
            appComponent = appComponent,
        )
    }

    /**
     * 使用已完成转场剥离的静态根节点坐标更新机器人停靠位置与缩放比例。
     */
    fun updateRobotDockSlot(
        slotTopLeftInRoot: Offset,
        slotSize: IntSize,
        screenSize: IntSize,
        localDensity: Density,
        appComponent: AppComponent,
    ) {
        if (slotSize.width <= 0 || slotSize.height <= 0) return

        val screenWidth = screenSize.width.toFloat()
        val screenHeight = screenSize.height.toFloat()
        if (screenWidth <= 0f || screenHeight <= 0f) return

        val robotState = appComponent.robotState.value
        val shouldShow = !robotState.disabled

        with(localDensity) {
            val robotBodySize = robotState.size.toPx()
            val visualHeightFraction =
                (ASSISTANT_VISUAL_BOTTOM_FRACTION - ASSISTANT_VISUAL_HEAD_TOP_FRACTION).coerceAtLeast(0.4f)
            val visualBodyHeightPx = robotBodySize * visualHeightFraction
            val targetVisualHeightPx = slotSize.height.toFloat() * 0.96f
            val dockScale = (targetVisualHeightPx / visualBodyHeightPx).coerceIn(0.45f, 1.0f)

            val effectiveBodySizePx = robotBodySize * dockScale
            val slotCenterX = slotTopLeftInRoot.x + slotSize.width / 2f
            val slotCenterY = slotTopLeftInRoot.y + slotSize.height / 2f
            val visualCenterFraction = (ASSISTANT_VISUAL_HEAD_TOP_FRACTION + ASSISTANT_VISUAL_BOTTOM_FRACTION) / 2f

            val targetTopLeftX = slotCenterX - effectiveBodySizePx / 2f
            val targetTopLeftY = slotCenterY - effectiveBodySizePx * visualCenterFraction

            val minX = -effectiveBodySizePx / 2f
            val maxX = screenWidth - effectiveBodySizePx / 2f
            val xRange = (maxX - minX).takeIf { it > 0f } ?: 1f

            val minY = -effectiveBodySizePx / 2f
            val maxY = screenHeight - effectiveBodySizePx / 2f
            val yRange = (maxY - minY).takeIf { it > 0f } ?: 1f

            val percentX = ((targetTopLeftX.coerceIn(minX, maxX) - minX) / xRange).coerceIn(0f, 1f)
            val percentY = ((targetTopLeftY.coerceIn(minY, maxY) - minY) / yRange).coerceIn(0f, 1f)

            appComponent.updateRobotAppBarLayout(
                visible = shouldShow,
                offsetXPercent = percentX,
                offsetYPercent = percentY,
                scale = dockScale,
                isInitialized = true,
                hasComputedInitialPosition = true,
            )
        }
    }
}
