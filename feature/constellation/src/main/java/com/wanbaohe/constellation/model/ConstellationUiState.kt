package com.wanbaohe.constellation.model

import androidx.compose.runtime.Immutable
import com.wanbaohe.core.interfaces.calendar.DailyAlmanacSnapshot
import com.wanbaohe.core.interfaces.constellation.BirthSkyProfile
import com.wanbaohe.core.interfaces.constellation.ConstellationStageMode
import com.wanbaohe.core.interfaces.constellation.MansionProfile
import com.wanbaohe.core.interfaces.constellation.SkySystem
import com.wanbaohe.core.interfaces.constellation.SynastryReport
import com.wanbaohe.core.interfaces.constellation.ZodiacProfile

@Immutable
data class ConstellationInitParams(
    val signKey: String? = null,
    val partnerKey: String? = null,
    val modeKey: String? = null,
    val systemKey: String? = null,
    val mansionIndex: Int? = null,
)

sealed interface AiDirectorCue {
    data class FocusStar(val starIndex: Int, val label: String) : AiDirectorCue
    data class MorphDepth(val targetDepth: Float) : AiDirectorCue
    data class SetMood(val moodId: Int, val moodKey: String, val energy: Float) : AiDirectorCue
    data object OrbitRing : AiDirectorCue
    data object SynastryPulse : AiDirectorCue
    data object EnergyBurst : AiDirectorCue
    data object ClearMood : AiDirectorCue
}

@Immutable
data class AiDirectorStatus(
    val cue: AiDirectorCue,
    val timestampMs: Long = System.currentTimeMillis(),
)

@Immutable
data class ConstellationUiState(
    val skySystem: SkySystem = SkySystem.WESTERN_ZODIAC,
    val mode: ConstellationStageMode = ConstellationStageMode.CONSTELLATION,
    val activeSign: ZodiacProfile,
    val partnerSign: ZodiacProfile,
    val activeMansion: MansionProfile,
    val lockedSignIndex: Int = 7,
    val lockedMansionIndex: Int = 4,
    val lockedAngleDeg: Float = 0f,
    val depthFactor: Float = 0.22f,
    val audioEnabled: Boolean = true,
    val gyroAvailable: Boolean = true,
    val birthSky: BirthSkyProfile,
    val synastry: SynastryReport,
    val aiSheetVisible: Boolean = false,
    val birthSheetVisible: Boolean = false,
    val synastryPickerVisible: Boolean = false,
    val aiStreaming: Boolean = false,
    val aiAnswer: String = "",
    val aiError: String? = null,
    val aiQuestion: String = "",
    val aiDirectorStatus: AiDirectorStatus? = null,
    val focusedStarIndex: Int? = null,
    val showingLiveTransit: Boolean = false,
    val liveSky: BirthSkyProfile? = null,
    val todayAlmanac: DailyAlmanacSnapshot? = null,
    val hasSavedBirthProfile: Boolean = false,
)
