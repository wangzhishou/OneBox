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

/** 单声道按采样时间加权平均，跨解码块保留不足一个采样周期的余量。 */
internal class SpeechPcm(limitMs: Long) {
    private val maxFrames = limitMs * 16
    private var frames = 0L
    private var weight = 0
    private var sum = 0L

    fun convert(bytes: ByteArray, rate: Int, channels: Int): ByteArray {
        require(rate in 4000..384000 && channels in 1..32)
        val input = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val capacity = (input.remaining() / channels * 16000L / rate + 1).toInt()
        val result = ByteBuffer.allocate(capacity * 2).order(ByteOrder.LITTLE_ENDIAN)
        while (input.remaining() >= channels) {
            var mono = 0
            repeat(channels) { mono += input.get() }
            mono /= channels
            var remaining = 16000
            while (remaining > 0) {
                val part = minOf(remaining, rate - weight)
                sum += mono.toLong() * part
                weight += part
                remaining -= part
                if (weight == rate) {
                    require(++frames <= maxFrames)
                    result.putShort((sum / rate).toShort())
                    sum = 0
                    weight = 0
                }
            }
        }
        return result.array().copyOf(result.position())
    }
}
