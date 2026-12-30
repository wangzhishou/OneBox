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

package com.wanbaohe.lifetime.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** A short glass resonance with a filtered grain tail. No player or thread survives the cue. */
internal object SandSound {
    private const val rate = 24000
    private val samples by lazy {
        val random = Random(421)
        var previous = 0.0
        ShortArray(rate / 5) { index ->
            val t = index.toDouble() / rate
            val noise = random.nextDouble() * 2 - 1
            val sand = (noise - previous) * 430 * exp(-19 * t)
            previous = noise
            val glass = (sin(2 * PI * 1140 * t) + .36 * sin(2 * PI * 2590 * t)) * 2200 * exp(-29 * t)
            ((glass + sand) * (1 - exp(-850 * t))).toInt().toShort()
        }
    }

    suspend fun play() = withContext(Dispatchers.Default) {
        try {
            val pcm = samples
            val track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
            try {
                if (track.write(pcm, 0, pcm.size) == pcm.size) {
                    track.play()
                    delay(240)
                }
            } finally {
                track.release()
            }
        } catch (e: java.util.concurrent.CancellationException) {
            throw e
        } catch (_: RuntimeException) {
            // Audio is optional on devices with no available output.
        }
    }
}
