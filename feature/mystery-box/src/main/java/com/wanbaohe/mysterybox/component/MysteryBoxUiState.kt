package com.wanbaohe.mysterybox.component

import androidx.compose.runtime.Immutable
import com.wanbaohe.core.ui.utils.navigation.Screen

enum class MysteryBoxPhase {
    IDLE,
    CHARGING,
    REVEALED,
}

@Immutable
data class MysteryBoxToolCandidate(
    val itemId: Int,
    val toolKey: String,
    val title: String,
    val description: String,
    val iconKey: String,
    val categoryName: String,
    val targetScreen: Screen,
)

@Immutable
data class MysteryBoxDiscoveredItem(
    val toolKey: String,
    val title: String,
    val description: String,
    val iconKey: String,
    val categoryName: String,
    val discoveredAtMillis: Long,
    val rewardPoints: Int,
)

@Immutable
data class MysteryBoxReveal(
    val tool: MysteryBoxToolCandidate,
    val drawToken: String,
    val rewardPoints: Int,
    val hasReward: Boolean,
    val minClaimDelaySec: Int,
    val revealedAtMillis: Long,
    val claimed: Boolean = false,
)

@Immutable
data class MysteryBoxUiState(
    val phase: MysteryBoxPhase = MysteryBoxPhase.IDLE,
    val isLoadingStatus: Boolean = true,
    val isDrawing: Boolean = false,
    val isClaiming: Boolean = false,
    val isLoggedIn: Boolean = false,
    val enabled: Boolean = true,
    val dailyLimit: Int = 3,
    val usedToday: Int = 0,
    val remainingCount: Int = 3,
    val cooldownSec: Int = 30,
    val nextAvailableAtSec: Long = 0L,
    val cooldownRemainingSec: Int = 0,
    val maxPoints: Int = 100,
    val catalogSize: Int = 0,
    val currentReveal: MysteryBoxReveal? = null,
    val discoveredItems: List<MysteryBoxDiscoveredItem> = emptyList(),
    val soundEnabled: Boolean = true,
    val showDiscoveredSheet: Boolean = false,
)
