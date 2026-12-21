package com.wanbaohe.loantracker.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.wanbaohe.loantracker.data.LoanTrackerRepository
import com.wanbaohe.loantracker.domain.LoanInstallmentStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.text.NumberFormat
import java.util.Locale
import java.time.ZoneId
import java.util.Calendar
import javax.inject.Inject

@AndroidEntryPoint
class LoanEmiReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var repository: LoanTrackerRepository

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
                    LoanEmiReminderScheduler.sync(context, repository.getAll())
                    return@launch
                }
                val loanId = intent.getStringExtra(EXTRA_LOAN_ID) ?: return@launch
                val installmentNumber = intent.getIntExtra(EXTRA_INSTALLMENT, -1)
                val lender = intent.getStringExtra(EXTRA_LENDER) ?: "Loan"
                val amount = intent.getLongExtra(EXTRA_AMOUNT, 0L)
                val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, LoanEmiReminderScheduler.notificationId(loanId))
                val loan = repository.getAll().firstOrNull { it.id == loanId } ?: run {
                    LoanEmiReminderScheduler.cancel(context, loanId)
                    return@launch
                }
                val row = loan.schedule().firstOrNull { it.installmentNumber == installmentNumber }
                if (row == null || row.status == LoanInstallmentStatus.PAID || !loan.remindersEnabled) {
                    LoanEmiReminderScheduler.scheduleNext(context, loan)
                    return@launch
                }
                when (intent.action) {
                    ACTION_PAID -> {
                        if (row.remainingAmountPaise > 0L) {
                            repository.recordPayment(
                                loanId = loanId,
                                installmentNumber = installmentNumber,
                                amountPaise = row.remainingAmountPaise,
                                date = LocalDate.now(),
                                note = "Marked paid from EMI reminder",
                            )
                        } else {
                            repository.updateInstallment(loanId, installmentNumber, LoanInstallmentStatus.PAID)
                        }
                        LoanEmiReminderScheduler.cancel(context, loanId)
                        val updated = repository.getAll().firstOrNull { it.id == loanId }
                        if (updated != null) LoanEmiReminderScheduler.scheduleNext(context, updated)
                        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(notificationId)
                        showNotification(context, notificationId, lender, amount, "Payment marked as paid",
                            "Your EMI payment for " + lender + " is marked as paid.", false, loanId, installmentNumber)
                    }
                    ACTION_YET_TO_PAY -> {
                        repository.updateInstallment(loanId, installmentNumber, LoanInstallmentStatus.UPCOMING)
                        scheduleAt(context, ACTION_CONFIRM, loanId, installmentNumber, lender, amount, notificationId, endOfDayConfirmation())
                    }
                    ACTION_OVERDUE -> {
                        repository.updateInstallment(loanId, installmentNumber, LoanInstallmentStatus.OVERDUE)
                        scheduleAt(context, ACTION_OVERDUE_DAILY, loanId, installmentNumber, lender, amount, notificationId, nextTime(9, 0))
                    }
                    ACTION_CONFIRM -> {
                        showNotification(context, notificationId, lender, amount, "EMI payment confirmation",
                            "Your EMI for " + lender + " is still unpaid. Please confirm its status.", true, loanId, installmentNumber)
                    }
                    ACTION_OVERDUE_DAILY -> {
                        showNotification(context, notificationId, lender, amount, "EMI overdue: " + lender,
                            "Your EMI is overdue. Mark it as paid when payment is complete.", true, loanId, installmentNumber)
                        scheduleAt(context, ACTION_OVERDUE_DAILY, loanId, installmentNumber, lender, amount, notificationId, nextTime(9, 0))
                    }
                    else -> {
                        showNotification(context, notificationId, lender, amount, "EMI due today: " + lender,
                            "Your EMI is due today. Please confirm your payment status.", true, loanId, installmentNumber)
                    }
                }
            } catch (_: Exception) {
                // A notification must never crash the app process; repository errors remain visible on next app open.
            } finally {
                pending.finish()
            }
        }
    }

    private fun showNotification(
        context: Context,
        id: Int,
        lender: String,
        amountPaise: Long,
        title: String,
        message: String,
        showActions: Boolean,
        loanId: String,
        installmentNumber: Int,
    ) {
        val channelId = "onebox_loan_emi_reminders"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Loan EMI reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "EMI due-date, payment confirmation and overdue reminders"
                },
            )
        }
        val formattedAmount = NumberFormat.getCurrencyInstance(Locale("en", "IN")).format(amountPaise / 100.0)
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentPending = launchIntent?.let {
            PendingIntent.getActivity(context, id, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message + " Amount: " + formattedAmount)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message + " Amount: " + formattedAmount))
            .setContentIntent(contentPending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
        if (showActions) {
            builder.addAction(0, "Paid", actionIntent(context, ACTION_PAID, loanId, installmentNumber, lender, amountPaise, id, 30_000 + id))
            builder.addAction(0, "Yet to Pay", actionIntent(context, ACTION_YET_TO_PAY, loanId, installmentNumber, lender, amountPaise, id, 31_000 + id))
            builder.addAction(0, "Overdue", actionIntent(context, ACTION_OVERDUE, loanId, installmentNumber, lender, amountPaise, id, 32_000 + id))
        }
        manager.notify(id, builder.build())
    }

    private fun actionIntent(
        context: Context,
        action: String,
        loanId: String,
        installment: Int,
        lender: String,
        amountPaise: Long,
        id: Int,
        requestCode: Int,
    ): PendingIntent {
        val intent = reminderIntent(context, action, loanId, installment, id).apply {
            putExtra(EXTRA_LENDER, lender)
            putExtra(EXTRA_AMOUNT, amountPaise)
        }
        return PendingIntent.getBroadcast(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun scheduleAt(
        context: Context,
        action: String,
        loanId: String,
        installment: Int,
        lender: String,
        amount: Long,
        id: Int,
        time: Calendar,
    ) {
        val intent = reminderIntent(context, action, loanId, installment, id).apply {
            putExtra(EXTRA_LENDER, lender)
            putExtra(EXTRA_AMOUNT, amount)
        }
        val pending = PendingIntent.getBroadcast(context, 40_000 + id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time.timeInMillis, pending)
    }

    private fun reminderIntent(context: Context, action: String, loanId: String, installment: Int, id: Int): Intent =
        Intent(context, LoanEmiReminderReceiver::class.java).apply {
            this.action = action
            data = Uri.parse("onebox-loan-reminder://" + loanId + if (action == ACTION_DUE) "" else "/followup")
            putExtra(EXTRA_LOAN_ID, loanId)
            putExtra(EXTRA_INSTALLMENT, installment)
            putExtra(EXTRA_NOTIFICATION_ID, id)
        }

    companion object {
        private const val EXTRA_LOAN_ID = "loanId"
        private const val EXTRA_INSTALLMENT = "installmentNumber"
        private const val EXTRA_LENDER = "lender"
        private const val EXTRA_AMOUNT = "amountPaise"
        private const val EXTRA_NOTIFICATION_ID = "notificationId"
        private const val ACTION_DUE = "com.wanbaohe.loantracker.EMI_DUE"
        private const val ACTION_CONFIRM = "com.wanbaohe.loantracker.EMI_CONFIRM"
        private const val ACTION_OVERDUE_DAILY = "com.wanbaohe.loantracker.EMI_OVERDUE_DAILY"
        private const val ACTION_PAID = "com.wanbaohe.loantracker.EMI_PAID"
        private const val ACTION_YET_TO_PAY = "com.wanbaohe.loantracker.EMI_YET_TO_PAY"
        private const val ACTION_OVERDUE = "com.wanbaohe.loantracker.EMI_OVERDUE"

        private fun nextTime(hour: Int, minute: Int): Calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }

        private fun endOfDayConfirmation(): Calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 55)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.MINUTE, 5)
        }
    }
}

object LoanEmiReminderScheduler {
    private const val PREFS = "onebox_loan_tracker_reminders"
    private const val PREF_ENABLED = "emi_reminders_enabled"
    private const val PREF_SCHEDULED_IDS = "scheduled_loan_ids"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(PREF_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean, loans: List<com.wanbaohe.loantracker.domain.LoanTrackerLoan>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(PREF_ENABLED, enabled).apply()
        sync(context, loans)
    }

    fun sync(context: Context, loans: List<com.wanbaohe.loantracker.domain.LoanTrackerLoan>) {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val activeLoans = if (isEnabled(context)) loans.filter { it.remindersEnabled } else emptyList()
        val activeIds = activeLoans.map { it.id }.toSet()
        val previousIds = preferences.getStringSet(PREF_SCHEDULED_IDS, emptySet()).orEmpty().toSet()
        (previousIds - activeIds).forEach { cancel(context, it) }
        activeLoans.forEach { scheduleNext(context, it) }
        preferences.edit().putStringSet(PREF_SCHEDULED_IDS, activeIds).apply()
    }

    fun notificationId(loanId: String): Int = (loanId.hashCode() and 0x3fffffff).coerceAtLeast(1)

    fun scheduleNext(context: Context, loan: com.wanbaohe.loantracker.domain.LoanTrackerLoan) {
        cancel(context, loan.id)
        if (!isEnabled(context) || !loan.remindersEnabled) return
        val row = loan.schedule().firstOrNull { it.status != LoanInstallmentStatus.PAID } ?: return
        val id = notificationId(loan.id)
        val intent = Intent(context, LoanEmiReminderReceiver::class.java).apply {
            action = "com.wanbaohe.loantracker.EMI_DUE"
            data = Uri.parse("onebox-loan-reminder://" + loan.id)
            putExtra("loanId", loan.id)
            putExtra("installmentNumber", row.installmentNumber)
            putExtra("lender", loan.lender)
            putExtra("amountPaise", row.remainingAmountPaise)
            putExtra("notificationId", id)
        }
        val pending = PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val due = row.effectiveDate
        val now = LocalDate.now()
        val alarmTime = Calendar.getInstance().apply {
            if (due.isBefore(now)) {
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
            } else {
                set(Calendar.YEAR, due.year)
                set(Calendar.MONTH, due.monthValue - 1)
                set(Calendar.DAY_OF_MONTH, due.dayOfMonth)
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) {
                    timeInMillis = System.currentTimeMillis() + 5_000L
                }
            }
        }
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarmTime.timeInMillis, pending)
    }

    fun cancel(context: Context, loanId: String) {
        val id = notificationId(loanId)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val dueIntent = Intent(context, LoanEmiReminderReceiver::class.java).apply {
            action = "com.wanbaohe.loantracker.EMI_DUE"
            data = Uri.parse("onebox-loan-reminder://" + loanId)
        }
        val duePending = PendingIntent.getBroadcast(context, id, dueIntent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (duePending != null) {
            alarmManager.cancel(duePending)
            duePending.cancel()
        }
        listOf("com.wanbaohe.loantracker.EMI_CONFIRM", "com.wanbaohe.loantracker.EMI_OVERDUE_DAILY").forEach { action ->
            val followIntent = Intent(context, LoanEmiReminderReceiver::class.java).apply {
                this.action = action
                data = Uri.parse("onebox-loan-reminder://" + loanId + "/followup")
            }
            val followPending = PendingIntent.getBroadcast(context, 40_000 + id, followIntent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            if (followPending != null) {
                alarmManager.cancel(followPending)
                followPending.cancel()
            }
        }
    }
}
