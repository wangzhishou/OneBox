package com.wanbaohe.core.profile

import com.tencent.mmkv.MMKV
import com.wanbaohe.core.interfaces.profile.LocalPersonalProfile
import com.wanbaohe.core.interfaces.profile.LocalPersonalProfileStore
import com.wanbaohe.core.interfaces.profile.PersonalGender
import dagger.Binds
import dagger.Module
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 纯本地 MMKV 个人档案仓库：
 * 直接复用原健康档案 STORAGE_ID("health_profile") 与既有字段 key，
 * 零迁移无损扩展生辰（年月日时）与个人备注，数据仅保留在设备本地。
 */
@Singleton
class MmkvLocalPersonalProfileStore @Inject constructor() : LocalPersonalProfileStore {

    private val mmkv: MMKV by lazy { MMKV.mmkvWithID(STORAGE_ID) }

    private val _profile = MutableStateFlow(load())
    override val profile: StateFlow<LocalPersonalProfile> = _profile.asStateFlow()

    override fun save(profile: LocalPersonalProfile) {
        val sanitized = profile.copy(note = profile.note.trim())
        mmkv.encode(KEY_GENDER, sanitized.gender.ordinal)
        sanitized.birthYear?.let { mmkv.encode(KEY_BIRTH_YEAR, it) } ?: mmkv.removeValueForKey(KEY_BIRTH_YEAR)
        sanitized.birthMonth?.let { mmkv.encode(KEY_BIRTH_MONTH, it) } ?: mmkv.removeValueForKey(KEY_BIRTH_MONTH)
        sanitized.birthDay?.let { mmkv.encode(KEY_BIRTH_DAY, it) } ?: mmkv.removeValueForKey(KEY_BIRTH_DAY)
        sanitized.birthHour?.let { mmkv.encode(KEY_BIRTH_HOUR, it) } ?: mmkv.removeValueForKey(KEY_BIRTH_HOUR)
        sanitized.ageOverride?.let { mmkv.encode(KEY_AGE, it) } ?: mmkv.removeValueForKey(KEY_AGE)
        sanitized.heightCm?.let { mmkv.encode(KEY_HEIGHT, it) } ?: mmkv.removeValueForKey(KEY_HEIGHT)
        sanitized.weightKg?.let { mmkv.encode(KEY_WEIGHT, it) } ?: mmkv.removeValueForKey(KEY_WEIGHT)
        if (sanitized.note.isNotEmpty()) {
            mmkv.encode(KEY_NOTE, sanitized.note)
        } else {
            mmkv.removeValueForKey(KEY_NOTE)
        }
        _profile.value = sanitized
    }

    override fun updateBirth(year: Int, month: Int, day: Int, hour: Int?) {
        val current = _profile.value
        save(
            current.copy(
                birthYear = year.coerceIn(1900, 2100),
                birthMonth = month.coerceIn(1, 12),
                birthDay = day.coerceIn(1, 31),
                birthHour = hour?.coerceIn(0, 23) ?: current.birthHour,
                ageOverride = null,
            )
        )
    }

    override fun clearBirth() {
        val current = _profile.value
        save(
            current.copy(
                birthYear = null,
                birthMonth = null,
                birthDay = null,
                birthHour = null,
            )
        )
    }

    private fun load(): LocalPersonalProfile {
        val gender = PersonalGender.entries
            .getOrElse(mmkv.decodeInt(KEY_GENDER, 0)) { PersonalGender.UNSET }
        return LocalPersonalProfile(
            gender = gender,
            birthYear = if (mmkv.containsKey(KEY_BIRTH_YEAR)) mmkv.decodeInt(KEY_BIRTH_YEAR) else null,
            birthMonth = if (mmkv.containsKey(KEY_BIRTH_MONTH)) mmkv.decodeInt(KEY_BIRTH_MONTH) else null,
            birthDay = if (mmkv.containsKey(KEY_BIRTH_DAY)) mmkv.decodeInt(KEY_BIRTH_DAY) else null,
            birthHour = if (mmkv.containsKey(KEY_BIRTH_HOUR)) mmkv.decodeInt(KEY_BIRTH_HOUR) else null,
            ageOverride = if (mmkv.containsKey(KEY_AGE)) mmkv.decodeInt(KEY_AGE) else null,
            heightCm = if (mmkv.containsKey(KEY_HEIGHT)) mmkv.decodeFloat(KEY_HEIGHT) else null,
            weightKg = if (mmkv.containsKey(KEY_WEIGHT)) mmkv.decodeFloat(KEY_WEIGHT) else null,
            note = mmkv.decodeString(KEY_NOTE, "").orEmpty(),
        )
    }

    private companion object {
        const val STORAGE_ID = "health_profile"
        const val KEY_GENDER = "gender"
        const val KEY_AGE = "age"
        const val KEY_HEIGHT = "height_cm"
        const val KEY_WEIGHT = "weight_kg"
        const val KEY_BIRTH_YEAR = "birth_year"
        const val KEY_BIRTH_MONTH = "birth_month"
        const val KEY_BIRTH_DAY = "birth_day"
        const val KEY_BIRTH_HOUR = "birth_hour"
        const val KEY_NOTE = "personal_note"
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class LocalPersonalProfileModule {
    @Binds
    @Singleton
    abstract fun bindLocalPersonalProfileStore(
        impl: MmkvLocalPersonalProfileStore,
    ): LocalPersonalProfileStore
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface LocalPersonalProfileEntryPoint {
    fun personalProfileStore(): LocalPersonalProfileStore
}
