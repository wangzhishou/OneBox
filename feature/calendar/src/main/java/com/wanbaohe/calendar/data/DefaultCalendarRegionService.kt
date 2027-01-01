package com.wanbaohe.calendar.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.icu.util.Calendar
import androidx.core.app.LocaleManagerCompat
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.shifenmiao.core.R
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.shifenmiao.model.activity.ActivityCategory
import com.wanbaohe.calendar.ui.CalendarLocalizer
import com.wanbaohe.core.interfaces.calendar.CalendarChange
import com.wanbaohe.core.interfaces.calendar.CalendarRegion
import com.wanbaohe.core.interfaces.calendar.CalendarRegionService
import com.wanbaohe.core.interfaces.calendar.RegionalCalendar
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withContext
import org.json.JSONObject

private val Context.calendarStore by preferencesDataStore("calendar_region")
private val selectionKey = stringPreferencesKey("region")

@Singleton
class DefaultCalendarRegionService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val provider: OfflineHolidayProvider,
    private val log: Lazy<ActivityLogRecorder>,
) : CalendarRegionService {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val changes = callbackFlow<Unit> {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { trySend(Unit) }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_LOCALE_CHANGED)
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        trySend(Unit)
        awaitClose { context.unregisterReceiver(receiver) }
    }

    override val calendars: Flow<RegionalCalendar> by lazy {
        combine(context.calendarStore.data, changes) { prefs, _ -> resolve(prefs) }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)
            .shareIn(scope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L), replay = 1)
    }

    private fun country(selection: String): String {
        val raw = if (selection != CalendarRegionService.SYSTEM) selection else {
            // On Android 13+, even Resources.getSystem() may contain the per-app language.
            val system = LocaleManagerCompat.getSystemLocales(context)[0] ?: return "001"
            system.getUnicodeLocaleType("rg")?.take(2)?.uppercase(Locale.ROOT)
                ?: system.country.ifEmpty { "001" }
        }
        return CalendarRegionService.normalize(raw)
    }

    private fun overlayKey(country: String) = booleanPreferencesKey("almanac_$country")

    private fun defaultAlmanac(country: String): Boolean =
        CalendarRegion.entries.find { it.name == country } in CalendarRegionService.chineseAlmanacRegions

    private fun resolve(prefs: Preferences): RegionalCalendar {
        val selection = CalendarRegionService.normalize(prefs[selectionKey] ?: CalendarRegionService.SYSTEM)
        val country = country(selection)
        val region = CalendarRegion.entries.find { it.name == country }
        val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
        val week = Calendar.getWeekDataForRegion(country)
        fun iso(day: Int) = DayOfWeek.of((day + 5) % 7 + 1)
        val weekend = buildSet {
            var day = iso(week.weekendOnset)
            val last = iso(week.weekendCease).minus(if (week.weekendCeaseMillis == 0) 1L else 0L)
            while (add(day) && day != last) day = day.plus(1)
        }
        return RegionalCalendar(
            selection, country, region, locale, iso(week.firstDayOfWeek), weekend,
            prefs[overlayKey(country)] ?: defaultAlmanac(country),
            LocalDate.now(), region?.let { provider.load(it, locale) }.orEmpty(),
        )
    }

    override suspend fun select(code: String, byAgent: Boolean): CalendarChange {
        val normalized = CalendarRegionService.normalize(code.trim().uppercase(Locale.ROOT))
        if (normalized !in CalendarRegionService.choices) {
            return CalendarChange(calendars.first(), changed = false, unsupported = true)
        }
        return update(byAgent) {
            val changed = (it[selectionKey] ?: CalendarRegionService.SYSTEM) != normalized
            if (changed) it[selectionKey] = normalized
            changed
        }
    }

    override suspend fun setChineseAlmanac(enabled: Boolean, byAgent: Boolean): CalendarChange =
        update(byAgent) {
            val country = country(it[selectionKey] ?: CalendarRegionService.SYSTEM)
            val key = overlayKey(country)
            val changed = (it[key] ?: defaultAlmanac(country)) != enabled
            if (changed) it[key] = enabled
            changed
        }

    private suspend fun update(
        byAgent: Boolean,
        transform: (androidx.datastore.preferences.core.MutablePreferences) -> Boolean,
    ): CalendarChange = withContext(Dispatchers.IO) {
        var changed = false
        val prefs = context.calendarStore.edit {
            changed = transform(it)
        }
        val calendar = resolve(prefs)
        if (changed) {
            try {
                log.get().record(
                    category = ActivityCategory.OTHER,
                    title = context.getString(R.string.calendar_region),
                    appTitle = context.getString(R.string.calendar),
                    description = calendar.selection,
                    screenRoute = "1004",
                    payload = JSONObject().put("actorType", if (byAgent) "AGENT" else "USER")
                        .put("region", calendar.selection).put("almanac", calendar.chineseAlmanac).toString(),
                    dedupKey = "calendar_region",
                )
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.util.Log.w("CalendarRegion", "Could not record setting change", error)
            }
        }
        CalendarChange(calendar, changed)
    }

    @Volatile private var labels: CalendarLocalizer? = null

    private fun labels(calendar: RegionalCalendar): CalendarLocalizer =
        labels?.takeIf { it.locale == calendar.locale }
            ?: CalendarLocalizer(context.resources, calendar.locale).also { labels = it }

    override fun dayLabel(calendar: RegionalCalendar, date: LocalDate): String? {
        if (calendar.holiday(date)?.workingWeekend == true) return context.getString(R.string.calendar_workday)
        val event = CalendarFestivalResolver.events(calendar, date).firstOrNull() ?: return null
        return labels(calendar).festivalName(event.name, event.type)
    }

    override fun lunarDayLabel(calendar: RegionalCalendar, date: LocalDate): String? =
        if (calendar.chineseAlmanac) labels(calendar).lunarDayName(CalendarFestivalResolver.lunarDay(date)) else null
}
