package com.wanbaohe.calendar.ui

import androidx.compose.runtime.Composable
import com.wanbaohe.calendar.data.FestivalType

@Composable
internal fun localizedZodiac(name: String): String =
    rememberCalendarLocalizer().zodiac(name)

@Composable
internal fun localizedConstellation(name: String): String =
    rememberCalendarLocalizer().constellation(name)

@Composable
internal fun localizedSolarFestival(name: String): String =
    rememberCalendarLocalizer().festival(name)

@Composable
internal fun localizedSolarTerm(name: String): String =
    rememberCalendarLocalizer().solarTerm(name)

@Composable
internal fun localizedFestivalName(name: String, type: FestivalType): String =
    rememberCalendarLocalizer().festivalName(name, type)
