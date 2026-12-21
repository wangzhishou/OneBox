package com.wanbaohe.moneynotes.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import com.wanbaohe.moneynotes.data.MoneyNotesRepository
import com.wanbaohe.moneynotes.domain.MoneyNote
import com.wanbaohe.moneynotes.domain.MoneyNoteDirection
import com.wanbaohe.moneynotes.domain.MoneyNoteLoanType
import com.wanbaohe.moneynotes.domain.MoneyNotePayment
import com.wanbaohe.moneynotes.domain.MoneyNotePaymentAllocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyNotesScreen(
    repository: MoneyNotesRepository,
    onBack: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var notes by remember { mutableStateOf<List<MoneyNote>>(emptyList()) }
    var selectedTab by remember { mutableStateOf(0) }
    var editor by remember { mutableStateOf<MoneyNote?>(null) }
    var creating by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<MoneyNote?>(null) }
    var deleteTarget by remember { mutableStateOf<MoneyNote?>(null) }
    var successfulPayment by remember { mutableStateOf<Pair<MoneyNote, MoneyNotePayment>?>(null) }
    var paymentTarget by remember { mutableStateOf<MoneyNote?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun reload() {
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { repository.getAll() } }
                .onSuccess { notes = it }
                .onFailure { error = it.message ?: "Unable to read encrypted Money Notes" }
        }
    }

    LaunchedEffect(repository) { reload() }

    val today = LocalDate.now()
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
                title = { Text("Money Notes") },
                navigationIcon = {
                    if (onBack != null) TextButton(onClick = onBack) { Text("Back") }
                },
                actions = { TextButton(onClick = { creating = true }) { Text("Add") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryCard("I Need to Pay", payTotal, Modifier.weight(1f))
                SummaryCard("I Need to Collect", collectTotal, Modifier.weight(1f))
            }
            TabRow(selectedTabIndex = selectedTab) {
                listOf("All", "Pay", "Collect", "History").forEachIndexed { index, title ->
                    Tab(selected = selectedTab == index, onClick = { selectedTab = index }, text = { Text(title) })
                }
            }
            if (visible.isEmpty()) {
                Text("No money notes in this tab. Tap Add to create your first record.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(visible, key = { it.id }) { note ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { selected = note },
                            colors = CardDefaults.cardColors(),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(note.personName, style = MaterialTheme.typography.titleMedium)
                                    Text(formatMoney(note.balance(today).totalPaise), style = MaterialTheme.typography.titleMedium)
                                }
                                Text("${note.loanType.name.replace('_', ' ')} · ${note.direction.name.replace("I_NEED_TO_", "")}")
                                Text("Principal: ${formatMoney(note.balance(today).principalPaise)} · Interest: ${formatMoney(note.balance(today).unpaidInterestPaise)}")
                                Text("Started ${note.startDate} · ${note.interestRateBasisPoints / 100.0}% p.a.")
                                if (note.payments.isNotEmpty()) Text("${note.payments.size} payment(s) · ${note.status(today).name.replace('_', ' ')}")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { selected = note }) { Text("Details") }
                                    if (note.balance(today).totalPaise > 0L) {
                                        TextButton(onClick = { paymentTarget = note }) { Text("Record payment") }
                                    }
                                }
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
                        .onSuccess { creating = false; editor = null; error = null; reload() }
                        .onFailure { error = it.message ?: "Unable to save record" }
                }
            },
        )
    }

    selected?.let { note ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(note.personName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Principal remaining: ${formatMoney(note.balance(today).principalPaise)}")
                    Text("Interest due: ${formatMoney(note.balance(today).unpaidInterestPaise)}")
                    Text("Total outstanding: ${formatMoney(note.balance(today).totalPaise)}")
                    Text("Description: ${note.description.ifBlank { "None" }}")
                    Text("Payment history")
                    if (note.payments.isEmpty()) Text("No payments recorded")
                    note.payments.sortedBy { it.date }.forEach { payment ->
                        Text("${payment.date}: ${formatMoney(payment.amountPaise)} · ${payment.allocation.name.replace('_', ' ')} ${payment.note}")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selected = null; editor = note }) { Text("Edit") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { deleteTarget = note; selected = null }) { Text("Delete") }
                    TextButton(onClick = { selected = null }) { Text("Close") }
                }
            },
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
            title = { Text("Payment recorded") },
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

    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Money Notes") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }
}

@Composable
private fun SummaryCard(title: String, amount: Long, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(formatMoney(amount), style = MaterialTheme.typography.titleLarge)
        }
    }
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
    var loanType by remember(initial) { mutableStateOf(initial?.loanType ?: MoneyNoteLoanType.OTHER) }
    var validation by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Money Note" else "Edit Money Note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { direction = MoneyNoteDirection.I_NEED_TO_PAY }) { Text(if (direction == MoneyNoteDirection.I_NEED_TO_PAY) "✓ Pay" else "Pay") }
                    OutlinedButton(onClick = { direction = MoneyNoteDirection.I_NEED_TO_COLLECT }) { Text(if (direction == MoneyNoteDirection.I_NEED_TO_COLLECT) "✓ Collect" else "Collect") }
                }
                OutlinedTextField(person, { person = it }, label = { Text("Person") }, singleLine = true)
                OutlinedTextField(principal, { principal = it }, label = { Text("Principal (₹)") }, singleLine = true)
                OutlinedTextField(rate, { rate = it }, label = { Text("Annual interest (%)") }, singleLine = true)
                OutlinedTextField(date, { date = it }, label = { Text("Start date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text("Description") })
                Text("Loan type: ${loanType.name.replace('_', ' ')}")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MoneyNoteLoanType.entries.forEach { type ->
                        TextButton(onClick = { loanType = type }) { Text(if (loanType == type) "✓ ${type.name}" else type.name) }
                    }
                }
                validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                runCatching {
                    val amount = BigDecimal(principal).movePointRight(2).longValueExact()
                    val basisPoints = BigDecimal(rate.ifBlank { "0" }).movePointRight(2).intValueExact()
                    MoneyNote(
                        id = initial?.id ?: java.util.UUID.randomUUID().toString(),
                        direction = direction,
                        personName = person.trim(),
                        principalPaise = amount,
                        startDate = LocalDate.parse(date),
                        description = description.trim(),
                        interestRateBasisPoints = basisPoints,
                        loanType = loanType,
                        payments = initial?.payments.orEmpty(),
                    )
                }.onSuccess(onSave).onFailure { validation = it.message ?: "Check the entered values" }
            }) { Text("Save") }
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
        title = { Text("Record payment · ${note.personName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount (₹)") }, singleLine = true)
                OutlinedTextField(date, { date = it }, label = { Text("Payment date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(remarks, { remarks = it }, label = { Text("Remarks") })
                Text("Allocation: ${allocation.name.replace('_', ' ')}")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MoneyNotePaymentAllocation.entries.forEach { type ->
                        TextButton(onClick = { allocation = type }) { Text(if (allocation == type) "✓ ${type.name}" else type.name) }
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
