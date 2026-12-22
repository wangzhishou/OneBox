package com.wanbaohe.moneynotes.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.wanbaohe.moneynotes.data.MoneyNotesRepository
import com.wanbaohe.moneynotes.domain.MoneyNote
import com.wanbaohe.moneynotes.domain.MoneyNoteLoanType
import com.wanbaohe.moneynotes.domain.MoneyNoteStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Calendar
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject

/** Monthly, on-device reminder for interest on active Gold Loan Money Notes. */
@AndroidEntryPoint
class GoldLoanInterestReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var repository: MoneyNotesRepository

    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
                    sync(context, repository.getAll())
                    return@launch
                }
                val noteId = intent?.getStringExtra(EXTRA_NOTE_ID) ?: return@launch
                val note = repository.getAll().firstOrNull { it.id == noteId }
                if (!isEnabled(context) || !isReminderEligible(note)) {
                    cancel(context, noteId)
                    return@launch
                }
                val active = requireNotNull(note)
                showReminder(context, active)
                schedule(context, active)
            } finally {
                pending.finish()
            }
        }
    }

    private fun showReminder(context: Context, note: MoneyNote) {
        val balance = note.balance(LocalDate.now())
        val interest = balance.unpaidInterestPaise
        val amount = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
            .apply { minimumFractionDigits = 0; maximumFractionDigits = 2 }
            .format(interest / 100.0)
        val message = if (interest > 0L) {
            "Accrued interest of " + amount + " is due for " + note.personName + ". Principal is not included."
        } else {
            "Check your monthly interest payment for " + note.personName + "."
        }
        val channelId = "onebox_gold_loan_interest"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Gold loan interest reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Monthly reminders for accrued Gold Loan interest"
                },
            )
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentPending = launchIntent?.let {
            PendingIntent.getActivity(
                context,
                notificationId(note.id),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
        manager.notify(
            notificationId(note.id),
            NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Gold loan interest payment")
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentPending)
                .build(),
        )
    }

    companion object {
        private const val EXTRA_NOTE_ID = "goldLoanNoteId"
        private const val ACTION = "com.wanbaohe.moneynotes.GOLD_LOAN_INTEREST_DUE"
        private const val PREFS = "onebox_gold_loan_reminders"
        private const val PREF_IDS = "scheduled_note_ids"
        private const val PREF_ENABLED = "gold_loan_interest_reminders_enabled"

        private fun notificationId(noteId: String): Int = 50_000 + (noteId.hashCode() and 0x3fff)

        private fun isReminderEligible(note: MoneyNote?): Boolean =
            note != null &&
                note.loanType == MoneyNoteLoanType.GOLD_LOAN &&
                note.interestRateBasisPoints > 0 &&
                note.status(LocalDate.now()) != MoneyNoteStatus.SETTLED

        fun isEnabled(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(PREF_ENABLED, true)

        fun setEnabled(context: Context, enabled: Boolean, notes: List<MoneyNote>) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(PREF_ENABLED, enabled).apply()
            sync(context, notes)
        }

        fun sync(context: Context, notes: List<MoneyNote>) {
            val active = if (isEnabled(context)) notes.filter(::isReminderEligible) else emptyList()
            val activeIds = active.map { it.id }.toSet()
            val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val previousIds = preferences.getStringSet(PREF_IDS, emptySet()).orEmpty().toSet()
            (previousIds - activeIds).forEach { cancel(context, it) }
            active.forEach { schedule(context, it) }
            preferences.edit().putStringSet(PREF_IDS, activeIds).apply()
        }

        private fun schedule(context: Context, note: MoneyNote) {
            if (!isEnabled(context) || !isReminderEligible(note)) {
                cancel(context, note.id)
                return
            }
            val day = note.startDate.dayOfMonth
            val today = LocalDate.now()
            var dueMonth = YearMonth.from(today)
            var due = dueMonth.atDay(minOf(day, dueMonth.lengthOfMonth()))
            if (due.isBefore(today) || (due == today && Calendar.getInstance().get(Calendar.HOUR_OF_DAY) >= 9)) {
                dueMonth = dueMonth.plusMonths(1)
                due = dueMonth.atDay(minOf(day, dueMonth.lengthOfMonth()))
            }
            val trigger = due.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val intent = Intent(context, GoldLoanInterestReminderReceiver::class.java).apply {
                action = ACTION
                data = android.net.Uri.parse("onebox-gold-interest://" + note.id)
                putExtra(EXTRA_NOTE_ID, note.id)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                notificationId(note.id),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
                .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
        }

        private fun cancel(context: Context, noteId: String) {
            val intent = Intent(context, GoldLoanInterestReminderReceiver::class.java).apply {
                action = ACTION
                data = android.net.Uri.parse("onebox-gold-interest://" + noteId)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                notificationId(noteId),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: return
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
            pending.cancel()
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(notificationId(noteId))
        }
    }
}
