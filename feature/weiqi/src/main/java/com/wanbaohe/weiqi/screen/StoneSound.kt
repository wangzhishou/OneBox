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

package com.wanbaohe.weiqi.screen

import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.wanbaohe.weiqi.R

/** 落子成功后播放本地音效，不为按钮补播系统点击音。 */
@Composable
internal fun StoneSound(event: Int) {
    val context = LocalContext.current
    var previous by remember { mutableIntStateOf(event) }
    val pool = remember {
        SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
        ).build()
    }
    var stone by remember { mutableIntStateOf(0) }
    DisposableEffect(pool) {
        pool.setOnLoadCompleteListener { _, id, status -> if (status == 0) stone = id }
        pool.load(context, R.raw.weiqi_stone, 1)
        onDispose { pool.release() }
    }
    LaunchedEffect(stone, event) {
        if (event != previous && stone != 0) {
            previous = event
            pool.play(stone, .65f, .65f, 1, 0, 1f)
        }
    }
}
