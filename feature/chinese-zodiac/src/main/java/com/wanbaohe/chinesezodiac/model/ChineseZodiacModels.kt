package com.wanbaohe.chinesezodiac.model

import androidx.compose.runtime.Immutable
import com.wanbaohe.core.interfaces.calendar.DailyAlmanacSnapshot
import com.wanbaohe.core.interfaces.chinesezodiac.ChineseZodiacProfile
import com.wanbaohe.core.interfaces.chinesezodiac.SexagenaryYearInfo
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacRelationType
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacStageMode
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacSynastryReport

@Immutable
data class ChineseZodiacInitParams(
    val zodiacKey: String? = null,
    val partnerKey: String? = null,
    val modeKey: String? = null,
    val year: Int? = null,
)

@Immutable
data class ZodiacAiDirectorStatus(
    val label: String,
    val timestampMs: Long,
)

sealed interface ZodiacAiDirectorCue {
    data class FocusZodiac(val index: Int) : ZodiacAiDirectorCue
    data class SwitchMode(val mode: ZodiacStageMode) : ZodiacAiDirectorCue
    data object EnergyBurst : ZodiacAiDirectorCue
    data object SpinShowcase : ZodiacAiDirectorCue
    data object PulseRelations : ZodiacAiDirectorCue
    data object CheerJump : ZodiacAiDirectorCue
}

@Immutable
data class ChineseZodiacUiState(
    val mode: ZodiacStageMode = ZodiacStageMode.STAGE,
    val activeZodiac: ChineseZodiacProfile,
    val partnerZodiac: ChineseZodiacProfile,
    val yearInfo: SexagenaryYearInfo,
    val synastry: ZodiacSynastryReport,
    val showSanHe: Boolean = true,
    val showLiuHe: Boolean = true,
    val showLiuChong: Boolean = true,
    val audioEnabled: Boolean = true,
    val birthPickerVisible: Boolean = false,
    val synastryPickerVisible: Boolean = false,
    val detailSheetVisible: Boolean = false,
    val aiSheetVisible: Boolean = false,
    val aiLoading: Boolean = false,
    val aiText: String = "",
    val aiError: String? = null,
    val directorStatus: ZodiacAiDirectorStatus? = null,
    val todayAlmanac: DailyAlmanacSnapshot? = null,
    val todayDayRelation: ZodiacRelationType? = null,
    val currentYearBranchIndex: Int = 0,
    val currentYearRelation: ZodiacRelationType = ZodiacRelationType.NEUTRAL,
    val compareCurrentYear: Boolean = false,
    val hasSavedBirthProfile: Boolean = false,
    val currentDoubleHourBranch: Int = 0,
    val birthMonth: Int = 6,
    val birthDay: Int = 15,
)
