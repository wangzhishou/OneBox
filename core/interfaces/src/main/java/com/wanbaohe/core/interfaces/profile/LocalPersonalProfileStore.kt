package com.wanbaohe.core.interfaces.profile

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import java.time.Period
import kotlinx.coroutines.flow.StateFlow

enum class PersonalGender {
    UNSET,
    MALE,
    FEMALE,
}

/**
 * 纯本地个人资料档案（不上传服务端）：
 * 统一承载性别、出生公历日期与时辰、身高、体重与个人备注，
 * 供「用户资料」「健康记录」「十二生肖」「星座」「万年历八字」与本地 AI 上下文共享。
 */
@Immutable
data class LocalPersonalProfile(
    val gender: PersonalGender = PersonalGender.UNSET,
    val birthYear: Int? = null,
    val birthMonth: Int? = null,
    val birthDay: Int? = null,
    val birthHour: Int? = null,
    val ageOverride: Int? = null,
    val heightCm: Float? = null,
    val weightKg: Float? = null,
    val note: String = "",
) {
    val hasBirthDate: Boolean
        get() = birthYear != null && birthMonth != null && birthDay != null

    /** 若已设置出生日期则按公历实岁动态推算，否则回退至历史手动填写的年龄 */
    val effectiveAge: Int?
        get() {
            val y = birthYear
            val m = birthMonth
            val d = birthDay
            if (y != null && m != null && d != null) {
                val computed = runCatching {
                    val birth = LocalDate.of(y, m, d)
                    val today = LocalDate.now()
                    if (birth.isAfter(today)) null else Period.between(birth, today).years
                }.getOrNull()
                if (computed != null && computed in 0..150) return computed
            }
            return ageOverride
        }

    val isHealthSet: Boolean
        get() = gender != PersonalGender.UNSET ||
            effectiveAge != null ||
            heightCm != null ||
            weightKg != null ||
            note.isNotBlank()

    val isSet: Boolean
        get() = isHealthSet || hasBirthDate
}

interface LocalPersonalProfileStore {
    val profile: StateFlow<LocalPersonalProfile>

    fun save(profile: LocalPersonalProfile)

    /** 仅更新生辰（保留身高、体重、性别与备注），供生肖/星座/八字页快捷同步 */
    fun updateBirth(year: Int, month: Int, day: Int, hour: Int? = null)

    fun clearBirth()
}
