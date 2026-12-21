package com.wanbaohe.moneynotes.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.wanbaohe.moneynotes.data.MoneyNotesRepository
import com.wanbaohe.moneynotes.domain.MoneyNote
import com.wanbaohe.moneynotes.domain.MoneyNoteDirection
import com.wanbaohe.moneynotes.domain.MoneyNoteLoanType
import com.wanbaohe.moneynotes.domain.MoneyNotePayment
import com.wanbaohe.moneynotes.domain.MoneyNotePaymentAllocation
import com.wanbaohe.moneynotes.domain.MoneyNoteStatus
import com.wanbaohe.moneynotes.domain.MoneyNoteStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.Duration
import java.util.Locale
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import com.wanbaohe.moneynotes.reminders.GoldLoanInterestReminderReceiver

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyNotesScreen(
    repository: MoneyNotesRepository,
    onBack: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var notes by remember { mutableStateOf<List<MoneyNote>>(emptyList()) }
    var selectedTab by remember { mutableStateOf(0) }
    var editor by remember { mutableStateOf<MoneyNote?>(null) }
    var creating by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<MoneyNote?>(null) }
    var deleteTarget by remember { mutableStateOf<MoneyNote?>(null) }
    var successfulPayment by remember { mutableStateOf<Pair<MoneyNote, MoneyNotePayment>?>(null) }
    var paymentTarget by remember { mutableStateOf<MoneyNote?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var overflowMenu by remember { mutableStateOf(false) }
    var backupMode by remember { mutableStateOf<String?>(null) }
    var backupPassphrase by remember { mutableStateOf("") }
    var backupDialogError by remember { mutableStateOf<String?>(null) }
    var pendingBackupBytes by remember { mutableStateOf<ByteArray?>(null) }
    var confirmBackupImport by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf("") }
    var goldRemindersEnabled by remember { mutableStateOf(GoldLoanInterestReminderReceiver.isEnabled(context)) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            goldRemindersEnabled = true
            GoldLoanInterestReminderReceiver.setEnabled(context, true, notes)
        } else {
            goldRemindersEnabled = false
            GoldLoanInterestReminderReceiver.setEnabled(context, false, notes)
        }
    }

    fun reload() {
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { repository.getAll() } }
                .onSuccess {
                    notes = it
                    GoldLoanInterestReminderReceiver.sync(context, it)
                }
                .onFailure { error = it.message ?: "Unable to read encrypted Money Notes" }
        }
    }

    val createBackupPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val bytes = pendingBackupBytes
        if (uri != null && bytes != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                            ?: kotlin.error("Unable to create the selected backup file.")
                    }
                }.onSuccess {
                    pendingBackupBytes = null
                    backupPassphrase = ""
                    backupStatus = "Encrypted Money Notes backup exported successfully."
                }.onFailure { error = it.message ?: "Unable to write encrypted Money Notes backup." }
            }
        } else if (uri == null) {
            pendingBackupBytes = null
        }
    }
    val importBackupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val output = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(8 * 1024)
                            var total = 0
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                require(total <= 50 * 1024 * 1024) { "Backup exceeds the 50 MB import limit." }
                                output.write(buffer, 0, count)
                            }
                            output.toByteArray()
                        } ?: kotlin.error("Unable to read the selected backup file.")
                    }
                }.onSuccess {
                    pendingBackupBytes = it
                    confirmBackupImport = true
                }.onFailure { error = it.message ?: "Unable to read encrypted Money Notes backup." }
            }
        } else {
            backupPassphrase = ""
        }
    }

    LaunchedEffect(repository) { reload() }
    var interestRefreshDay by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = ZonedDateTime.now()
            val nextDay = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            delay(Duration.between(now, nextDay).toMillis().coerceAtLeast(1_000L))
            interestRefreshDay = LocalDate.now()
        }
    }

    val today = interestRefreshDay
    val payTotal = notes.filter { it.direction == MoneyNoteDirection.I_NEED_TO_PAY }
        .sumOf { it.balance(today).totalPaise }
    val collectTotal = notes.filter { it.direction == MoneyNoteDirection.I_NEED_TO_COLLECT }
        .sumOf { it.balance(today).totalPaise }
    val visible = when (selectedTab) {
        1 -> notes.filter { it.direction == MoneyNoteDirection.I_NEED_TO_PAY && it.balance(today).totalPaise > 0L }
        2 -> notes.filter { it.direction == MoneyNoteDirection.I_NEED_TO_COLLECT && it.balance(today).totalPaise > 0L }
        3 -> notes.filter { it.payments.isNotEmpty() || it.balance(today).totalPaise == 0L }
        else -> notes
    }.sortedByDescending { it.startDate }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("Money Notes", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        Text("Borrowed and lent money, all in one place", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    Row {
                        IconButton(onClick = { creating = true }) { Icon(Icons.Default.Payments, contentDescription = "Add money note", tint = MaterialTheme.colorScheme.primary) }
                        Box {
                            IconButton(onClick = { overflowMenu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "More options") }
                            DropdownMenu(expanded = overflowMenu, onDismissRequest = { overflowMenu = false }) {
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = goldRemindersEnabled,
                                                onCheckedChange = { enabled ->
                                                    if (enabled && Build.VERSION.SDK_INT >= 33 &&
                                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                                    ) {
                                                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    } else {
                                                        goldRemindersEnabled = enabled
                                                        GoldLoanInterestReminderReceiver.setEnabled(context, enabled, notes)
                                                    }
                                                },
                                            )
                                            Text("Gold Loan interest reminders")
                                        }
                                    },
                                    onClick = {
                                        val enabled = !goldRemindersEnabled
                                        if (enabled && Build.VERSION.SDK_INT >= 33 &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            goldRemindersEnabled = enabled
                                            GoldLoanInterestReminderReceiver.setEnabled(context, enabled, notes)
                                        }
                                    },
                                )
                                DropdownMenuItem(text = { Text("Export encrypted backup") }, onClick = {
                                    overflowMenu = false
                                    backupPassphrase = ""
                                    backupDialogError = null
                                    backupMode = "export"
                                })
                                DropdownMenuItem(text = { Text("Import encrypted backup") }, onClick = {
                                    overflowMenu = false
                                    backupPassphrase = ""
                                    backupDialogError = null
                                    backupMode = "import"
                                })
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryCard(
                    "I Need to Pay",
                    payTotal,
                    notes.count { it.direction == MoneyNoteDirection.I_NEED_TO_PAY && it.balance(today).totalPaise > 0L }.toString() + " Active",
                    Modifier.weight(1f),
                    Icons.Default.ArrowUpward,
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.primary,
                )
                SummaryCard(
                    "I Need to Collect",
                    collectTotal,
                    notes.count { it.direction == MoneyNoteDirection.I_NEED_TO_COLLECT && it.balance(today).totalPaise > 0L }.toString() + " Active",
                    Modifier.weight(1f),
                    Icons.Default.ArrowDownward,
                    Color(0xFFE5F6EC),
                    Color(0xFF169B69),
                )
            }
            TabRow(selectedTabIndex = selectedTab) {
                listOf("All", "Pay", "Collect", "History").forEachIndexed { index, title ->
                    Tab(selected = selectedTab == index, onClick = { selectedTab = index }, text = { Text(title) })
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (selectedTab == 3) "Payment History" else "My Money Notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(visible.size.toString() + " records", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (visible.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                            Icon(Icons.Default.Wallet, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(15.dp).size(30.dp))
                        }
                        Text(if (selectedTab == 3) "No payment history yet" else "No money notes yet", fontWeight = FontWeight.Bold)
                        Text("Add a note to track borrowed or lent money and repayments.", textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = { creating = true }) { Text("Add Money Note") }
                    }
                }
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(visible, key = { it.id }) { note ->
                        val balance = note.balance(today)
                        val statusColor = when (note.status(today)) {
                            MoneyNoteStatus.PENDING -> Color(0xFFB7791F)
                            MoneyNoteStatus.PARTIALLY_PAID -> Color(0xFF8B5CF6)
                            MoneyNoteStatus.SETTLED -> Color(0xFF15965F)
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { selected = note },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(14.dp)) {
                                        Icon(moneyNoteTypeIcon(note.loanType), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(10.dp).size(23.dp))
                                    }
                                    Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(moneyNoteTypeLabel(note.loanType), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(note.personName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("Started: " + note.startDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(formatMoney(balance.totalPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Surface(color = statusColor.copy(alpha = 0.12f), shape = RoundedCornerShape(9.dp)) {
                                            Text(note.status(today).name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp), color = statusColor, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                Text("Principal: " + formatMoney(balance.principalPaise) + " · Interest: " + formatMoney(balance.unpaidInterestPaise), style = MaterialTheme.typography.bodySmall)
                                if (note.interestRateBasisPoints > 0) {
                                    Text((note.interestRateBasisPoints / 100.0).toString() + "% per year · interest updates daily", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { selected = note }) { Text("View details") }
                                    Spacer(Modifier.weight(1f))
                                    if (balance.totalPaise > 0L) TextButton(onClick = { paymentTarget = note }) { Icon(Icons.Default.Payments, null); Spacer(Modifier.width(4.dp)); Text("Record Payment") }
                                }
                            }
                        }
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Your Money Notes and payment records stay on this device. Encrypted backups can be exported from the menu.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (creating || editor != null) {
        MoneyNoteEditorDialog(
            initial = editor,
            onDismiss = { creating = false; editor = null },
            onSave = { note ->
                scope.launch {
                    runCatching { withContext(Dispatchers.IO) { repository.upsert(note) } }
                        .onSuccess {
                        if (goldRemindersEnabled && note.loanType == MoneyNoteLoanType.GOLD_LOAN && Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        creating = false
                        editor = null
                        error = null
                        reload()
                    }
                        .onFailure { error = it.message ?: "Unable to save record" }
                }
            },
        )
    }

    selected?.let { note ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
                        Icon(moneyNoteTypeIcon(note.loanType), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(9.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 9.dp)) {
                        Text(moneyNoteTypeLabel(note.loanType), fontWeight = FontWeight.Bold)
                        Text(note.personName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { deleteTarget = note; selected = null }) { Icon(Icons.Default.Delete, "Delete money note", tint = MaterialTheme.colorScheme.error) }
                    IconButton(onClick = { selected = null }) { Icon(Icons.Default.Close, "Close") }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Total Due", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatMoney(note.balance(today).totalPaise), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Principal", style = MaterialTheme.typography.labelSmall)
                                    Text(formatMoney(note.balance(today).principalPaise), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Interest", style = MaterialTheme.typography.labelSmall)
                                    Text(formatMoney(note.balance(today).unpaidInterestPaise), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Paid", style = MaterialTheme.typography.labelSmall)
                                    Text(formatMoney(note.payments.sumOf { it.amountPaise }), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    Text("Payment History", fontWeight = FontWeight.Bold)
                    if (note.payments.isEmpty()) Text("No payments recorded yet.", style = MaterialTheme.typography.bodySmall)
                    else note.payments.sortedByDescending { it.date }.forEach { payment ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF15965F), modifier = Modifier.size(18.dp))
                            Column(Modifier.weight(1f).padding(start = 7.dp)) {
                                Text(payment.note.ifBlank { payment.allocation.name.replace('_', ' ') }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(payment.date.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("-" + formatMoney(payment.amountPaise), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Color(0xFF15965F))
                        }
                    }
                    if (note.description.isNotBlank()) Text(note.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { selected = null; editor = note }) { Icon(Icons.Default.Edit, null); Spacer(Modifier.width(4.dp)); Text("Edit") }
                    if (note.balance(today).totalPaise > 0L) TextButton(onClick = { selected = null; paymentTarget = note }) { Text("Record Payment") }
                }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Close") } },
        )
    }

    deleteTarget?.let { note ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Money Note?") },
            text = { Text("Delete the record for ${note.personName} and its complete payment history? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching { withContext(Dispatchers.IO) { repository.delete(note.id) } }
                            .onSuccess { deleteTarget = null; reload() }
                            .onFailure { error = it.message ?: "Unable to delete record" }
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }

    paymentTarget?.let { note ->
        PaymentEditorDialog(
            note = note,
            onDismiss = { paymentTarget = null },
            onSave = { payment ->
                scope.launch {
                    runCatching { withContext(Dispatchers.IO) { repository.recordPayment(note.id, payment) } }
                        .onSuccess { successfulPayment = note.copy(payments = note.payments + payment) to payment; paymentTarget = null; reload() }
                        .onFailure { error = it.message ?: "Unable to record payment" }
                }
            },
        )
    }

    successfulPayment?.let { (updated, payment) ->
        val balance = updated.balance(today)
        AlertDialog(
            onDismissRequest = { successfulPayment = null },
            title = { Text("Payment Successful!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Paid: ${formatMoney(payment.amountPaise)} on ${payment.date}")
                    Text("Remaining principal: ${formatMoney(balance.principalPaise)}")
                    Text("Interest due: ${formatMoney(balance.unpaidInterestPaise)}")
                    Text("Total outstanding: ${formatMoney(balance.totalPaise)}")
                }
            },
            confirmButton = { TextButton(onClick = { successfulPayment = null }) { Text("Done") } },
        )
    }

    backupMode?.let { mode ->
        AlertDialog(
            onDismissRequest = { backupMode = null; backupPassphrase = ""; backupDialogError = null },
            title = { Text(if (mode == "export") "Export encrypted backup" else "Import encrypted backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (mode == "export") "Use a strong passphrase of at least 12 characters. You need it to restore this backup on another device."
                        else "Enter the passphrase used to export this Money Notes backup. Import replaces the current Money Notes records.",
                    )
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it; backupDialogError = null },
                        label = { Text("Backup passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    backupDialogError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (backupPassphrase.length < 12) {
                        backupDialogError = "Passphrase must contain at least 12 characters."
                    } else if (mode == "export") {
                        val secret = backupPassphrase.toCharArray()
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { repository.exportEncryptedBackup(secret) } }
                                .onSuccess {
                                    pendingBackupBytes = it
                                    backupMode = null
                                    backupPassphrase = ""
                                    createBackupPicker.launch("OneBox_Money_Notes_Backup.obmn")
                                }
                                .onFailure { error = it.message ?: "Unable to encrypt Money Notes backup."; backupPassphrase = "" }
                            secret.fill(Char.MIN_VALUE)
                        }
                    } else {
                        backupMode = null
                        importBackupPicker.launch(arrayOf("*/*"))
                    }
                }) { Text(if (mode == "export") "Create backup" else "Choose backup file") }
            },
            dismissButton = { TextButton(onClick = { backupMode = null; backupPassphrase = ""; backupDialogError = null }) { Text("Cancel") } },
        )
    }

    if (confirmBackupImport) {
        AlertDialog(
            onDismissRequest = { confirmBackupImport = false; pendingBackupBytes = null; backupPassphrase = "" },
            title = { Text("Replace Money Notes data?") },
            text = { Text("The encrypted backup replaces every Money Notes record and payment history. This cannot be undone. Export a backup of current data first if you may need it.") },
            confirmButton = {
                TextButton(onClick = {
                    val bytes = pendingBackupBytes
                    val secret = backupPassphrase.toCharArray()
                    if (bytes != null) {
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { repository.importEncryptedBackup(bytes, secret) } }
                                .onSuccess {
                                    backupStatus = "Money Notes backup restored successfully."
                                    pendingBackupBytes = null
                                    backupPassphrase = ""
                                    confirmBackupImport = false
                                    reload()
                                }
                                .onFailure {
                                    confirmBackupImport = false
                                    pendingBackupBytes = null
                                    backupPassphrase = ""
                                    backupMode = "import"
                                    backupDialogError = it.message ?: "Unable to restore encrypted Money Notes backup."
                                }
                            secret.fill(Char.MIN_VALUE)
                        }
                    }
                }) { Text("Replace data") }
            },
            dismissButton = { TextButton(onClick = { confirmBackupImport = false; pendingBackupBytes = null; backupPassphrase = "" }) { Text("Cancel") } },
        )
    }

    if (backupStatus.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { backupStatus = "" },
            title = { Text("Encrypted backup") },
            text = { Text(backupStatus) },
            confirmButton = { TextButton(onClick = { backupStatus = "" }) { Text("OK") } },
        )
    }

    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Money Notes") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoneyNoteDateField(label: String, date: String, onDateChange: (String) -> Unit) {
    var showPicker by remember(date) { mutableStateOf(false) }
    val initialMillis = remember(date) {
        runCatching {
            LocalDate.parse(date.take(10)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrDefault(LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    }
    val pickerState = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    OutlinedTextField(
        value = date,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = {
            IconButton(onClick = { showPicker = true }) {
                Icon(Icons.Default.CalendarMonth, contentDescription = "Choose date")
            }
        },
        modifier = Modifier.fillMaxWidth().clickable { showPicker = true },
        singleLine = true,
    )
    if (showPicker) {
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        onDateChange(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString())
                    }
                    showPicker = false
                }) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancel") } },
        ) {
            androidx.compose.material3.DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun SummaryCard(
    title: String,
    amount: Long,
    caption: String,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    backgroundColor: Color,
    accentColor: Color,
) {
    Surface(modifier, color = backgroundColor, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f), shape = CircleShape) {
                    Icon(icon, null, tint = accentColor, modifier = Modifier.padding(7.dp).size(17.dp))
                }
                Text(title, color = accentColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
            Text(formatMoney(amount), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(caption, color = accentColor, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun moneyNoteTypeLabel(type: MoneyNoteLoanType): String = when (type) {
    MoneyNoteLoanType.GOLD_LOAN -> "Gold Loan"
    MoneyNoteLoanType.LOCAL_LOAN -> "Local Loan"
    MoneyNoteLoanType.FAMILY_FRIENDS -> "Family / Friends"
    MoneyNoteLoanType.OTHER -> "Other"
}

private fun moneyNoteTypeIcon(type: MoneyNoteLoanType) = when (type) {
    MoneyNoteLoanType.GOLD_LOAN -> Icons.Default.Savings
    MoneyNoteLoanType.LOCAL_LOAN -> Icons.Default.AccountBalance
    MoneyNoteLoanType.FAMILY_FRIENDS -> Icons.Default.People
    MoneyNoteLoanType.OTHER -> Icons.Default.ReceiptLong
}

@Composable
private fun MoneyNoteEditorDialog(
    initial: MoneyNote?,
    onDismiss: () -> Unit,
    onSave: (MoneyNote) -> Unit,
) {
    var person by remember(initial) { mutableStateOf(initial?.personName.orEmpty()) }
    var principal by remember(initial) { mutableStateOf(initial?.principalPaise?.let { BigDecimal.valueOf(it, 2).toPlainString() }.orEmpty()) }
    var rate by remember(initial) { mutableStateOf(initial?.interestRateBasisPoints?.let { (it / 100.0).toString() }.orEmpty()) }
    var date by remember(initial) { mutableStateOf(initial?.startDate?.toString() ?: LocalDate.now().toString()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var direction by remember(initial) { mutableStateOf(initial?.direction ?: MoneyNoteDirection.I_NEED_TO_PAY) }
    var loanType by remember(initial) { mutableStateOf(initial?.loanType ?: MoneyNoteLoanType.GOLD_LOAN) }
    var validation by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Money Note" else "Edit Money Note") },
        text = {
            Column(
                Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = direction == MoneyNoteDirection.I_NEED_TO_PAY,
                        onClick = { direction = MoneyNoteDirection.I_NEED_TO_PAY },
                        label = { Text("I Need to Pay") },
                        leadingIcon = { Icon(Icons.Default.ArrowUpward, null) },
                    )
                    FilterChip(
                        selected = direction == MoneyNoteDirection.I_NEED_TO_COLLECT,
                        onClick = { direction = MoneyNoteDirection.I_NEED_TO_COLLECT },
                        label = { Text("I Need to Collect") },
                        leadingIcon = { Icon(Icons.Default.ArrowDownward, null) },
                    )
                }
                OutlinedTextField(
                    person,
                    { person = it; validation = null },
                    label = { Text(if (direction == MoneyNoteDirection.I_NEED_TO_PAY) "Person / Lender *" else "Person / Borrower *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(principal, { principal = it.filter { ch -> ch.isDigit() || ch == '.' }; validation = null }, label = { Text("Principal Amount (₹) *") }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(rate, { rate = it.filter { ch -> ch.isDigit() || ch == '.' }; validation = null }, label = { Text("Interest Rate (% per year)") }, placeholder = { Text("0 for no interest") }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Text("Interest accrues daily using the annual rate and remaining principal.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MoneyNoteDateField("Start date", date) { date = it }
                OutlinedTextField(description, { description = it }, label = { Text("Description (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Text("Loan Type", fontWeight = FontWeight.Bold)
                MoneyNoteLoanType.entries.chunked(2).forEach { types ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        types.forEach { type ->
                            Card(
                                modifier = Modifier.weight(1f).clickable { loanType = type },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (loanType == type) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                                ),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(moneyNoteTypeIcon(type), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                    Column(Modifier.weight(1f).padding(start = 7.dp)) {
                                        Text(type.name.replace('_', ' '), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                        if (loanType == type) Text("Selected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
                validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = runCatching { BigDecimal(principal).movePointRight(2).longValueExact() }.getOrNull()
                val startDate = runCatching { LocalDate.parse(date) }.getOrNull()
                val basisPoints = runCatching { BigDecimal(rate.ifBlank { "0" }).movePointRight(2).intValueExact() }.getOrNull()
                when {
                    person.isBlank() -> validation = "Enter the person's name."
                    amount == null || amount <= 0L -> validation = "Enter a valid principal amount greater than zero."
                    startDate == null -> validation = "Enter a valid start date."
                    startDate.isAfter(LocalDate.now()) -> validation = "Start date cannot be in the future."
                    basisPoints == null || basisPoints !in 0..100_000 -> validation = "Enter an annual interest rate from 0% to 1,000%."
                    else -> {
                        val note = MoneyNote(
                            id = initial?.id ?: java.util.UUID.randomUUID().toString(),
                            direction = direction,
                            personName = person.trim(),
                            principalPaise = amount,
                            startDate = startDate,
                            description = description.trim(),
                            interestRateBasisPoints = basisPoints,
                            loanType = loanType,
                            payments = initial?.payments.orEmpty(),
                        )
                        onSave(note)
                    }
                }
            }) { Text(if (initial == null) "Save Money Note" else "Save Changes") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PaymentEditorDialog(
    note: MoneyNote,
    onDismiss: () -> Unit,
    onSave: (MoneyNotePayment) -> Unit,
) {
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var remarks by remember { mutableStateOf("") }
    var allocation by remember { mutableStateOf(MoneyNotePaymentAllocation.BOTH) }
    var validation by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Payment") },
        text = {
            Column(
                Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val balance = note.balance(LocalDate.now())
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(note.personName + " · " + note.loanType.name.replace('_', ' '), fontWeight = FontWeight.Bold)
                        Text("Total Due: " + formatMoney(balance.totalPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text("Principal: " + formatMoney(balance.principalPaise) + " · Interest: " + formatMoney(balance.unpaidInterestPaise), style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(amount, { amount = it.filter { ch -> ch.isDigit() || ch == '.' }; validation = null }, label = { Text("Amount (₹) *") }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                MoneyNoteDateField("Payment date", date) { date = it }
                OutlinedTextField(remarks, { remarks = it }, label = { Text("Remarks (optional)") }, modifier = Modifier.fillMaxWidth())
                if (note.interestRateBasisPoints > 0) {
                    Text("Payment Type", fontWeight = FontWeight.Bold)
                    MoneyNotePaymentAllocation.entries.forEach { type ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { allocation = type }) {
                            RadioButton(
                                selected = allocation == type,
                                onClick = { allocation = type },
                            )
                            Column {
                                Text(
                                    when (type) {
                                        MoneyNotePaymentAllocation.INTEREST_ONLY -> "Interest Only"
                                        MoneyNotePaymentAllocation.PRINCIPAL_ONLY -> "Principal Only"
                                        MoneyNotePaymentAllocation.BOTH -> "Both (Interest First)"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (allocation == type) FontWeight.Bold else FontWeight.Normal,
                                )
                                if (type == MoneyNotePaymentAllocation.BOTH) {
                                    Text("Pays accrued interest first, then reduces principal.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                runCatching {
                    MoneyNotePayment(
                        amountPaise = BigDecimal(amount).movePointRight(2).longValueExact(),
                        date = LocalDate.parse(date),
                        note = remarks.trim(),
                        allocation = allocation,
                    )
                }.onSuccess(onSave).onFailure { validation = it.message ?: "Check the entered values" }
            }) { Text("Save payment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun formatMoney(paise: Long): String =
    NumberFormat.getCurrencyInstance(Locale("en", "IN")).format(paise / 100.0)
