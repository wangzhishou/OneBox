/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.recordcenter.data

import com.wanbaohe.core.interfaces.profile.LocalPersonalProfile
import com.wanbaohe.core.interfaces.profile.LocalPersonalProfileStore
import com.wanbaohe.core.interfaces.profile.PersonalGender
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * 健康基础信息(性别/年龄/身高/体重/个人备注)，底层与全局 [LocalPersonalProfileStore] 同源同步。
 */
data class HealthProfile(
    val gender: Gender = Gender.UNSET,
    val age: Int? = null,
    val heightCm: Float? = null,
    val weightKg: Float? = null,
    val note: String = "",
) {
    val isSet: Boolean
        get() = gender != Gender.UNSET || age != null || heightCm != null || weightKg != null || note.isNotBlank()

    enum class Gender { UNSET, MALE, FEMALE }
}

/** 代理全局纯本地个人档案仓库，与「用户资料 / 生肖 / 星座 / 万年历」共用单源数据 */
@Singleton
class HealthProfileStore @Inject constructor(
    private val personalProfileStore: LocalPersonalProfileStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val profile: StateFlow<HealthProfile> = personalProfileStore.profile
        .map { it.toHealthProfile() }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = personalProfileStore.profile.value.toHealthProfile(),
        )

    fun save(profile: HealthProfile) {
        val existing = personalProfileStore.profile.value
        val gender = when (profile.gender) {
            HealthProfile.Gender.UNSET -> PersonalGender.UNSET
            HealthProfile.Gender.MALE -> PersonalGender.MALE
            HealthProfile.Gender.FEMALE -> PersonalGender.FEMALE
        }
        // 若用户已设生辰且未改年龄，保留生辰；若显式改动了年龄则记入覆盖值
        val ageChanged = profile.age != existing.effectiveAge
        personalProfileStore.save(
            existing.copy(
                gender = gender,
                ageOverride = if (ageChanged) profile.age else existing.ageOverride,
                heightCm = profile.heightCm,
                weightKg = profile.weightKg,
                note = profile.note.trim(),
            )
        )
    }

    private fun LocalPersonalProfile.toHealthProfile(): HealthProfile = HealthProfile(
        gender = when (gender) {
            PersonalGender.UNSET -> HealthProfile.Gender.UNSET
            PersonalGender.MALE -> HealthProfile.Gender.MALE
            PersonalGender.FEMALE -> HealthProfile.Gender.FEMALE
        },
        age = effectiveAge,
        heightCm = heightCm,
        weightKg = weightKg,
        note = note,
    )
}
