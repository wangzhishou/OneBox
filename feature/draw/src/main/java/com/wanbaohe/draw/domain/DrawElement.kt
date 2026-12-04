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
 */

package com.wanbaohe.draw.domain

import com.shifenmiao.model.editor.DrawStroke
import com.t8rin.imagetoolbox.feature.draw.presentation.components.UiPathPaint
import java.util.concurrent.atomic.AtomicLong

/**
 * 画布上按 Z-order 排列的绘制元素：
 * 原生 androidx.ink 笔迹与可插拔策略笔迹统一混排，支持精确的先后遮挡与一致的撤销/重做。
 */
sealed interface DrawElement {
    val elementId: Long

    /** 原生 androidx.ink 笔迹（与图片创作 / 图文卡片共享 DrawStroke 模型） */
    data class Ink(
        override val elementId: Long = nextId(),
        val stroke: DrawStroke,
    ) : DrawElement

    /** 可插拔策略笔迹（模糊/马赛克/修复/霓虹/路径形状/填充/文字/贴图/橡皮擦） */
    data class Plugin(
        override val elementId: Long = nextId(),
        val strategyId: String,
        val pathPaint: UiPathPaint,
    ) : DrawElement

    companion object {
        private val counter = AtomicLong(1L)
        fun nextId(): Long = counter.getAndIncrement()
    }
}

/**
 * 统一快照式历史栈：绘制、擦除、清空均作为不可变快照入栈，彻底消除三列表同步缺陷。
 */
class DrawHistoryStack(
    private val maxEntries: Int = 80,
) {
    private var snapshots: List<List<DrawElement>> = listOf(emptyList())
    private var index: Int = 0

    val current: List<DrawElement> get() = snapshots[index]
    val canUndo: Boolean get() = index > 0
    val canRedo: Boolean get() = index < snapshots.lastIndex
    val canClear: Boolean get() = current.isNotEmpty()

    fun push(elements: List<DrawElement>): List<DrawElement> {
        val next = snapshots.take(index + 1) + listOf(elements)
        if (next.size > maxEntries) {
            snapshots = next.drop(1)
            index = snapshots.lastIndex
        } else {
            snapshots = next
            index++
        }
        return current
    }

    fun append(element: DrawElement): List<DrawElement> = push(current + element)

    fun appendAll(elements: List<DrawElement>): List<DrawElement> =
        if (elements.isEmpty()) current else push(current + elements)

    fun clear(): List<DrawElement> =
        if (current.isEmpty()) current else push(emptyList())

    fun undo(): List<DrawElement> {
        if (!canUndo) return current
        index--
        return current
    }

    fun redo(): List<DrawElement> {
        if (!canRedo) return current
        index++
        return current
    }

    fun reset(initial: List<DrawElement> = emptyList()): List<DrawElement> {
        snapshots = listOf(initial)
        index = 0
        return current
    }
}
