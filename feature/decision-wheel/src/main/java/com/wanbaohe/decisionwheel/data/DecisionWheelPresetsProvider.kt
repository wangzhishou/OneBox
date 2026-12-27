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

package com.wanbaohe.decisionwheel.data

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import com.wanbaohe.decisionwheel.R

/**
 * 预置场景分类（复用已完备 21 语言的 `preset_category_*` 字符串资源）。
 */
enum class WheelPresetCategory(@StringRes val labelRes: Int) {
    DAILY(R.string.preset_category_daily),
    PARTY(R.string.preset_category_party),
    WORK(R.string.preset_category_work),
    COUPLE(R.string.preset_category_couple),
}

/**
 * Provides decision wheel preset titles, categories, HCT seed hues, and option names
 * from Android resources.
 */
class DecisionWheelPresetsProvider(
    private val appContext: Context
) {

    fun getString(@StringRes id: Int): String = appContext.getString(id)

    fun defaultNewWheelTitle(): String = getString(R.string.new_wheel_name)

    fun defaultNewWheelOptionNames(): List<String> = listOf(
        getString(R.string.option_1),
        getString(R.string.option_2)
    )

    fun copyTitleSuffix(): String = getString(R.string.wheel_copy_suffix)

    fun defaultPresetTitle(): String = getString(R.string.preset_food)

    /**
     * 精选常驻模板列表：10 个高共鸣场景，各自具备差异化 HCT 起点色相与分类标签。
     */
    fun presets(): List<PresetDefinitionLocalized> = listOf(
        PresetDefinition(
            id = "food",
            category = WheelPresetCategory.DAILY,
            seedHue = 28f,
            titleRes = R.string.preset_food,
            optionRes = listOf(
                R.string.food_hotpot,
                R.string.food_bbq,
                R.string.food_malatang,
                R.string.food_noodles,
                R.string.food_burger,
                R.string.food_salad,
                R.string.food_japanese,
                R.string.food_mystery_takeout
            )
        ),
        PresetDefinition(
            id = "drink",
            category = WheelPresetCategory.DAILY,
            seedHue = 172f,
            titleRes = R.string.preset_drink,
            optionRes = listOf(
                R.string.drink_iced_americano,
                R.string.drink_coconut_latte,
                R.string.drink_milk_tea,
                R.string.drink_sparkling_water,
                R.string.drink_tea,
                R.string.drink_water
            )
        ),
        PresetDefinition(
            id = "buy_or_not",
            category = WheelPresetCategory.DAILY,
            seedHue = 252f,
            titleRes = R.string.preset_buy_or_not,
            optionRes = listOf(
                R.string.buy_now,
                R.string.buy_wait_three_days,
                R.string.buy_find_dupe,
                R.string.buy_ask_friend,
                R.string.buy_earn_more,
                R.string.buy_skip_save
            )
        ),
        PresetDefinition(
            id = "drink_penalty",
            category = WheelPresetCategory.PARTY,
            seedHue = 334f,
            titleRes = R.string.preset_drink_penalty,
            optionRes = listOf(
                R.string.penalty_one,
                R.string.penalty_two,
                R.string.penalty_half,
                R.string.penalty_bottoms_up,
                R.string.penalty_substitute,
                R.string.penalty_everyone,
                R.string.penalty_spared,
                R.string.penalty_double
            )
        ),
        PresetDefinition(
            id = "truth_dare",
            category = WheelPresetCategory.PARTY,
            seedHue = 290f,
            titleRes = R.string.preset_truth_dare,
            optionRes = listOf(
                R.string.td_truth,
                R.string.td_dare,
                R.string.td_truth_hard,
                R.string.td_dare_hard,
                R.string.td_pick_someone,
                R.string.td_you_choose,
                R.string.td_pass,
                R.string.td_free_pass
            )
        ),
        PresetDefinition(
            id = "who_pays",
            category = WheelPresetCategory.PARTY,
            seedHue = 58f,
            titleRes = R.string.preset_who_pays,
            optionRes = listOf(
                R.string.pay_me,
                R.string.pay_you,
                R.string.pay_aa,
                R.string.pay_loser_milk_tea,
                R.string.pay_rps,
                R.string.pay_youngest_free
            )
        ),
        PresetDefinition(
            id = "blame",
            category = WheelPresetCategory.WORK,
            seedHue = 208f,
            titleRes = R.string.preset_blame,
            optionRes = listOf(
                R.string.blame_requirements,
                R.string.blame_design,
                R.string.blame_backend,
                R.string.blame_test_env,
                R.string.blame_boss,
                R.string.blame_network,
                R.string.blame_legacy
            )
        ),
        PresetDefinition(
            id = "after_work",
            category = WheelPresetCategory.WORK,
            seedHue = 132f,
            titleRes = R.string.preset_after_work,
            optionRes = listOf(
                R.string.after_work_chill,
                R.string.after_work_walk,
                R.string.after_work_cafe,
                R.string.after_work_workout,
                R.string.after_work_tidy,
                R.string.after_work_dinner,
                R.string.after_work_read,
                R.string.after_work_sleep
            )
        ),
        PresetDefinition(
            id = "date_night",
            category = WheelPresetCategory.COUPLE,
            seedHue = 356f,
            titleRes = R.string.preset_date_night,
            optionRes = listOf(
                R.string.date_movie,
                R.string.date_dinner,
                R.string.date_walk,
                R.string.date_game,
                R.string.date_cook,
                R.string.date_travel
            )
        ),
        PresetDefinition(
            id = "chores",
            category = WheelPresetCategory.COUPLE,
            seedHue = 96f,
            titleRes = R.string.preset_chores,
            optionRes = listOf(
                R.string.chore_dishes,
                R.string.chore_floor,
                R.string.chore_laundry,
                R.string.chore_trash,
                R.string.chore_cooking,
                R.string.chore_groceries
            )
        )
    ).map { it.localize(appContext) }

    data class PresetDefinition(
        val id: String,
        val category: WheelPresetCategory,
        val seedHue: Float,
        @StringRes val titleRes: Int,
        val optionRes: List<Int>
    ) {
        fun localize(context: Context): PresetDefinitionLocalized {
            return PresetDefinitionLocalized(
                id = id,
                category = category,
                seedColor = Color(ColorUtils.M3HCTToColor(seedHue, 36f, 76f)),
                title = context.getString(titleRes),
                options = optionRes.map(context::getString)
            )
        }
    }

    @Immutable
    data class PresetDefinitionLocalized(
        val id: String,
        val category: WheelPresetCategory,
        val seedColor: Color,
        val title: String,
        val options: List<String>
    )
}
