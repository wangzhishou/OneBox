package com.wanbaohe.financeaitools.tools

import com.shifenmiao.ai.agent.tool.AgentToolExecutionContext
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.ContextAwareAgentTool
import com.shifenmiao.ai.agent.tool.InteractiveAgentTool
import com.shifenmiao.ai.agent.tool.InteractiveToolRuntime
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.wanbaohe.moneynotes.data.MoneyNotesRepository
import com.wanbaohe.moneynotes.domain.MoneyNote
import com.wanbaohe.moneynotes.domain.MoneyNoteDirection
import com.wanbaohe.moneynotes.domain.MoneyNoteLoanType
import com.wanbaohe.moneynotes.domain.MoneyNotePayment
import com.wanbaohe.moneynotes.domain.MoneyNotePaymentAllocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

class MoneyNotesAgentTool @Inject constructor(
    private val repository: MoneyNotesRepository,
    private val interactiveRuntime: InteractiveToolRuntime,
) : InteractiveAgentTool, ContextAwareAgentTool {

    override val name = "money_notes"
    override val title = "Money Notes"
    override val summary = "Read or manage locally encrypted borrowed and lent money records with explicit approval."
    override val description =
        "Access the user's local Money Notes. Every read or write requires an interactive user confirmation. Read results are shared with the current AI model only after the user approves. Writes modify encrypted local data only after the user approves."
    override val category = ToolCategory.BUSINESS
    override val riskLevel = ToolRiskLevel.SENSITIVE
    override val keywords = listOf("money notes", "borrowed", "lent", "udhaar", "interest", "repayment", "payment history")
    override val examples = listOf(
        """{"action":"summary"}""",
        """{"action":"record_payment","noteId":"note-id","amountRupees":"500","paymentDate":"2026-12-21","allocation":"BOTH"}""",
        """{"action":"add_note","direction":"collect","personName":"Alex","principalRupees":"10000","startDate":"2026-12-01","interestRatePercent":"1.5","loanType":"FAMILY_FRIENDS"}""",
    )
    override val parallelizable = false
    override val maxResultLength = 16_000
    override val parametersSchema = ToolParameters(
        properties = mapOf(
            "action" to ToolParameterProperty("string", "Action to perform.", enum = listOf("summary", "add_note", "edit_note", "record_payment", "delete_note")),
            "noteId" to ToolParameterProperty("string", "Existing Money Note ID."),
            "direction" to ToolParameterProperty("string", "pay or collect.", enum = listOf("pay", "collect")),
            "personName" to ToolParameterProperty("string", "Person's name."),
            "principalRupees" to ToolParameterProperty("number", "Principal amount in INR."),
            "startDate" to ToolParameterProperty("string", "Start date in yyyy-MM-dd."),
            "interestRatePercent" to ToolParameterProperty("number", "Annual simple interest rate in percent."),
            "loanType" to ToolParameterProperty("string", "Loan type.", enum = MoneyNoteLoanType.entries.map { it.name }),
            "description" to ToolParameterProperty("string", "Optional description."),
            "amountRupees" to ToolParameterProperty("number", "Payment amount in INR."),
            "paymentDate" to ToolParameterProperty("string", "Payment date in yyyy-MM-dd."),
            "allocation" to ToolParameterProperty("string", "Interest/principal allocation.", enum = MoneyNotePaymentAllocation.entries.map { it.name }),
            "remarks" to ToolParameterProperty("string", "Optional payment remarks."),
        ),
        required = listOf("action"),
    )

    override suspend fun execute(arguments: String): AgentToolResult =
        AgentToolResult("Money Notes requires an interactive approval context. Call it from the OneBox chat UI.", true)

    override suspend fun execute(arguments: String, context: AgentToolExecutionContext): AgentToolResult =
        try {
            val json = JSONObject(arguments)
            when (json.getString("action").lowercase()) {
                "summary" -> summary(context)
                "add_note" -> addNote(json, context)
                "edit_note" -> editNote(json, context)
                "record_payment" -> recordPayment(json, context)
                "delete_note" -> deleteNote(json, context)
                else -> AgentToolResult("Unknown Money Notes action.", true)
            }
        } catch (failure: Exception) {
            AgentToolResult("Money Notes action failed: " + (failure.message ?: "Invalid arguments"), true)
        }

    private suspend fun summary(context: AgentToolExecutionContext): AgentToolResult {
        if (!confirm(context, "Share Money Notes with AI?", "This reads your local Money Notes and shares person names, principal, accrued interest, balances, statuses and payment summaries with the current AI model. No data is read until you approve.")) {
            return AgentToolResult("You declined. No Money Notes data was read or shared.")
        }
        val notes = withContext(Dispatchers.IO) { repository.getAll() }
        val today = LocalDate.now()
        val pay = notes.filter { it.direction == MoneyNoteDirection.I_NEED_TO_PAY }
        val collect = notes.filter { it.direction == MoneyNoteDirection.I_NEED_TO_COLLECT }
        val payTotal = pay.sumOf { it.balance(today).totalPaise }
        val collectTotal = collect.sumOf { it.balance(today).totalPaise }
        val content = buildString {
            appendLine("# Money Notes summary")
            appendLine("- As of: " + today)
            appendLine("- I Need to Pay: " + money(payTotal))
            appendLine("- I Need to Collect: " + money(collectTotal))
            appendLine("- Records: " + notes.size)
            notes.sortedBy { it.personName.lowercase() }.forEach { note ->
                val balance = note.balance(today)
                appendLine()
                appendLine("## " + note.personName)
                appendLine("- ID: " + note.id)
                val directionLabel = if (note.direction == MoneyNoteDirection.I_NEED_TO_PAY) "Pay" else "Collect"
                appendLine("- Direction: " + directionLabel)
                appendLine("- Type: " + note.loanType.name)
                appendLine("- Principal outstanding: " + money(balance.principalPaise))
                appendLine("- Unpaid interest: " + money(balance.unpaidInterestPaise))
                appendLine("- Total outstanding: " + money(balance.totalPaise))
                appendLine("- Annual interest: " + (note.interestRateBasisPoints / 100.0) + "%")
                appendLine("- Status: " + note.status(today).name)
                appendLine("- Payments recorded: " + note.payments.size)
            }
        }
        return AgentToolResult(content)
    }

    private suspend fun addNote(json: JSONObject, context: AgentToolExecutionContext): AgentToolResult {
        val direction = when (json.getString("direction").lowercase()) {
            "pay" -> MoneyNoteDirection.I_NEED_TO_PAY
            "collect" -> MoneyNoteDirection.I_NEED_TO_COLLECT
            else -> return AgentToolResult("direction must be pay or collect.", true)
        }
        val person = json.getString("personName").trim()
        val principal = paise(json, "principalRupees")
        val startDate = LocalDate.parse(json.getString("startDate"))
        val rate = BigDecimal(json.optString("interestRatePercent", "0")).movePointRight(2).intValueExact()
        val type = MoneyNoteLoanType.valueOf(json.optString("loanType", "OTHER").uppercase())
        val note = MoneyNote(
            id = UUID.randomUUID().toString(),
            direction = direction,
            personName = person,
            principalPaise = principal,
            startDate = startDate,
            description = json.optString("description"),
            interestRateBasisPoints = rate,
            loanType = type,
        )
        val directionLabel = if (direction == MoneyNoteDirection.I_NEED_TO_PAY) "payable" else "collectable"
        if (!confirm(
                context,
                "Create Money Note?",
                "Create a " + directionLabel + " record for " + person + ": principal " + money(principal) +
                    ", annual simple interest " + (rate / 100.0) + "%, type " + type.name + ", start date " + startDate +
                    ". This writes to encrypted local storage; the result is returned to the current AI model.",
            )
        ) return AgentToolResult("You declined. No Money Note was created.")
        withContext(Dispatchers.IO) { repository.upsert(note) }
        return AgentToolResult("Money Note created in encrypted local storage. ID: " + note.id + "; person: " + person + "; principal: " + money(principal) + ".")
    }

    private suspend fun editNote(json: JSONObject, context: AgentToolExecutionContext): AgentToolResult {
        val noteId = json.getString("noteId")
        val principal = if (json.has("principalRupees")) paise(json, "principalRupees") else null
        val rate = if (json.has("interestRatePercent")) {
            BigDecimal(json.get("interestRatePercent").toString()).movePointRight(2).intValueExact()
        } else null
        val startDate = json.optString("startDate").takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
        val person = json.optString("personName").takeIf { it.isNotBlank() }
        val loanType = json.optString("loanType").takeIf { it.isNotBlank() }?.let { MoneyNoteLoanType.valueOf(it.uppercase()) }
        val description = if (json.has("description")) json.optString("description") else null
        if (principal == null && rate == null && startDate == null && person == null && loanType == null && description == null) {
            return AgentToolResult("Provide at least one Money Note field to update.", true)
        }
        if (!confirm(
                context,
                "Edit Money Note?",
                "Update Money Note ID " + noteId +
                    (person?.let { "; person: " + it } ?: "") +
                    (principal?.let { "; principal: " + money(it) } ?: "") +
                    (rate?.let { "; annual simple interest: " + (it / 100.0) + "%" } ?: "") +
                    (startDate?.let { "; start date: " + it } ?: "") +
                    (loanType?.let { "; type: " + it.name } ?: "") +
                    ". The existing payment ledger is retained and revalidated. This changes encrypted local data.",
            )
        ) return AgentToolResult("You declined. The Money Note was not changed.")
        val existing = withContext(Dispatchers.IO) { repository.getAll().firstOrNull { it.id == noteId } }
            ?: return AgentToolResult("Money Note not found. No changes were made.", true)
        val updated = existing.copy(
            personName = person ?: existing.personName,
            principalPaise = principal ?: existing.principalPaise,
            startDate = startDate ?: existing.startDate,
            description = description ?: existing.description,
            interestRateBasisPoints = rate ?: existing.interestRateBasisPoints,
            loanType = loanType ?: existing.loanType,
        )
        withContext(Dispatchers.IO) { repository.upsert(updated) }
        return AgentToolResult("Money Note " + noteId + " was updated in encrypted local storage; its payment ledger was preserved.")
    }

    private suspend fun recordPayment(json: JSONObject, context: AgentToolExecutionContext): AgentToolResult {
        val noteId = json.getString("noteId")
        val amount = paise(json, "amountRupees")
        val date = LocalDate.parse(json.optString("paymentDate", LocalDate.now().toString()))
        val allocation = MoneyNotePaymentAllocation.valueOf(json.optString("allocation", "BOTH").uppercase())
        val remarks = json.optString("remarks")
        if (!confirm(
                context,
                "Record Money Notes payment?",
                "Record " + money(amount) + " on " + date + " for Money Note ID " + noteId + " using " + allocation.name +
                    " allocation. Interest is allocated before principal for BOTH. This writes to encrypted local storage; the result is returned to the current AI model.",
            )
        ) return AgentToolResult("You declined. No payment was recorded.")
        withContext(Dispatchers.IO) {
            repository.recordPayment(
                noteId,
                MoneyNotePayment(amountPaise = amount, date = date, note = remarks, allocation = allocation),
            )
        }
        val updated = withContext(Dispatchers.IO) { repository.getAll().first { it.id == noteId } }
        val balance = updated.balance(LocalDate.now())
        return AgentToolResult(
            "Payment recorded in encrypted local storage. Person: " + updated.personName +
                "; payment: " + money(amount) +
                "; remaining principal: " + money(balance.principalPaise) +
                "; unpaid interest: " + money(balance.unpaidInterestPaise) +
                "; total outstanding: " + money(balance.totalPaise) + ".",
        )
    }

    private suspend fun deleteNote(json: JSONObject, context: AgentToolExecutionContext): AgentToolResult {
        val noteId = json.getString("noteId")
        if (!confirm(context, "Delete Money Note?", "Delete Money Note ID " + noteId + " and its complete payment history from encrypted local storage? This cannot be undone.")) {
            return AgentToolResult("You declined. The Money Note was not deleted.")
        }
        withContext(Dispatchers.IO) { repository.delete(noteId) }
        return AgentToolResult("Money Note " + noteId + " and its payment history were deleted from local encrypted storage.")
    }

    private suspend fun confirm(context: AgentToolExecutionContext, title: String, message: String): Boolean {
        val callId = context.toolCallId ?: return false
        return interactiveRuntime.requestConfirmation(
            toolCallId = callId,
            toolName = name,
            interactionOwnerId = context.interactionOwnerId,
            dialogTitle = title,
            dialogMessage = message,
            confirmPayload = "confirm",
            dismissPayload = "cancel",
            submitButtonText = "Approve",
            cancelButtonText = "Cancel",
        ) == "confirm"
    }

    private fun paise(json: JSONObject, key: String): Long =
        BigDecimal(json.get(key).toString()).movePointRight(2).longValueExact()

    private fun money(paise: Long): String =
        NumberFormat.getCurrencyInstance(Locale("en", "IN")).format(paise / 100.0)
}
