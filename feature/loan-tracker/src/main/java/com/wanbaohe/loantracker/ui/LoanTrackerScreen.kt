package com.wanbaohe.loantracker.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.wanbaohe.loantracker.data.LoanTrackerRepository
import com.wanbaohe.loantracker.domain.*
import com.wanbaohe.loantracker.documents.LoanDocumentImporter
import com.wanbaohe.loantracker.documents.LoanMoney
import com.wanbaohe.loantracker.reminders.LoanEmiReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val loanNavy = Color(0xFF0E1C36)
private val loanSlate = Color(0xFF7A869A)
private val loanForest = Color(0xFF006644)
private val loanGreen = Color(0xFF00A86B)
private val loanOrange = Color(0xFFFF7A00)
private val loanRed = Color(0xFFDC2626)
private val loanMint = Color(0xFFE3F9ED)
private val loanAmber = Color(0xFFFFF3E5)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanTrackerScreen(
    repository: LoanTrackerRepository,
    documentImporter: LoanDocumentImporter,
    onBack: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var loans by remember { mutableStateOf<List<LoanTrackerLoan>>(emptyList()) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LoanTrackerLoan?>(null) }
    var deleteTarget by remember { mutableStateOf<LoanTrackerLoan?>(null) }
    var actionTarget by remember { mutableStateOf<Pair<LoanTrackerLoan, LoanTrackerInstallment>?>(null) }
    var paymentTarget by remember { mutableStateOf<Pair<LoanTrackerLoan, LoanTrackerInstallment>?>(null) }
    var importTargetLoan by remember { mutableStateOf<LoanTrackerLoan?>(null) }
    var bankPdfMessage by remember { mutableStateOf("") }
    var overflowMenu by remember { mutableStateOf(false) }
    var backupMode by remember { mutableStateOf<String?>(null) }
    var backupPassphrase by remember { mutableStateOf("") }
    var backupDialogError by remember { mutableStateOf<String?>(null) }
    var pendingBackupBytes by remember { mutableStateOf<ByteArray?>(null) }
    var confirmBackupImport by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf("") }
    var remindersEnabled by remember { mutableStateOf(LoanEmiReminderScheduler.isEnabled(context)) }
    var error by remember { mutableStateOf<String?>(null) }

    val reminderPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            remindersEnabled = true
            LoanEmiReminderScheduler.setEnabled(context, true, loans)
        } else {
            remindersEnabled = false
            LoanEmiReminderScheduler.setEnabled(context, false, loans)
        }
    }

    fun reload() {
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { repository.getAll() } }
                .onSuccess {
                    loans = it
                    LoanEmiReminderScheduler.sync(context, it)
                }
                .onFailure { error = it.message ?: "Unable to read encrypted Loan Tracker data" }
        }
    }
    fun mutate(block: suspend () -> Unit, after: () -> Unit = {}) {
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { block() } }
                .onSuccess { error = null; after(); reload() }
                .onFailure { error = it.message ?: "Loan Tracker operation failed" }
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
                    backupStatus = "Encrypted Loan Tracker backup exported successfully."
                }.onFailure { error = it.message ?: "Unable to write the encrypted backup." }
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
                }.onFailure { error = it.message ?: "Unable to read the encrypted backup." }
            }
        } else {
            backupPassphrase = ""
        }
    }

    val bankPdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = importTargetLoan
        if (uri != null && target != null) {
            bankPdfMessage = "Reading and validating lender PDF…"
            scope.launch {
                runCatching {
                    val result = documentImporter.read(uri)
                    require(result.installments.isNotEmpty()) { "The PDF did not contain a dated repayment schedule." }
                    val extracted = result.extraction
                    val today = LocalDate.now()
                    val confirmedPaidCount = target.paymentsMade.coerceIn(0, result.installments.size)
                    val importedRows = result.installments.mapIndexed { index, row ->
                        val explicitlyPaid = index < confirmedPaidCount
                        val isPastDue = !explicitlyPaid && LocalDate.parse(row.date).isBefore(today)
                        LoanTrackerInstallment(
                            installmentNumber = row.installmentNumber,
                            dueDate = LocalDate.parse(row.date),
                            amountPaise = row.amount,
                            principalPaise = row.principal,
                            interestPaise = row.interest,
                            openingPrincipalPaise = row.openingBalance,
                            closingPrincipalPaise = row.closingBalance,
                            source = LoanScheduleSource.LENDER_DOCUMENT,
                            status = when {
                                explicitlyPaid -> LoanInstallmentStatus.PAID
                                isPastDue -> LoanInstallmentStatus.OVERDUE
                                else -> LoanInstallmentStatus.UPCOMING
                            },
                            statusManuallySet = explicitlyPaid,
                            paidAmountPaise = if (explicitlyPaid) row.amount else 0L,
                            annualRateBasisPoints = row.annualRatePercent?.let { (it * 100.0).toInt() },
                        )
                    }
                    // A past due date is not proof that the borrower paid that installment.
                    // Preserve the user's current balance and payment count; never invent payments from dates.
                    val derivedBalance = target.outstandingPrincipalPaise
                    val principalValue = extracted.principal ?: target.originalPrincipalPaise
                    require(derivedBalance <= principalValue) { "Imported schedule outstanding principal exceeds the original principal." }
                    val nextDue = importedRows.firstOrNull { it.status != LoanInstallmentStatus.PAID }?.dueDate ?: importedRows.last().dueDate
                    val updated = target.copy(
                        outstandingPrincipalPaise = derivedBalance,
                        originalPrincipalPaise = principalValue,
                        monthlyEmiPaise = extracted.emi ?: target.monthlyEmiPaise,
                        annualInterestRateBasisPoints = extracted.annualInterestRate?.let { (it * 100.0).toInt() } ?: target.annualInterestRateBasisPoints,
                        totalPayments = extracted.tenureMonths?.takeIf { it > 0 } ?: importedRows.size,
                        paymentsMade = target.paymentsMade,
                        nextDueDate = nextDue,
                        installments = importedRows,
                        documentAprPercent = extracted.apr ?: target.documentAprPercent,
                        documentProcessingFeePaise = extracted.processingFee ?: target.documentProcessingFeePaise,
                        documentTotalInterestPaise = extracted.totalInterest ?: target.documentTotalInterestPaise,
                        documentDeclaredTotalRepaymentPaise = extracted.declaredTotalRepayment ?: target.documentDeclaredTotalRepaymentPaise,
                        documentNetDisbursedPaise = extracted.netDisbursedAmount ?: target.documentNetDisbursedPaise,
                        documentLoanId = extracted.loanNumber ?: target.documentLoanId,
                        documentPrepaymentCharge = extracted.prepaymentCharge ?: target.documentPrepaymentCharge,
                        documentForeclosureCharge = extracted.foreclosureCharge ?: target.documentForeclosureCharge,
                        documentBounceCharge = extracted.bounceCharge ?: target.documentBounceCharge,
                        documentIllustrative = extracted.illustrativeSchedule,
                        documentWarnings = result.warnings,
                    )
                    withContext(Dispatchers.IO) { repository.upsert(updated) }
                    result
                }.onSuccess { result ->
                    bankPdfMessage = "Imported and validated " + result.installments.size + " lender schedule rows from a " + result.pageCount + "-page PDF." + if (result.usedOnDeviceOcr) " OneBox on-device OCR was used." else ""
                    importTargetLoan = null
                    reload()
                }.onFailure { bankPdfMessage = it.message ?: "Unable to import lender schedule." }
            }
        }
    }

    LaunchedEffect(repository) { reload() }
    val selected = loans.firstOrNull { it.id == selectedId }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(selected?.lender ?: "Loan Tracker") },
            navigationIcon = {
                if (selected != null) IconButton(onClick = { selectedId = null }) { Icon(Icons.Default.ArrowBack, "Back to loans") }
                else if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            },
            actions = {
                if (selected == null) IconButton(onClick = { creating = true }) { Icon(Icons.Default.Add, "Add Loan") }
                else IconButton(onClick = { editing = selected }) { Icon(Icons.Default.Edit, "Edit loan") }
                Box {
                    IconButton(onClick = { overflowMenu = true }) { Icon(Icons.Default.MoreVert, "More options") }
                    DropdownMenu(expanded = overflowMenu, onDismissRequest = { overflowMenu = false }) {
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = remindersEnabled, onCheckedChange = { enabled ->
                                        if (enabled && Build.VERSION.SDK_INT >= 33 &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            reminderPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            remindersEnabled = enabled
                                            LoanEmiReminderScheduler.setEnabled(context, enabled, loans)
                                        }
                                    })
                                    Text("EMI reminders")
                                }
                            },
                            onClick = {
                                val enabled = !remindersEnabled
                                if (enabled && Build.VERSION.SDK_INT >= 33 &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    reminderPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    remindersEnabled = enabled
                                    LoanEmiReminderScheduler.setEnabled(context, enabled, loans)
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
            },
        )
    }) { padding ->
        if (selected == null) {
            LoanListContent(
                loans = loans,
                modifier = Modifier.fillMaxSize().padding(padding),
                onAdd = { creating = true },
                onSelect = { selectedId = it.id },
                onEdit = { editing = it },
                onDelete = { deleteTarget = it },
            )
        } else {
            LoanDetailsContent(
                loan = selected,
                modifier = Modifier.fillMaxSize().padding(padding),
                onInstallment = { actionTarget = selected to it },
                onImportSchedule = {
                    importTargetLoan = selected
                    bankPdfPicker.launch(arrayOf("application/pdf"))
                },
                pdfMessage = bankPdfMessage,
            )
        }
    }

    if (creating || editing != null) {
        LoanEditorDialog(editing, documentImporter, onDismiss = { creating = false; editing = null }) { loan ->
            mutate({ repository.upsert(loan) }) {
                creating = false
                editing = null
                selectedId = loan.id
            }
        }
    }
    deleteTarget?.let { loan ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete loan?") },
            text = { Text("Delete " + loan.lender + " and its saved installment and payment history? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    mutate({ repository.delete(loan.id) }) {
                        LoanEmiReminderScheduler.cancel(context, loan.id)
                        deleteTarget = null
                        selectedId = null
                    }
                }) { Text("Delete", color = loanRed) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }
    actionTarget?.let { (loan, row) ->
        InstallmentActionsDialog(
            row = row,
            onDismiss = { actionTarget = null },
            onPaid = { actionTarget = null; paymentTarget = loan to row },
            onStatus = { status ->
                mutate({ repository.updateInstallment(loan.id, row.installmentNumber, status) }) { actionTarget = null }
            },
            onReschedule = { date ->
                mutate({ repository.updateInstallment(loan.id, row.installmentNumber, rescheduledDate = date) }) { actionTarget = null }
            },
            onAmount = { amount ->
                mutate({ repository.updateInstallment(loan.id, row.installmentNumber, amountOverridePaise = amount) }) { actionTarget = null }
            },
        )
    }
    paymentTarget?.let { (loan, row) ->
        LoanPaymentDialog(loan, row, onDismiss = { paymentTarget = null }) { amount, date, note ->
            mutate({ repository.recordPayment(loan.id, row.installmentNumber, amount, date, note) }) { paymentTarget = null }
        }
    }
    backupMode?.let { mode ->
        AlertDialog(
            onDismissRequest = { backupMode = null; backupPassphrase = ""; backupDialogError = null },
            title = { Text(if (mode == "export") "Export encrypted backup" else "Import encrypted backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (mode == "export") "Choose a strong passphrase with at least 12 characters. You will need this exact passphrase to restore the backup on another device."
                        else "Enter the passphrase used when this backup was exported. Import replaces all current Loan Tracker records.",
                        color = loanSlate,
                        fontSize = 12.sp,
                    )
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it; backupDialogError = null },
                        label = { Text("Backup passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    backupDialogError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.sp) }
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
                                    backupDialogError = null
                                    createBackupPicker.launch("OneBox_Loan_Tracker_Backup.oblt")
                                }
                                .onFailure { error = it.message ?: "Unable to encrypt Loan Tracker backup."; backupPassphrase = "" }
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
            title = { Text("Replace Loan Tracker data?") },
            text = { Text("The encrypted backup replaces every current loan, installment and payment record. This cannot be undone. Export a backup of current data first if you may need it.") },
            confirmButton = {
                TextButton(onClick = {
                    val bytes = pendingBackupBytes
                    val secret = backupPassphrase.toCharArray()
                    if (bytes != null) {
                        scope.launch {
                            runCatching { withContext(Dispatchers.IO) { repository.importEncryptedBackup(bytes, secret) } }
                                .onSuccess {
                                    backupStatus = "Loan Tracker backup restored successfully."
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
                                    backupDialogError = it.message ?: "Unable to restore encrypted backup."
                                }
                            secret.fill(Char.MIN_VALUE)
                        }
                    }
                }) { Text("Replace data", color = loanRed) }
            },
            dismissButton = {
                TextButton(onClick = { confirmBackupImport = false; pendingBackupBytes = null; backupPassphrase = "" }) { Text("Cancel") }
            },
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
        AlertDialog(onDismissRequest = { error = null }, title = { Text("Loan Tracker") }, text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } })
    }
}

@Composable
private fun LoanListContent(
    loans: List<LoanTrackerLoan>,
    modifier: Modifier,
    onAdd: () -> Unit,
    onSelect: (LoanTrackerLoan) -> Unit,
    onEdit: (LoanTrackerLoan) -> Unit,
    onDelete: (LoanTrackerLoan) -> Unit,
) {
    LazyColumn(
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Your loans, clearly under control", color = loanSlate, fontSize = 12.sp)
                }
                Button(onClick = onAdd, colors = ButtonDefaults.buttonColors(containerColor = loanForest),
                    shape = RoundedCornerShape(24.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Add Loan", fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("TOTAL OUTSTANDING", color = loanSlate, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(formatMoney(loans.sumOf { it.outstandingPrincipalPaise }), color = loanNavy, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                        Text(loans.size.toString() + " loans tracked", color = loanSlate, fontSize = 11.sp)
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("MONTHLY COMMITMENT", color = loanSlate, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(formatMoney(loans.sumOf { it.monthlyEmiPaise }), color = loanForest, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (loans.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Box(Modifier.size(58.dp).clip(CircleShape).background(loanMint), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AccountBalance, null, tint = loanForest, modifier = Modifier.size(28.dp))
                        }
                        Text("No loans added yet", color = loanNavy, fontWeight = FontWeight.Bold)
                        Text("Add your first loan to track its EMI, repayment progress and outstanding balance.", color = loanSlate, fontSize = 12.sp, textAlign = TextAlign.Center)
                        Button(onClick = onAdd, colors = ButtonDefaults.buttonColors(containerColor = loanForest)) { Text("Add Loan") }
                    }
                }
            }
        } else {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Your loans", fontSize = 18.sp, color = loanNavy, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text(loans.size.toString() + " total", fontSize = 11.sp, color = loanSlate)
                }
            }
            items(loans, key = { it.id }) { loan ->
                LoanCard(loan, onSelect = { onSelect(loan) }, onEdit = { onEdit(loan) }, onDelete = { onDelete(loan) })
            }
            item { Text("Tap a card to view details. Use the three-dot menu for loan actions. Progress is estimated from saved balances.", color = loanSlate, fontSize = 10.sp) }
        }
    }
}

@Composable
private fun LoanCard(loan: LoanTrackerLoan, onSelect: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    var menu by remember(loan.id) { mutableStateOf(false) }
    val today = LocalDate.now()
    val nextInstallment = loan.schedule().firstOrNull { it.status != LoanInstallmentStatus.PAID }
    val due = nextInstallment?.effectiveDate
    val partiallyPaid = nextInstallment?.status == LoanInstallmentStatus.PARTIALLY_PAID
    val overdue = nextInstallment?.let {
        if (it.statusManuallySet) it.status == LoanInstallmentStatus.OVERDUE else it.effectiveDate.isBefore(today)
    } == true
    val upcoming = nextInstallment?.let {
        if (it.statusManuallySet) it.status == LoanInstallmentStatus.UPCOMING
        else !it.effectiveDate.isBefore(today) && java.time.temporal.ChronoUnit.DAYS.between(today, it.effectiveDate) <= 7
    } == true
    val statusColor = if (partiallyPaid) Color(0xFF7C3AED) else if (overdue) loanRed else if (upcoming) loanOrange else loanGreen
    val statusTint = if (partiallyPaid) Color(0xFFF3E8FF) else if (overdue) Color(0xFFFEE2E2) else if (upcoming) loanAmber else loanMint
    val statusText = if (partiallyPaid) "Partially Paid" else if (overdue) "Overdue" else if (upcoming) "Upcoming" else "On Track"
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(loanMint), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.AccountBalance, null, tint = loanForest, modifier = Modifier.size(23.dp))
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(loan.lender, color = loanNavy, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                    Text(formatMoney(loan.originalPrincipalPaise) + " · " +
                        if (loan.annualInterestRateBasisPoints > 0) (loan.annualInterestRateBasisPoints / 100.0).toString() + "%" else "Rate not set",
                        color = loanSlate, fontSize = 11.sp, maxLines = 1)
                }
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.MoreVert, "Loan actions", tint = loanSlate) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Edit loan") }, onClick = { menu = false; onEdit() }, leadingIcon = { Icon(Icons.Default.Edit, null) })
                        DropdownMenuItem(text = { Text("Delete loan") }, onClick = { menu = false; onDelete() }, leadingIcon = { Icon(Icons.Default.Delete, null) })
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(formatMoney(loan.monthlyEmiPaise), color = loanNavy, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("/month", color = loanSlate, fontSize = 11.sp)
                }
                Surface(color = statusTint, shape = RoundedCornerShape(50)) {
                    Text(statusText, Modifier.padding(horizontal = 10.dp, vertical = 7.dp), color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            LinearProgressIndicator(progress = { loan.progress }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                color = Color(0xFF00C853), trackColor = Color(0xFFE2E8F0))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text((loan.progress * 100).toInt().toString() + "% paid", color = loanForest, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(formatMoney(loan.outstandingPrincipalPaise) + " left", color = loanNavy, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Divider(color = Color(0xFFE9EEF5))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CalendarMonth, null, tint = loanForest, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Next due · " + (due?.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)) ?: "No unpaid EMI"),
                    color = loanSlate, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Text("View details", color = loanForest, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Default.ChevronRight, null, tint = loanForest, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun LoanDetailsContent(
    loan: LoanTrackerLoan,
    modifier: Modifier,
    onInstallment: (LoanTrackerInstallment) -> Unit,
    onImportSchedule: () -> Unit,
    pdfMessage: String,
) {
    var section by remember(loan.id) { mutableIntStateOf(0) }
    var bankAmount by remember(loan.id) { mutableStateOf("") }
    var bankDate by remember(loan.id) { mutableStateOf("") }
    var compare by remember(loan.id) { mutableStateOf(false) }
    var selectedScheduleYear by remember(loan.id) { mutableIntStateOf(LocalDate.now().year) }
    val schedule = loan.schedule()
    val scheduleYears = schedule.map { it.effectiveDate.year }.distinct().sorted()
    if (scheduleYears.isNotEmpty() && selectedScheduleYear !in scheduleYears) selectedScheduleYear = scheduleYears.first()
    val pending = LoanTrackerMath.calculatePendingTotal(schedule)
    val interest = LoanTrackerMath.calculateEstimatedRemainingInterest(loan)
    val today = LocalDate.now()
    val nextDue = schedule.firstOrNull { it.status != LoanInstallmentStatus.PAID }?.effectiveDate
    LazyColumn(modifier = modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 14.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Loan Details & EMI Schedule", color = loanNavy, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    if (loan.borrowerName.isNotBlank()) Text("Borrower: " + loan.borrowerName, color = loanSlate, fontSize = 12.sp)
                    if (loan.agreementNumber.isNotBlank() || loan.loanNumber.isNotBlank()) {
                        Text("Agreement / Loan No.: " + listOf(loan.agreementNumber, loan.loanNumber).filter { it.isNotBlank() }.joinToString(" · "), color = loanSlate, fontSize = 12.sp)
                    }
                    Text(loan.lender, color = loanSlate, fontSize = 12.sp)
                    Divider()
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DetailMetric("MONTHLY EMI", formatMoney(loan.monthlyEmiPaise), Modifier.weight(1f))
                        DetailMetric("TOTAL INTEREST*", formatMoney(interest), Modifier.weight(1f))
                        DetailMetric("TOTAL PENDING EMI", formatMoney(pending), Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = loanForest), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("OUTSTANDING BALANCE", color = Color.White.copy(alpha = .78f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(formatMoney(loan.outstandingPrincipalPaise), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text((loan.progress * 100).toInt().toString() + "% repaid · " + loan.paymentsMade + " EMI(s) paid", color = Color.White.copy(alpha = .85f), fontSize = 11.sp)
                    Text("Next due · " + (nextDue?.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)) ?: "No unpaid EMI"), color = Color.White.copy(alpha = .85f), fontSize = 11.sp)
                }
            }
        }
        item {
            TabRow(selectedTabIndex = section) {
                listOf("Overview", "Schedule", "Bank Verify").forEachIndexed { index, label ->
                    Tab(selected = section == index, onClick = { section = index }, text = { Text(label, fontSize = 11.sp) })
                }
            }
        }
        if (section == 0) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("Loan overview", color = loanNavy, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        OverviewRow("Original principal", formatMoney(loan.originalPrincipalPaise))
                        OverviewRow("Outstanding principal", formatMoney(loan.outstandingPrincipalPaise))
                        OverviewRow("Annual interest rate", if (loan.annualInterestRateBasisPoints == 0) "Not set" else (loan.annualInterestRateBasisPoints / 100.0).toString() + "%")
                        OverviewRow("First EMI / loan start date", loan.startDate.toString())
                        OverviewRow("First / next EMI date", loan.nextDueDate.toString())
                        OverviewRow("Tenure", if (loan.totalPayments > 0) loan.totalPayments.toString() + " months" else "Not set")
                        OverviewRow("EMIs paid", loan.paymentsMade.toString())
                        OverviewRow("EMIs remaining", if (loan.totalPayments > 0) (loan.totalPayments - loan.paymentsMade).coerceAtLeast(0).toString() else "Not set")
                        OverviewRow("Estimated remaining interest", formatMoney(interest))
                        OverviewRow("Estimated remaining EMI total", formatMoney(pending))
                        loan.statementOutstandingPaise?.let { OverviewRow("Statement outstanding principal", formatMoney(it)) }
                        loan.statementDate?.let { OverviewRow("Statement date", it.toString()) }
                        loan.documentAprPercent?.let { OverviewRow("Document APR", it.toString() + "%") }
                        loan.documentProcessingFeePaise?.let { OverviewRow("Processing fee", formatMoney(it)) }
                        loan.documentTotalInterestPaise?.let { OverviewRow("Stated total interest", formatMoney(it)) }
                        loan.documentDeclaredTotalRepaymentPaise?.let { OverviewRow("Declared total repayment", formatMoney(it)) }
                        loan.documentNetDisbursedPaise?.let { OverviewRow("Net disbursed amount", formatMoney(it)) }
                        loan.documentLoanId?.let { OverviewRow("Document loan ID", it) }
                        loan.documentPrepaymentCharge?.let { OverviewRow("Prepayment charges", it) }
                        loan.documentForeclosureCharge?.let { OverviewRow("Foreclosure charges", it) }
                        loan.documentBounceCharge?.let { OverviewRow("Bounce charges", it) }
                        if (loan.documentIllustrative) Text("Illustrative schedule only — confirm the final schedule with the lender.", color = loanOrange, fontSize = 10.sp)
                        loan.documentWarnings.forEach { Text("• " + it, color = Color(0xFF9A5B00), fontSize = 10.sp) }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Payment history", color = loanNavy, fontWeight = FontWeight.Bold)
                        if (loan.payments.isEmpty()) Text("No payments recorded yet", color = loanSlate, fontSize = 12.sp)
                        loan.payments.sortedByDescending { it.date }.forEach { payment ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(payment.date.toString(), color = loanNavy, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text("Principal " + formatMoney(payment.principalReductionPaise) + " · Interest " + formatMoney(payment.interestPortionPaise), color = loanSlate, fontSize = 10.sp)
                                    if (payment.note.isNotBlank()) Text(payment.note, color = loanSlate, fontSize = 10.sp)
                                }
                                Text(formatMoney(payment.amountPaise), color = loanForest, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
        if (section == 1) {
            item {
                Text("EMI Schedule", color = loanNavy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(if (schedule.any { it.source == LoanScheduleSource.LENDER_DOCUMENT }) "Exact values copied from the lender PDF. Verify the document with your lender." else "Estimated from outstanding principal, EMI and annual interest rate. Verify against your lender schedule.", color = loanSlate, fontSize = 11.sp)
            }
            if (schedule.isEmpty()) {
                item { Text("No schedule available. Check the outstanding balance, monthly EMI, interest rate and tenure.", color = loanSlate, fontSize = 12.sp) }
            } else {
                if (scheduleYears.size > 1) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            scheduleYears.forEach { year ->
                                val selectedYear = selectedScheduleYear == year
                                Surface(
                                    onClick = { selectedScheduleYear = year },
                                    color = if (selectedYear) loanForest else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text(
                                        year.toString(),
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                                        color = if (selectedYear) Color.White else loanNavy,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                    )
                                }
                            }
                        }
                    }
                }
                items(schedule.filter { it.effectiveDate.year == selectedScheduleYear }, key = { it.installmentNumber }) { row ->
                    InstallmentRow(row, today) { onInstallment(row) }
                }
            }
            if (loan.monthlyEmiPaise > 0L && loan.monthlyEmiPaise <= loan.monthlyInterestPaise && loan.outstandingPrincipalPaise > 0L) {
                item { Text("EMI may not cover interest. The balance may not reduce unless the EMI or rate changes.", color = loanRed, fontSize = 11.sp) }
            }
        }
        if (section == 2) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Compare a bank-statement installment", color = loanNavy, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Upload your lender EMI schedule PDF or enter the amount and date shown on the bank statement. This is not a bank connection or document authentication.", color = loanSlate, fontSize = 11.sp)
                        OutlinedButton(onClick = onImportSchedule, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Upload EMI Schedule PDF")
                        }
                        if (pdfMessage.isNotBlank()) Text(pdfMessage, color = loanForest, fontSize = 11.sp)
                        OutlinedTextField(bankAmount, { bankAmount = it; compare = false }, label = { Text("Bank EMI amount (₹)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        LoanDateField("Bank EMI date", bankDate) { bankDate = it; compare = false }
                        Button(onClick = { compare = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = loanForest)) { Text("Compare installment") }
                        if (compare) {
                            val amount = parsePaise(bankAmount)
                            val date = runCatching { LocalDate.parse(bankDate.trim()) }.getOrNull()
                            val expected = schedule.firstOrNull { it.status != LoanInstallmentStatus.PAID }?.remainingAmountPaise
                            val valid = amount != null && date != null
                            val amountMatches = amount != null && expected != null && amount == expected
                            val dateMatches = date != null && nextDue != null && date == nextDue
                            Text(
                                if (!valid) "Unable to compare: enter a valid amount and date."
                                else if (amountMatches && dateMatches) "Amount and date match the current Loan Tracker schedule."
                                else "Difference found: " + listOfNotNull(if (!amountMatches) "amount differs" else null, if (!dateMatches) "date differs" else null).joinToString("; ") + ".",
                                color = if (valid && amountMatches && dateMatches) loanForest else loanOrange,
                                fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstallmentRow(row: LoanTrackerInstallment, today: LocalDate, onClick: () -> Unit) {
    val status = when {
        row.status == LoanInstallmentStatus.PAID -> LoanInstallmentStatus.PAID
        row.status == LoanInstallmentStatus.PARTIALLY_PAID -> LoanInstallmentStatus.PARTIALLY_PAID
        row.statusManuallySet -> row.status
        row.effectiveDate.isBefore(today) -> LoanInstallmentStatus.OVERDUE
        else -> LoanInstallmentStatus.UPCOMING
    }
    val color = when (status) {
        LoanInstallmentStatus.PAID -> loanForest
        LoanInstallmentStatus.PARTIALLY_PAID -> Color(0xFF7C3AED)
        LoanInstallmentStatus.OVERDUE -> loanRed
        LoanInstallmentStatus.UPCOMING -> loanOrange
    }
    val tint = when (status) {
        LoanInstallmentStatus.PAID -> loanMint
        LoanInstallmentStatus.PARTIALLY_PAID -> Color(0xFFF3E8FF)
        LoanInstallmentStatus.OVERDUE -> Color(0xFFFFE4E6)
        LoanInstallmentStatus.UPCOMING -> loanAmber
    }
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(15.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1.05f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(row.effectiveDate.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)), color = loanNavy, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                Text("Principal " + formatMoney(row.principalPaise) + " · Interest " + formatMoney(row.interestPaise), color = loanSlate, fontSize = 9.sp)
                if (row.source == LoanScheduleSource.LENDER_DOCUMENT) {
                    val balances = listOfNotNull(
                        row.openingPrincipalPaise?.let { "Opening " + formatMoney(it) },
                        row.closingPrincipalPaise?.let { "Closing " + formatMoney(it) },
                    )
                    if (balances.isNotEmpty()) Text(balances.joinToString(" · "), color = loanSlate, fontSize = 8.sp)
                    row.annualRateBasisPoints?.let { Text("Rate " + (it / 100.0).toString() + "%", color = loanSlate, fontSize = 8.sp) }
                }
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(formatMoney(row.remainingAmountPaise), color = loanNavy, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("EMI " + row.installmentNumber, color = loanSlate, fontSize = 9.sp)
            }
            Box(Modifier.weight(.85f), contentAlignment = Alignment.CenterEnd) {
                Surface(color = tint, shape = RoundedCornerShape(50)) {
                    Text(status.name.lowercase().replaceFirstChar { it.uppercase() }, Modifier.padding(horizontal = 8.dp, vertical = 6.dp), color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun LoanEditorDialog(
    initial: LoanTrackerLoan?,
    documentImporter: LoanDocumentImporter,
    onDismiss: () -> Unit,
    onSave: (LoanTrackerLoan) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lender by remember(initial) { mutableStateOf(initial?.lender.orEmpty()) }
    var borrower by remember(initial) { mutableStateOf(initial?.borrowerName.orEmpty()) }
    var agreement by remember(initial) { mutableStateOf(initial?.agreementNumber.orEmpty()) }
    var loanNumber by remember(initial) { mutableStateOf(initial?.loanNumber.orEmpty()) }
    var principal by remember(initial) { mutableStateOf(initial?.originalPrincipalPaise?.let(::formatInput) ?: "") }
    var importedPrincipal by remember(initial) { mutableStateOf("") }
    var outstanding by remember(initial) { mutableStateOf(initial?.outstandingPrincipalPaise?.let(::formatInput) ?: "") }
    var statementOutstanding by remember(initial) { mutableStateOf(initial?.statementOutstandingPaise?.let(::formatInput) ?: "") }
    var statementDate by remember(initial) { mutableStateOf(initial?.statementDate?.toString().orEmpty()) }
    var emi by remember(initial) { mutableStateOf(initial?.monthlyEmiPaise?.let(::formatInput) ?: "") }
    var rate by remember(initial) { mutableStateOf(initial?.annualInterestRateBasisPoints?.let { (it / 100.0).toString() } ?: "") }
    var tenure by remember(initial) { mutableStateOf(initial?.totalPayments?.takeIf { it > 0 }?.toString().orEmpty()) }
    var paid by remember(initial) { mutableStateOf(initial?.paymentsMade?.toString() ?: "0") }
    var firstDue by remember(initial) { mutableStateOf(initial?.nextDueDate?.toString() ?: LocalDate.now().plusMonths(1).toString()) }
    var startDate by remember(initial) { mutableStateOf(initial?.startDate?.toString() ?: LocalDate.now().plusMonths(1).toString()) }
    var remindersEnabled by remember(initial) { mutableStateOf(initial?.remindersEnabled ?: true) }
    var importedRows by remember(initial) { mutableStateOf(initial?.installments.orEmpty()) }
    var importedWarnings by remember(initial) { mutableStateOf(initial?.documentWarnings.orEmpty()) }
    var importedApr by remember(initial) { mutableStateOf(initial?.documentAprPercent) }
    var importedProcessingFee by remember(initial) { mutableStateOf(initial?.documentProcessingFeePaise) }
    var importedTotalInterest by remember(initial) { mutableStateOf(initial?.documentTotalInterestPaise) }
    var importedDeclaredTotal by remember(initial) { mutableStateOf(initial?.documentDeclaredTotalRepaymentPaise) }
    var importedNetDisbursed by remember(initial) { mutableStateOf(initial?.documentNetDisbursedPaise) }
    var importedDocumentLoanId by remember(initial) { mutableStateOf(initial?.documentLoanId) }
    var importedRepaymentEndDate by remember(initial) { mutableStateOf(initial?.documentRepaymentEndDate) }
    var importedPrepaymentCharge by remember(initial) { mutableStateOf(initial?.documentPrepaymentCharge) }
    var importedForeclosureCharge by remember(initial) { mutableStateOf(initial?.documentForeclosureCharge) }
    var importedBounceCharge by remember(initial) { mutableStateOf(initial?.documentBounceCharge) }
    var importedIllustrative by remember(initial) { mutableStateOf(initial?.documentIllustrative ?: false) }
    var warningsAcknowledged by remember(initial) { mutableStateOf(initial?.documentWarnings.isNullOrEmpty()) }
    var pdfBusy by remember { mutableStateOf(false) }
    var pdfMessage by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val previewPrincipal = parsePaise(importedPrincipal) ?: parsePaise(principal) ?: 0L
    val previewEmi = parsePaise(emi) ?: 0L
    val previewRate = runCatching { BigDecimal(rate.ifBlank { "0" }).movePointRight(2).intValueExact() }.getOrNull() ?: 0
    val previewDueDate = runCatching { LocalDate.parse(firstDue) }.getOrNull() ?: LocalDate.now()
    val previewPaidCount = paid.toIntOrNull() ?: 0
    val previewTenure = tenure.toIntOrNull() ?: 0
    val previewBaseRows = if (importedRows.isNotEmpty()) importedRows else runCatching {
        LoanTrackerLoan(
            lender = lender.ifBlank { "Preview" },
            outstandingPrincipalPaise = previewPrincipal,
            monthlyEmiPaise = previewEmi,
            nextDueDate = previewDueDate,
            annualInterestRateBasisPoints = previewRate,
            originalPrincipalPaise = previewPrincipal,
            totalPayments = previewTenure,
            startDate = previewDueDate,
        ).schedule()
    }.getOrDefault(emptyList())
    val scheduleBasedOutstanding = if (importedRows.isNotEmpty()) {
        importedRows.firstOrNull { it.status != LoanInstallmentStatus.PAID }?.openingPrincipalPaise
            ?: importedRows.lastOrNull()?.closingPrincipalPaise
            ?: previewPrincipal
    } else {
        previewBaseRows.getOrNull(previewPaidCount)?.openingPrincipalPaise
            ?: previewBaseRows.lastOrNull()?.closingPrincipalPaise
            ?: previewPrincipal
    }
    val previewOutstanding = parsePaise(statementOutstanding) ?: parsePaise(outstanding) ?: scheduleBasedOutstanding
    val previewNextDue = importedRows.firstOrNull { it.status != LoanInstallmentStatus.PAID }?.dueDate
        ?: if (initial == null) previewDueDate.plusMonths(previewPaidCount.toLong()) else previewDueDate
    val previewStartDate = initial?.startDate ?: runCatching { LocalDate.parse(startDate) }.getOrNull() ?: previewDueDate
    val previewLoan = runCatching {
        LoanTrackerLoan(
            lender = lender.ifBlank { "Preview" },
            outstandingPrincipalPaise = previewOutstanding,
            monthlyEmiPaise = previewEmi,
            nextDueDate = previewNextDue,
            annualInterestRateBasisPoints = previewRate,
            originalPrincipalPaise = previewPrincipal,
            paymentsMade = previewPaidCount,
            totalPayments = previewTenure,
            startDate = previewStartDate,
        )
    }.getOrNull()
    val previewRows = if (importedRows.isNotEmpty()) importedRows else previewLoan?.schedule().orEmpty()
    val previewPending = LoanTrackerMath.calculatePendingTotal(previewRows)
    val previewInterest = previewRows.filter { it.status != LoanInstallmentStatus.PAID }.sumOf { it.interestPaise }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            remindersEnabled = true
        } else {
            remindersEnabled = false
            error = "Notification permission is required for EMI reminders. You can enable it in Android app settings."
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pdfBusy = true
            pdfMessage = "Reading and validating lender PDF…"
            error = null
            scope.launch {
                runCatching { documentImporter.read(uri) }
                    .onSuccess { result ->
                        val extracted = result.extraction
                        val sourcePrincipal = extracted.principal ?: extracted.scheduleRows.firstOrNull()?.openingPrincipal
                        if (extracted.lender != null) lender = extracted.lender
                        if (extracted.borrowerName != null) borrower = extracted.borrowerName
                        if (extracted.loanNumber != null) loanNumber = extracted.loanNumber
                        if (sourcePrincipal != null) {
                            principal = LoanMoney.decimalString(sourcePrincipal)
                            importedPrincipal = LoanMoney.decimalString(sourcePrincipal)
                            if (outstanding.isBlank()) {
                                val confirmedPaidCount = (paid.toIntOrNull() ?: initial?.paymentsMade ?: 0)
                                    .coerceIn(0, result.installments.size)
                                val balanceAfterConfirmedPayments =
                                    result.installments.getOrNull(confirmedPaidCount)?.openingBalance
                                        ?: result.installments.lastOrNull()?.closingBalance
                                        ?: sourcePrincipal
                                outstanding = LoanMoney.decimalString(balanceAfterConfirmedPayments)
                            }
                        }
                        if (extracted.emi != null) emi = LoanMoney.decimalString(extracted.emi)
                        if (extracted.annualInterestRate != null) rate = extracted.annualInterestRate.toString()
                        if (extracted.tenureMonths != null) tenure = extracted.tenureMonths.toString()
                        else if (result.installments.isNotEmpty()) tenure = result.installments.size.toString()
                        if (extracted.repaymentStartDate != null) startDate = extracted.repaymentStartDate
                        result.installments.firstOrNull()?.date?.let { firstDue = it }
                        if (result.installments.isNotEmpty()) {
                            val confirmedPaidCount = (paid.toIntOrNull() ?: initial?.paymentsMade ?: 0)
                                .coerceIn(0, result.installments.size)
                            importedRows = result.installments.mapIndexed { index, row ->
                                val explicitlyMarkedPaid = index < confirmedPaidCount
                                val isOverdue = !explicitlyMarkedPaid && LocalDate.parse(row.date).isBefore(LocalDate.now())
                                LoanTrackerInstallment(
                                    installmentNumber = row.installmentNumber,
                                    dueDate = LocalDate.parse(row.date),
                                    amountPaise = row.amount,
                                    principalPaise = row.principal,
                                    interestPaise = row.interest,
                                    openingPrincipalPaise = row.openingBalance,
                                    closingPrincipalPaise = row.closingBalance,
                                    source = LoanScheduleSource.LENDER_DOCUMENT,
                                    status = when {
                                        explicitlyMarkedPaid -> LoanInstallmentStatus.PAID
                                        isOverdue -> LoanInstallmentStatus.OVERDUE
                                        else -> LoanInstallmentStatus.UPCOMING
                                    },
                                    statusManuallySet = explicitlyMarkedPaid,
                                    paidAmountPaise = if (explicitlyMarkedPaid) row.amount else 0L,
                                    annualRateBasisPoints = row.annualRatePercent?.let { (it * 100.0).toInt() },
                                )
                            }
                            paid = confirmedPaidCount.toString()
                        }
                        importedWarnings = result.warnings
                        warningsAcknowledged = result.warnings.isEmpty()
                        importedApr = extracted.apr
                        importedProcessingFee = extracted.processingFee
                        importedTotalInterest = extracted.totalInterest
                        importedDeclaredTotal = extracted.declaredTotalRepayment
                        importedNetDisbursed = extracted.netDisbursedAmount
                        importedDocumentLoanId = extracted.loanNumber
                        importedRepaymentEndDate = extracted.repaymentEndDate
                        importedPrepaymentCharge = extracted.prepaymentCharge
                        importedForeclosureCharge = extracted.foreclosureCharge
                        importedBounceCharge = extracted.bounceCharge
                        importedIllustrative = extracted.illustrativeSchedule
                        pdfMessage = "Imported " + result.installments.size + " dated schedule row(s) from " + result.pageCount + "-page PDF." + (if (result.usedOnDeviceOcr) " OneBox on-device OCR was used." else "") + " Review every extracted value before saving."
                    }
                    .onFailure { pdfMessage = it.message ?: "Unable to import this PDF." }
                pdfBusy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Loan" else "Edit Loan / EMI") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(520.dp)) {
                item { Text("Set up your loan and EMI tracking", color = loanSlate, fontSize = 12.sp) }
                item {
                    OutlinedButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }, enabled = !pdfBusy, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (pdfBusy) "Reading PDF…" else "Import Loan PDF")
                    }
                    if (pdfMessage.isNotBlank()) Text(pdfMessage, color = loanForest, fontSize = 11.sp)
                    Text("Review extracted lender values. Scanned pages use OneBox on-device OCR when the local OCR model is available.", color = loanSlate, fontSize = 10.sp)
                }
                item { OutlinedTextField(lender, { lender = it; error = null }, label = { Text("Lender / Bank") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(borrower, { borrower = it }, label = { Text("Borrower name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(agreement, { agreement = it }, label = { Text("Agreement / Loan No. (primary identifier)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                
                item { OutlinedTextField(principal, { principal = it; importedPrincipal = "" }, label = { Text("Loan principal (₹)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(statementOutstanding, { statementOutstanding = it }, label = { Text("Statement outstanding principal (₹, optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                if (statementDate.isNotBlank()) item { Text("Statement date: " + statementDate, color = loanSlate, fontSize = 11.sp) }
                item { OutlinedTextField(emi, { emi = it; importedPrincipal = "" }, label = { Text("Monthly EMI (₹)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(rate, { rate = it; importedPrincipal = "" }, label = { Text("Annual interest rate (%) · optional when exact PDF rows are available") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(tenure, { tenure = it.filter(Char::isDigit); importedPrincipal = "" }, label = { Text("Total tenure (months, max 600)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item {
                    OutlinedTextField(
                        paid,
                        { value ->
                            paid = value.filter(Char::isDigit)
                            if (importedRows.isNotEmpty()) {
                                val confirmedPaidCount = (paid.toIntOrNull() ?: 0).coerceIn(0, importedRows.size)
                                importedRows = importedRows.mapIndexed { index, row ->
                                    val explicitlyPaid = index < confirmedPaidCount
                                    val overdue = !explicitlyPaid && row.effectiveDate.isBefore(LocalDate.now())
                                    row.copy(
                                        status = when {
                                            explicitlyPaid -> LoanInstallmentStatus.PAID
                                            overdue -> LoanInstallmentStatus.OVERDUE
                                            else -> LoanInstallmentStatus.UPCOMING
                                        },
                                        statusManuallySet = explicitlyPaid,
                                        paidAmountPaise = if (explicitlyPaid) row.effectiveAmountPaise else 0L,
                                    )
                                }
                                if (statementOutstanding.isBlank()) {
                                    val balance = importedRows.getOrNull(confirmedPaidCount)?.openingPrincipalPaise
                                        ?: importedRows.lastOrNull()?.closingPrincipalPaise
                                        ?: parsePaise(principal)
                                    outstanding = balance?.let(::formatInput).orEmpty()
                                }
                            }
                        },
                        label = { Text("EMIs already paid") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (importedRows.isEmpty() || importedRows.any { it.dueDate.isNullOrBlank() }) {
                    item { LoanDateField(if (initial == null) "First EMI date" else "Next EMI date", firstDue) {
                        firstDue = it
                        if (initial == null) startDate = it
                    } }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = remindersEnabled, onCheckedChange = { enabled ->
                            if (enabled && LoanEmiReminderScheduler.isEnabled(context) && Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                remindersEnabled = enabled
                            }
                        })
                        Text("Remind me about monthly EMI", color = loanNavy, fontSize = 12.sp)
                    }
                }
                if (importedApr != null || importedProcessingFee != null || importedTotalInterest != null || importedDeclaredTotal != null ||
                    importedNetDisbursed != null || importedDocumentLoanId != null || importedRepaymentEndDate != null || importedPrepaymentCharge != null ||
                    importedForeclosureCharge != null || importedBounceCharge != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Additional figures extracted from lender document", color = loanNavy, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            importedApr?.let { Text("APR: " + it + "%", color = loanNavy, fontSize = 11.sp) }
                            importedProcessingFee?.let { Text("Processing fee: " + formatMoney(it), color = loanNavy, fontSize = 11.sp) }
                            importedTotalInterest?.let { Text("Stated total interest: " + formatMoney(it), color = loanNavy, fontSize = 11.sp) }
                            importedDeclaredTotal?.let { Text("Document-declared total repayment: " + formatMoney(it), color = loanNavy, fontSize = 11.sp) }
                            importedNetDisbursed?.let { Text("Net disbursed amount: " + formatMoney(it), color = loanNavy, fontSize = 11.sp) }
                            importedDocumentLoanId?.let { Text("Document loan ID: " + it, color = loanNavy, fontSize = 11.sp) }
                            importedRepaymentEndDate?.let { Text("Repayment end date: " + it, color = loanNavy, fontSize = 11.sp) }
                            importedPrepaymentCharge?.let { Text("Prepayment charges: " + it, color = loanNavy, fontSize = 11.sp) }
                            importedForeclosureCharge?.let { Text("Foreclosure charges: " + it, color = loanNavy, fontSize = 11.sp) }
                            importedBounceCharge?.let { Text("Bounce charges: " + it, color = loanNavy, fontSize = 11.sp) }
                        }
                    }
                }
                if (importedRows.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Repayment rows extracted from PDF (" + importedRows.size + ")", color = loanNavy, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            if (importedIllustrative) Text("Illustrative schedule only — not a final disbursement-based schedule.", color = loanOrange, fontSize = 10.sp)
                            importedRows.take(12).forEach { row ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("EMI " + row.installmentNumber + " · " + row.dueDate, color = loanNavy, fontSize = 9.sp, modifier = Modifier.weight(1.3f))
                                    Text("P " + formatMoney(row.principalPaise), color = loanSlate, fontSize = 9.sp, modifier = Modifier.weight(1f))
                                    Text("I " + formatMoney(row.interestPaise), color = loanSlate, fontSize = 9.sp, modifier = Modifier.weight(1f))
                                    Text(formatMoney(row.amountPaise), color = loanNavy, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (importedRows.size > 12) Text("Showing first 12 rows. All " + importedRows.size + " rows are saved.", color = loanSlate, fontSize = 10.sp)
                        }
                    }
                }
                if (importedWarnings.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Document conflicts — review required", color = Color(0xFF9A5B00), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            importedWarnings.forEach { Text("• " + it, color = Color(0xFF7C4A03), fontSize = 10.sp) }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = warningsAcknowledged, onCheckedChange = { warningsAcknowledged = it })
                                Text("I reviewed these source conflicts and understand the schedule may be illustrative.", color = loanNavy, fontSize = 10.sp)
                            }
                        }
                    }
                }
                if (previewLoan != null && previewPrincipal > 0L && previewOutstanding <= previewPrincipal && previewEmi > 0L) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = loanMint), shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Estimated loan summary", color = loanForest, fontWeight = FontWeight.Bold)
                                OverviewRow("Original principal", formatMoney(previewPrincipal))
                                OverviewRow("Outstanding principal", formatMoney(previewOutstanding))
                                OverviewRow("EMIs remaining", if ((tenure.toIntOrNull() ?: 0) > 0) ((tenure.toInt() - (paid.toIntOrNull() ?: 0)).coerceAtLeast(0)).toString() else previewRows.size.toString())
                                OverviewRow("Total remaining EMI payments", formatMoney(previewPending))
                                OverviewRow(if (importedRows.isNotEmpty()) "Remaining interest from PDF" else "Estimated remaining interest", formatMoney(previewInterest))
                            }
                        }
                    }
                }
                item { Text("Outstanding principal is calculated from the lender schedule or repayment history. A statement balance overrides the estimate when supplied.", color = loanSlate, fontSize = 10.sp) }
                item { error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) } }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val hasNotificationPermission = Build.VERSION.SDK_INT < 33 ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                if (remindersEnabled && LoanEmiReminderScheduler.isEnabled(context) && !hasNotificationPermission) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    error = "Allow notifications to enable EMI reminders, then tap Save Loan again."
                } else {
                val principalValue = parsePaise(importedPrincipal) ?: parsePaise(principal)
                val statementValue = statementOutstanding.takeIf { it.isNotBlank() }?.let(::parsePaise)
                val emiValue = parsePaise(emi)
                val rateValue = runCatching { BigDecimal(rate.ifBlank { "0" }).movePointRight(2).intValueExact() }.getOrNull()
                val totalValue = tenure.toIntOrNull() ?: 0
                val paidValue = paid.toIntOrNull()
                val maximumPaidCount = if (totalValue > 0) totalValue else importedRows.size
                val dueValue = runCatching { LocalDate.parse(firstDue) }.getOrNull()
                val startValue = initial?.startDate ?: runCatching { LocalDate.parse(startDate) }.getOrNull() ?: dueValue
                val statementDateValue = statementDate.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val paidCountForSchedule = paidValue ?: 0
                val totalForSchedule = totalValue
                val baseRows = if (importedRows.isNotEmpty()) importedRows else if (principalValue != null && emiValue != null && dueValue != null && rateValue != null) {
                    runCatching {
                        LoanTrackerLoan(
                            lender = lender.ifBlank { "Preview" },
                            outstandingPrincipalPaise = principalValue,
                            monthlyEmiPaise = emiValue,
                            nextDueDate = dueValue,
                            annualInterestRateBasisPoints = rateValue,
                            originalPrincipalPaise = principalValue,
                            totalPayments = totalForSchedule,
                            startDate = startValue ?: dueValue,
                        ).schedule()
                    }.getOrDefault(emptyList())
                } else emptyList()
                val scheduleBalance = if (importedRows.isNotEmpty()) {
                    importedRows.firstOrNull { it.status != LoanInstallmentStatus.PAID }?.openingPrincipalPaise
                        ?: importedRows.lastOrNull()?.closingPrincipalPaise
                        ?: principalValue
                } else {
                    baseRows.getOrNull(paidCountForSchedule)?.openingPrincipalPaise
                        ?: baseRows.lastOrNull()?.closingPrincipalPaise
                        ?: principalValue
                }
                val outstandingValue = statementValue ?: parsePaise(outstanding) ?: scheduleBalance
                val nextDueValue = importedRows.firstOrNull { it.status != LoanInstallmentStatus.PAID }?.dueDate
                    ?: if (initial == null && dueValue != null) dueValue.plusMonths(paidCountForSchedule.toLong()) else dueValue
                when {
                    lender.isBlank() -> error = "Enter the lender or bank name."
                    principalValue == null || principalValue <= 0L -> error = "Enter a valid positive original principal."
                    outstandingValue == null || outstandingValue < 0L || outstandingValue > principalValue -> error = "Outstanding balance could not be calculated. Enter a valid statement balance."
                    statementValue != null && statementValue > principalValue -> error = "Statement outstanding principal cannot exceed original principal."
                    statementOutstanding.isNotBlank() && statementValue == null -> error = "Enter a valid statement outstanding amount."
                    statementDate.isNotBlank() && statementDateValue == null -> error = "Enter a valid statement date."
                    emiValue == null || emiValue <= 0L -> error = "Enter a valid positive monthly EMI."
                    rateValue == null || rateValue < 0 || rateValue > 1_000_000 -> error = "Enter a valid non-negative annual interest rate."
                    totalValue !in 0..600 -> error = "Tenure must be between 1 and 600 months, or blank if unknown."
                    paidValue == null || paidValue < 0 || (maximumPaidCount > 0 && paidValue > maximumPaidCount) -> error = "EMIs paid cannot exceed the available repayment schedule."
                    startValue == null || dueValue == null || nextDueValue == null -> error = "Enter a valid first or next EMI date."
                    importedWarnings.isNotEmpty() && !warningsAcknowledged -> error = "Review and acknowledge the lender document warnings before saving."
                    else -> onSave(LoanTrackerLoan(
                        id = initial?.id ?: java.util.UUID.randomUUID().toString(),
                        lender = lender.trim(),
                        outstandingPrincipalPaise = outstandingValue,
                        monthlyEmiPaise = emiValue,
                        nextDueDate = nextDueValue,
                        annualInterestRateBasisPoints = rateValue,
                        originalPrincipalPaise = principalValue,
                        paymentsMade = paidValue,
                        totalPayments = if (totalValue > 0) totalValue else importedRows.size,
                        borrowerName = borrower.trim(),
                        agreementNumber = agreement.trim(),
                        loanNumber = loanNumber.trim(),
                        startDate = startValue,
                        installments = importedRows,
                        payments = initial?.payments.orEmpty(),
                        statementOutstandingPaise = statementValue,
                        statementDate = statementDateValue,
                        documentAprPercent = importedApr,
                        documentProcessingFeePaise = importedProcessingFee,
                        documentTotalInterestPaise = importedTotalInterest,
                        documentDeclaredTotalRepaymentPaise = importedDeclaredTotal,
                        documentNetDisbursedPaise = importedNetDisbursed,
                        documentLoanId = importedDocumentLoanId,
                        documentRepaymentEndDate = importedRepaymentEndDate,
                        documentPrepaymentCharge = importedPrepaymentCharge,
                        documentForeclosureCharge = importedForeclosureCharge,
                        documentBounceCharge = importedBounceCharge,
                        documentIllustrative = importedIllustrative,
                        documentWarnings = importedWarnings,
                        remindersEnabled = remindersEnabled,
                    ))
                }
                }
            }) { Text("Save Loan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun InstallmentActionsDialog(
    row: LoanTrackerInstallment,
    onDismiss: () -> Unit,
    onPaid: () -> Unit,
    onStatus: (LoanInstallmentStatus) -> Unit,
    onReschedule: (LocalDate) -> Unit,
    onAmount: (Long) -> Unit,
) {
    var date by remember(row.installmentNumber) { mutableStateOf(row.effectiveDate.toString()) }
    var amount by remember(row.installmentNumber) { mutableStateOf(formatInput(row.effectiveAmountPaise)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("EMI " + row.installmentNumber) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Original due date: " + row.dueDate, color = loanSlate, fontSize = 12.sp)
                LoanDateField("Rescheduled date", date) { date = it }
                OutlinedTextField(amount, { amount = it }, label = { Text("EMI amount override (₹)") }, singleLine = true)
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (row.status != LoanInstallmentStatus.PAID) {
                    TextButton(onClick = onPaid) { Text("Record payment") }
                }
                TextButton(onClick = { runCatching { LocalDate.parse(date) }.getOrNull()?.let(onReschedule) }) { Text("Save rescheduled date") }
                TextButton(onClick = { parsePaise(amount)?.takeIf { it > 0L }?.let(onAmount) }) { Text("Save EMI amount") }
                TextButton(onClick = { onStatus(LoanInstallmentStatus.OVERDUE) }) { Text("Mark overdue") }
                TextButton(onClick = { onStatus(LoanInstallmentStatus.UPCOMING) }) { Text("Mark upcoming") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun LoanPaymentDialog(loan: LoanTrackerLoan, row: LoanTrackerInstallment, onDismiss: () -> Unit, onSave: (Long, LocalDate, String) -> Unit) {
    var amount by remember(row.installmentNumber) { mutableStateOf(formatInput(row.remainingAmountPaise)) }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record EMI payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(loan.lender + " · EMI " + row.installmentNumber, color = loanSlate, fontSize = 12.sp)
                OutlinedTextField(amount, { amount = it; error = null }, label = { Text("Payment amount (₹)") }, singleLine = true)
                LoanDateField("Payment date", date) { date = it; error = null }
                OutlinedTextField(note, { note = it }, label = { Text("Notes (optional)") })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsedAmount = parsePaise(amount)
                val parsedDate = runCatching { LocalDate.parse(date) }.getOrNull()
                when {
                    parsedAmount == null || parsedAmount <= 0L -> error = "Enter a valid positive payment amount."
                    parsedDate == null -> error = "Enter a valid payment date."
                    parsedDate.isAfter(LocalDate.now()) -> error = "Payment date cannot be in the future."
                    parsedDate.isBefore(loan.startDate) -> error = "Payment date cannot be before the loan start date."
                    else -> onSave(parsedAmount, parsedDate, note.trim())
                }
            }) { Text("Save payment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LoanDateField(label: String, date: String, onDateChange: (String) -> Unit) {
    var showPicker by remember(date) { mutableStateOf(false) }
    val initialMillis = remember(date) {
        runCatching {
            LocalDate.parse(date.take(10)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrDefault(LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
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
        DatePickerDialog(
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
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun DetailMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = loanSlate, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(value, color = loanForest, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun OverviewRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = loanSlate, fontSize = 12.sp)
        Text(value, color = loanNavy, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun parsePaise(raw: String): Long? = runCatching {
    BigDecimal(raw.trim().replace(",", "")).movePointRight(2).longValueExact()
}.getOrNull()

private fun formatInput(paise: Long): String = BigDecimal.valueOf(paise, 2).toPlainString()

private fun formatMoney(paise: Long): String =
    NumberFormat.getCurrencyInstance(Locale("en", "IN")).format(paise / 100.0)
