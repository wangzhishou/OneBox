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

package com.wanbaohe.gomoku.application.usecase

import com.wanbaohe.boardgame.audio.BoardGameSoundCue
import com.wanbaohe.gomoku.application.port.outbound.AudioSettings
import com.wanbaohe.gomoku.application.port.outbound.SoundPlayer
import com.wanbaohe.gomoku.domain.FenCodec
import com.wanbaohe.gomoku.domain.GameArbiter
import com.wanbaohe.gomoku.domain.model.GameStatus
import com.wanbaohe.gomoku.domain.model.Side
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AudioFeedbackUseCase @Inject constructor(
    private val soundPlayer: SoundPlayer,
) {
    data class SoundProfile(
        val status: GameStatus,
    )

    fun stopEffects() {
        soundPlayer.stopEffect()
    }

    fun play(profile: SoundProfile, settings: AudioSettings) {
        if (!settings.soundEnabled) return
        val cue = when (profile.status) {
            GameStatus.BLACK_WINS, GameStatus.WHITE_WINS -> BoardGameSoundCue.WIN
            GameStatus.DRAW -> BoardGameSoundCue.DRAW
            GameStatus.RESIGNED -> return
            else -> BoardGameSoundCue.STONE_MOVE
        }
        soundPlayer.play(cue)
    }

    fun playForMove(afterFen: String, settings: AudioSettings) {
        if (!settings.soundEnabled) return
        val board = FenCodec.parse(afterFen)
        val winner = GameArbiter.detectWinner(board)
        val status = when (winner) {
            Side.BLACK -> GameStatus.BLACK_WINS
            Side.WHITE -> GameStatus.WHITE_WINS
            null -> if (board.isFull()) GameStatus.DRAW else GameStatus.PLAYING
        }
        play(SoundProfile(status), settings)
    }
}
