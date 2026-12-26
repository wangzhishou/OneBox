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

package com.wanbaohe.core.model.points

import com.shifenmiao.model.user.User
import kotlinx.serialization.Serializable

@Serializable
data class MysteryBoxStatusResponse(
    val enabled: Boolean = true,
    val dailyLimit: Int = 3,
    val usedToday: Int = 0,
    val remainingCount: Int = 3,
    val cooldownSec: Int = 30,
    val nextAvailableAt: Long = 0L,
    val minClaimDelaySec: Int = 2,
    val maxPoints: Int = 30,
)

@Serializable
data class MysteryBoxDrawRequest(
    val toolKey: String,
)

@Serializable
data class MysteryBoxDrawResponse(
    val drawToken: String = "",
    val toolKey: String = "",
    val hasReward: Boolean = false,
    val rewardPoints: Int = 0,
    val minClaimDelaySec: Int = 2,
    val expiresAt: Long = 0L,
    val remainingCount: Int = 0,
    val dailyLimit: Int = 3,
    val nextAvailableAt: Long = 0L,
)

@Serializable
data class MysteryBoxClaimRequest(
    val drawToken: String,
    val toolKey: String,
    val integrityToken: String = "",
    val time: Long = System.currentTimeMillis(),
)

@Serializable
data class MysteryBoxClaimResponse(
    val jwt: String? = null,
    val user: User? = null,
    val grantedPoints: Int = 0,
    val remainingCount: Int = 0,
    val dailyLimit: Int = 3,
    val nextAvailableAt: Long = 0L,
    val idempotent: Boolean = false,
)
