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

package com.wanbaohe.core.video

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** 单声道按采样时间加权平均（高采样率附加简易抗混叠平滑），跨解码块保留不足一个采样周期的余量。 */
internal class SpeechPcm(private val limitMs: Long) {
    private val maxFrames = limitMs * 16
    private var frames = 0L
    private var weight = 0
    private var sum = 0L
    private var prevMono = 0
    private var hasPrev = false

    fun convert(bytes: ByteArray, rate: Int, channels: Int): ByteArray {
        require(rate in 4000..384000 && channels in 1..32)
        val input = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val inputFrames = (input.remaining() / channels).toLong()
        val capacity = ((inputFrames * 16000L + weight) / rate + 1).toInt().coerceAtLeast(1)
        val result = ByteBuffer.allocate(capacity * 2).order(ByteOrder.LITTLE_ENDIAN)
        val smoothDownsample = rate >= 32_000
        while (input.remaining() >= channels) {
            var mono = 0
            repeat(channels) { mono += input.get() }
            mono /= channels
            val filtered = if (smoothDownsample) {
                val out = if (hasPrev) (prevMono + mono) / 2 else mono
                prevMono = mono
                hasPrev = true
                out
            } else {
                mono
            }
            var remaining = 16000
            while (remaining > 0) {
                val part = minOf(remaining, rate - weight)
                sum += filtered.toLong() * part
                weight += part
                remaining -= part
                if (weight == rate) {
                    if (++frames > maxFrames) throw AudioTooLongException(limitMs)
                    result.putShort((sum / rate).toShort())
                    sum = 0
                    weight = 0
                }
            }
        }
        return result.array().copyOf(result.position())
    }
}
