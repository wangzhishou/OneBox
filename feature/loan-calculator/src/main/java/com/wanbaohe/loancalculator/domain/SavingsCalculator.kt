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

package com.wanbaohe.loancalculator.domain

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.wanbaohe.loancalculator.R
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * 储蓄计算模式（三向反推）
 */
enum class SavingsGoalMode(
    @StringRes val labelRes: Int,
) {
    /** 已知目标与期限，反推每月存多少 */
    MONTHLY_DEPOSIT(R.string.savings_mode_monthly_deposit),

    /** 已知目标与每月存入，反推多久能攒够 */
    TIME_TO_GOAL(R.string.savings_mode_time_to_goal),

    /** 已知每月存入与期限，测算到期能攒多少钱 */
    FINAL_AMOUNT(R.string.savings_mode_final_amount),
}

/**
 * 每月存入时机
 */
enum class DepositTiming(
    @StringRes val labelRes: Int,
) {
    /** 月末存入：当月新存入资金下月起计息 */
    END_OF_MONTH(R.string.savings_timing_end_of_month),

    /** 月初存入：当月新存入资金当月即计息 */
    START_OF_MONTH(R.string.savings_timing_start_of_month),
}

/**
 * 逐月储蓄明细（金额精度：分）
 */
@Immutable
data class SavingsScheduleItem(
    val month: Int,
    val deposit: Long,
    val interest: Long,
    val cumulativeContribution: Long,
    val cumulativeInterest: Long,
    val balance: Long,
)

/**
 * 储蓄计算结果（金额精度：分）
 */
@Immutable
data class SavingsResult(
    val mode: SavingsGoalMode,
    val targetAmountFen: Long,
    val initialDepositFen: Long,
    val monthlyDepositFen: Long,
    val months: Int,
    val annualReturnPct: Double,
    val timing: DepositTiming,
    val addedContributionFen: Long,
    val totalInterestFen: Long,
    val finalAmountFen: Long,
    val schedule: List<SavingsScheduleItem>,
    val isUnreachable: Boolean = false,
)

/**
 * 储蓄与复利计算器（纯函数，无副作用，全部分单位精度）
 */
object SavingsCalculator {

    private const val MAX_MONTHS = 1200 // 100 年上限，防止无限循环

    /**
     * 模式 1：反推每月需存金额
     */
    fun calculateMonthlyDeposit(
        targetAmountFen: Long,
        initialDepositFen: Long,
        months: Int,
        annualReturnPct: Double,
        timing: DepositTiming,
    ): SavingsResult {
        val safeInitial = initialDepositFen.coerceAtLeast(0L)
        val safeMonths = months.coerceIn(1, MAX_MONTHS)
        val r = (annualReturnPct.coerceAtLeast(0.0)) / 100.0 / 12.0

        val initialFutureValue = safeInitial.toDouble() * (1.0 + r).pow(safeMonths)
        val remainingGap = (targetAmountFen.toDouble() - initialFutureValue).coerceAtLeast(0.0)

        val monthlyDepositFen = if (remainingGap <= 0.0) {
            0L
        } else if (r == 0.0) {
            ceil(remainingGap / safeMonths).roundToLong()
        } else {
            val annuityFactor = ((1.0 + r).pow(safeMonths) - 1.0) / r
            val timingFactor = if (timing == DepositTiming.START_OF_MONTH) (1.0 + r) else 1.0
            ceil(remainingGap / (annuityFactor * timingFactor)).roundToLong()
        }

        val schedule = buildSchedule(
            initialDepositFen = safeInitial,
            monthlyDepositFen = monthlyDepositFen,
            months = safeMonths,
            monthlyRate = r,
            timing = timing,
        )
        val last = schedule.lastOrNull()
        return SavingsResult(
            mode = SavingsGoalMode.MONTHLY_DEPOSIT,
            targetAmountFen = targetAmountFen,
            initialDepositFen = safeInitial,
            monthlyDepositFen = monthlyDepositFen,
            months = safeMonths,
            annualReturnPct = annualReturnPct.coerceAtLeast(0.0),
            timing = timing,
            addedContributionFen = monthlyDepositFen * safeMonths,
            totalInterestFen = last?.cumulativeInterest ?: 0L,
            finalAmountFen = last?.balance ?: safeInitial,
            schedule = schedule,
        )
    }

    /**
     * 模式 2：反推多久能攒够
     */
    fun calculateTimeToGoal(
        targetAmountFen: Long,
        initialDepositFen: Long,
        monthlyDepositFen: Long,
        annualReturnPct: Double,
        timing: DepositTiming,
    ): SavingsResult {
        val safeInitial = initialDepositFen.coerceAtLeast(0L)
        val safeMonthly = monthlyDepositFen.coerceAtLeast(0L)
        val r = (annualReturnPct.coerceAtLeast(0.0)) / 100.0 / 12.0

        if (safeInitial >= targetAmountFen) {
            return SavingsResult(
                mode = SavingsGoalMode.TIME_TO_GOAL,
                targetAmountFen = targetAmountFen,
                initialDepositFen = safeInitial,
                monthlyDepositFen = safeMonthly,
                months = 0,
                annualReturnPct = annualReturnPct.coerceAtLeast(0.0),
                timing = timing,
                addedContributionFen = 0L,
                totalInterestFen = 0L,
                finalAmountFen = safeInitial,
                schedule = emptyList(),
            )
        }

        if (safeMonthly == 0L && (r == 0.0 || safeInitial == 0L)) {
            return SavingsResult(
                mode = SavingsGoalMode.TIME_TO_GOAL,
                targetAmountFen = targetAmountFen,
                initialDepositFen = safeInitial,
                monthlyDepositFen = safeMonthly,
                months = 0,
                annualReturnPct = annualReturnPct.coerceAtLeast(0.0),
                timing = timing,
                addedContributionFen = 0L,
                totalInterestFen = 0L,
                finalAmountFen = safeInitial,
                schedule = emptyList(),
                isUnreachable = true,
            )
        }

        val estimatedMonths = if (r == 0.0) {
            ceil((targetAmountFen - safeInitial).toDouble() / safeMonthly.toDouble()).toInt()
        } else {
            val factor = if (timing == DepositTiming.START_OF_MONTH) (1.0 + r) else 1.0
            val pmtAdj = safeMonthly.toDouble() * factor
            val numerator = targetAmountFen.toDouble() * r + pmtAdj
            val denominator = safeInitial.toDouble() * r + pmtAdj
            if (denominator <= 0.0 || numerator <= denominator) {
                1
            } else {
                ceil(ln(numerator / denominator) / ln(1.0 + r)).toInt()
            }
        }

        if (estimatedMonths > MAX_MONTHS) {
            return SavingsResult(
                mode = SavingsGoalMode.TIME_TO_GOAL,
                targetAmountFen = targetAmountFen,
                initialDepositFen = safeInitial,
                monthlyDepositFen = safeMonthly,
                months = MAX_MONTHS,
                annualReturnPct = annualReturnPct.coerceAtLeast(0.0),
                timing = timing,
                addedContributionFen = 0L,
                totalInterestFen = 0L,
                finalAmountFen = safeInitial,
                schedule = emptyList(),
                isUnreachable = true,
            )
        }

        val schedule = ArrayList<SavingsScheduleItem>(estimatedMonths.coerceAtLeast(1))
        var balance = safeInitial.toDouble()
        var cumulativeInterest = 0L
        var actualMonths = 0

        for (month in 1..MAX_MONTHS) {
            val interestDouble = if (timing == DepositTiming.START_OF_MONTH) {
                (balance + safeMonthly) * r
            } else {
                balance * r
            }
            val interestFen = interestDouble.roundToLong()
            balance += safeMonthly + interestFen
            cumulativeInterest += interestFen
            actualMonths = month
            val balanceFen = balance.roundToLong()
            schedule.add(
                SavingsScheduleItem(
                    month = month,
                    deposit = safeMonthly,
                    interest = interestFen,
                    cumulativeContribution = safeInitial + safeMonthly * month,
                    cumulativeInterest = cumulativeInterest,
                    balance = balanceFen,
                )
            )
            if (balanceFen >= targetAmountFen) break
        }

        val last = schedule.last()
        return SavingsResult(
            mode = SavingsGoalMode.TIME_TO_GOAL,
            targetAmountFen = targetAmountFen,
            initialDepositFen = safeInitial,
            monthlyDepositFen = safeMonthly,
            months = actualMonths,
            annualReturnPct = annualReturnPct.coerceAtLeast(0.0),
            timing = timing,
            addedContributionFen = safeMonthly * actualMonths,
            totalInterestFen = last.cumulativeInterest,
            finalAmountFen = last.balance,
            schedule = schedule,
            isUnreachable = last.balance < targetAmountFen,
        )
    }

    /**
     * 模式 3：测算到期能攒多少钱
     */
    fun calculateFinalAmount(
        initialDepositFen: Long,
        monthlyDepositFen: Long,
        months: Int,
        annualReturnPct: Double,
        timing: DepositTiming,
    ): SavingsResult {
        val safeInitial = initialDepositFen.coerceAtLeast(0L)
        val safeMonthly = monthlyDepositFen.coerceAtLeast(0L)
        val safeMonths = months.coerceIn(1, MAX_MONTHS)
        val r = (annualReturnPct.coerceAtLeast(0.0)) / 100.0 / 12.0

        val schedule = buildSchedule(
            initialDepositFen = safeInitial,
            monthlyDepositFen = safeMonthly,
            months = safeMonths,
            monthlyRate = r,
            timing = timing,
        )
        val last = schedule.last()
        return SavingsResult(
            mode = SavingsGoalMode.FINAL_AMOUNT,
            targetAmountFen = last.balance,
            initialDepositFen = safeInitial,
            monthlyDepositFen = safeMonthly,
            months = safeMonths,
            annualReturnPct = annualReturnPct.coerceAtLeast(0.0),
            timing = timing,
            addedContributionFen = safeMonthly * safeMonths,
            totalInterestFen = last.cumulativeInterest,
            finalAmountFen = last.balance,
            schedule = schedule,
        )
    }

    private fun buildSchedule(
        initialDepositFen: Long,
        monthlyDepositFen: Long,
        months: Int,
        monthlyRate: Double,
        timing: DepositTiming,
    ): List<SavingsScheduleItem> {
        val schedule = ArrayList<SavingsScheduleItem>(months)
        var balance = initialDepositFen.toDouble()
        var cumulativeInterest = 0L

        for (month in 1..months) {
            val interestDouble = if (timing == DepositTiming.START_OF_MONTH) {
                (balance + monthlyDepositFen) * monthlyRate
            } else {
                balance * monthlyRate
            }
            val interestFen = interestDouble.roundToLong()
            balance += monthlyDepositFen + interestFen
            cumulativeInterest += interestFen
            schedule.add(
                SavingsScheduleItem(
                    month = month,
                    deposit = monthlyDepositFen,
                    interest = interestFen,
                    cumulativeContribution = initialDepositFen + monthlyDepositFen * month,
                    cumulativeInterest = cumulativeInterest,
                    balance = balance.roundToLong(),
                )
            )
        }
        return schedule
    }
}
