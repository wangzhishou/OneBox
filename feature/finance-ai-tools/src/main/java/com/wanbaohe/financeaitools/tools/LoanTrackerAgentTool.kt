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
import com.wanbaohe.loantracker.data.LoanTrackerRepository
import com.wanbaohe.loantracker.domain.LoanInstallmentStatus
import com.wanbaohe.loantracker.domain.LoanTrackerLoan
import com.wanbaohe.loantracker.domain.LoanTrackerMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

class LoanTrackerAgentTool @Inject constructor(
    private val repository: LoanTrackerRepository,
    private val interactiveRuntime: InteractiveToolRuntime,
) : InteractiveAgentTool, ContextAwareAgentTool {

    override val name = "loan_tracker"
    override val title = "Loan Tracker"
    override val summary = "Read or manage local loan and EMI records with explicit approval."
    override val description =
        "Access the user's local Loan Tracker. Every read or write requires an interactive user confirmation. Read results are shared with the current AI model only after approval. Writes modify encrypted local data only after approval."
    override val category = ToolCategory.BUSINESS
    override val riskLevel = ToolRiskLevel.SENSITIVE
    override val keywords = listOf("loan tracker", "EMI", "loan balance", "repayment", "overdue", "lender schedule")
    override val examples = listOf(
        """{"action":"summary"}""",
        """{"action":"record_emi_payment","loanId":"loan-id","amountRupees":"12500","date":"2026-12-21","remarks":"UPI"}""",
        """{"action":"add_loan","lender":"Bank","originalPrincipalRupees":"500000","monthlyEmiRupees":"12000","annualInterestRatePercent":"9.5","totalPayments":60,"startDate":"2026-12-01","nextDueDate":"2027-01-05"}""",
    )
    override val parallelizable = false
    override val maxResultLength = 16_000
    override val parametersSchema = ToolParameters(
        properties = mapOf(
            "action" to ToolParameterProperty("string", "Action to perform.", enum = listOf("summary", "add_loan", "edit_loan", "record_emi_payment", "update_installment_status", "delete_loan")),
            "loanId" to ToolParameterProperty("string", "Existing loan ID."),
            "lender" to ToolParameterProperty("string", "Bank or lender name."),
            "borrowerName" to ToolParameterProperty("string", "Borrower name."),
            "agreementNumber" to ToolParameterProperty("string", "Agreement number."),
            "loanNumber" to ToolParameterProperty("string", "Loan account number."),
            "originalPrincipalRupees" to ToolParameterProperty("number", "Original principal in INR."),
            "outstandingPrincipalRupees" to ToolParameterProperty("number", "Outstanding principal in INR; defaults to original principal."),
            "monthlyEmiRupees" to ToolParameterProperty("number", "Monthly EMI in INR."),
            "annualInterestRatePercent" to ToolParameterProperty("number", "Annual interest rate in percent."),
            "totalPayments" to ToolParameterProperty("integer", "Total EMI tenure in months."),
            "paymentsMade" to ToolParameterProperty("integer", "Number of installments already paid."),
            "startDate" to ToolParameterProperty("string", "Loan start date in yyyy-MM-dd."),
            "nextDueDate" to ToolParameterProperty("string", "Next EMI date in yyyy-MM-dd."),
            "installmentNumber" to ToolParameterProperty("integer", "Installment number; omitted means the next unpaid installment."),
            "amountRupees" to ToolParameterProperty("number", "Payment amount in INR."),
            "date" to ToolParameterProperty("string", "Payment date in yyyy-MM-dd."),
            "remarks" to ToolParameterProperty("string", "Optional payment remarks."),
            "status" to ToolParameterProperty("string", "Installment status.", enum = LoanInstallmentStatus.entries.map { it.name }),
            "rescheduledDate" to ToolParameterProperty("string", "Optional replacement due date in yyyy-MM-dd."),
            "amountOverrideRupees" to ToolParameterProperty("number", "Optional replacement installment amount in INR."),
        ),
        required = listOf("action"),
    )

    override suspend fun execute(arguments: String): AgentToolResult =
        AgentToolResult("Loan Tracker requires an interactive approval context. Call it from the OneBox chat UI.", true)

    override suspend fun execute(arguments: String, context: AgentToolExecutionContext): AgentToolResult =
        try {
            val json = JSONObject(arguments)
            when (json.getString("action").lowercase()) {
                "summary" -> summary(context)
                "add_loan" -> addLoan(json, context)
                "edit_loan" -> editLoan(json, context)
                "record_emi_payment" -> recordPayment(json, context)
                "update_installment_status" -> updateInstallment(json, context)
                "delete_loan" -> deleteLoan(json, context)
                else -> AgentToolResult("Unknown Loan Tracker action.", true)
            }
        } catch (failure: Exception) {
            AgentToolResult("Loan Tracker action failed: " + (failure.message ?: "Invalid arguments"), true)
        }

    private suspend fun summary(context: AgentToolExecutionContext): AgentToolResult {
        if (!confirm(context, "Share Loan Tracker with AI?", "This reads your local Loan Tracker and shares lender names, outstanding principal, EMI amounts, due dates, repayment progress and payment summaries with the current AI model. No loan data is read until you approve.")) {
            return AgentToolResult("You declined. No Loan Tracker data was read or shared.")
        }
        val loans = withContext(Dispatchers.IO) { repository.getAll() }
        val today = LocalDate.now()
        val outstanding = loans.sumOf { it.outstandingPrincipalPaise }
        val monthlyEmi = loans.filter { it.outstandingPrincipalPaise > 0L }.sumOf { it.monthlyEmiPaise }
        val content = buildString {
            appendLine("# Loan Tracker summary")
            appendLine("- As of: " + today)
            appendLine("- Loans: " + loans.size)
            appendLine("- Total outstanding principal: " + money(outstanding))
            appendLine("- Monthly EMI commitment: " + money(monthlyEmi))
            loans.forEach { loan ->
                val schedule = loan.schedule()
                val next = schedule.firstOrNull { it.status != LoanInstallmentStatus.PAID }
                val tenure = if (loan.totalPayments > 0) loan.totalPayments.toString() else "not specified"
                appendLine()
                appendLine("## " + loan.lender)
                appendLine("- Loan ID: " + loan.id)
                if (loan.borrowerName.isNotBlank()) appendLine("- Borrower: " + loan.borrowerName)
                appendLine("- Original principal: " + money(loan.originalPrincipalPaise))
                appendLine("- Outstanding principal: " + money(loan.outstandingPrincipalPaise))
                appendLine("- Monthly EMI: " + money(loan.monthlyEmiPaise))
                appendLine("- Annual interest rate: " + (loan.annualInterestRateBasisPoints / 100.0) + "%")
                appendLine("- Installments paid: " + loan.paymentsMade + " / " + tenure)
                appendLine("- Estimated remaining EMI total: " + money(LoanTrackerMath.calculatePendingTotal(schedule)))
                appendLine("- Estimated remaining interest: " + money(LoanTrackerMath.calculateEstimatedRemainingInterest(loan)))
                appendLine("- Next due: " + (next?.effectiveDate?.toString() ?: "No unpaid installment"))
                if (next != null) appendLine("- Next installment amount: " + money(next.remainingAmountPaise))
            }
        }
        return AgentToolResult(content)
    }

    private suspend fun addLoan(json: JSONObject, context: AgentToolExecutionContext): AgentToolResult {
        val lender = json.getString("lender").trim()
        val principal = paise(json, "originalPrincipalRupees")
        val outstanding = if (json.has("outstandingPrincipalRupees")) paise(json, "outstandingPrincipalRupees") else principal
        val emi = paise(json, "monthlyEmiRupees")
        val rate = BigDecimal(json.optString("annualInterestRatePercent", "0")).movePointRight(2).intValueExact()
        val totalPayments = json.optInt("totalPayments", 0)
        val paymentsMade = json.optInt("paymentsMade", 0)
        val start = LocalDate.parse(json.getString("startDate"))
        val nextDue = LocalDate.parse(json.getString("nextDueDate"))
        val loan = LoanTrackerLoan(
            id = UUID.randomUUID().toString(),
            lender = lender,
            outstandingPrincipalPaise = outstanding,
            monthlyEmiPaise = emi,
            nextDueDate = nextDue,
            annualInterestRateBasisPoints = rate,
            originalPrincipalPaise = principal,
            paymentsMade = paymentsMade,
            totalPayments = totalPayments,
            borrowerName = json.optString("borrowerName"),
            agreementNumber = json.optString("agreementNumber"),
            loanNumber = json.optString("loanNumber"),
            startDate = start,
        )
        if (!confirm(
                context,
                "Create loan record?",
                "Create a local loan for " + lender + ": original principal " + money(principal) +
                    ", outstanding principal " + money(outstanding) + ", monthly EMI " + money(emi) +
                    ", annual rate " + (rate / 100.0) + "%, tenure " + totalPayments +
                    " months, next due " + nextDue + ". This changes encrypted local data; the result is returned to the current AI model.",
            )
        ) return AgentToolResult("You declined. No loan record was created.")
        withContext(Dispatchers.IO) { repository.upsert(loan) }
        return AgentToolResult("Loan record created in encrypted local storage. Loan ID: " + loan.id + "; lender: " + lender + "; outstanding principal: " + money(outstanding) + ".")
    }

    private suspend fun editLoan(json: JSONObject, context: AgentToolExecutionContext): AgentToolResult {
        val loanId = json.getString("loanId")
        val lender = json.optString("lender").takeIf { it.isNotBlank() }
        val borrower = json.optString("borrowerName").takeIf { it.isNotBlank() }
        val agreement = json.optString("agreementNumber").takeIf { it.isNotBlank() }
        val loanNumber = json.optString("loanNumber").takeIf { it.isNotBlank() }
        val principal = if (json.has("originalPrincipalRupees")) paise(json, "originalPrincipalRupees") else null
        val outstanding = if (json.has("outstandingPrincipalRupees")) paise(json, "outstandingPrincipalRupees") else null
        val emi = if (json.has("monthlyEmiRupees")) paise(json, "monthlyEmiRupees") else null
        val rate = if (json.has("annualInterestRatePercent")) {
            BigDecimal(json.get("annualInterestRatePercent").toString()).movePointRight(2).intValueExact()
        } else null
        val total = if (json.has("totalPayments")) json.getInt("totalPayments") else null
        val paid = if (json.has("paymentsMade")) json.getInt("paymentsMade") else null
        val start = json.optString("startDate").takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
        val nextDue = json.optString("nextDueDate").takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
        if (listOf(lender, borrower, agreement, loanNumber, principal, outstanding, emi, rate, total, paid, start, nextDue).all { it == null }) {
            return AgentToolResult("Provide at least one loan field to update.", true)
        }
        if (!confirm(
                context,
                "Edit loan record?",
                "Update loan ID " + loanId +
                    (lender?.let { "; lender: " + it } ?: "") +
                    (principal?.let { "; original principal: " + money(it) } ?: "") +
                    (outstanding?.let { "; outstanding principal: " + money(it) } ?: "") +
                    (emi?.let { "; monthly EMI: " + money(it) } ?: "") +
                    (rate?.let { "; annual rate: " + (it / 100.0) + "%" } ?: "") +
                    (nextDue?.let { "; next due: " + it } ?: "") +
                    ". Existing payment history is retained. An estimated schedule may be recalculated; exact lender PDF rows are preserved. This changes encrypted local data.",
            )
        ) return AgentToolResult("You declined. The loan was not changed.")
        val existing = withContext(Dispatchers.IO) { repository.getAll().firstOrNull { it.id == loanId } }
            ?: return AgentToolResult("Loan not found. No changes were made.", true)
        val updated = existing.copy(
            lender = lender ?: existing.lender,
            borrowerName = borrower ?: existing.borrowerName,
            agreementNumber = agreement ?: existing.agreementNumber,
            loanNumber = loanNumber ?: existing.loanNumber,
            originalPrincipalPaise = principal ?: existing.originalPrincipalPaise,
            outstandingPrincipalPaise = outstanding ?: existing.outstandingPrincipalPaise,
            monthlyEmiPaise = emi ?: existing.monthlyEmiPaise,
            annualInterestRateBasisPoints = rate ?: existing.annualInterestRateBasisPoints,
            totalPayments = total ?: existing.totalPayments,
            paymentsMade = paid ?: existing.paymentsMade,
            startDate = start ?: existing.startDate,
            nextDueDate = nextDue ?: existing.nextDueDate,
        )
        withContext(Dispatchers.IO) { repository.upsert(updated) }
        return AgentToolResult("Loan " + loanId + " was updated in encrypted local storage; its payment history was retained.")
    }

    private suspend fun recordPayment(json: JSONObject, context: AgentToolExecutionContext): AgentToolResult {
        val loanId = json.getString("loanId")
        val installmentNumber = json.optInt("installmentNumber", -1)
        val amount = paise(json, "amountRupees")
        val date = LocalDate.parse(json.optString("date", LocalDate.now().toString()))
        val remarks = json.optString("remarks")
        val installmentLabel = if (installmentNumber > 0) installmentNumber.toString() else "next unpaid installment"
        if (!confirm(
                context,
                "Record EMI payment?",
                "Record " + money(amount) + " on " + date + " for loan ID " + loanId + ", installment " + installmentLabel +
                    ". The payment engine allocates interest first and then principal. This changes encrypted local data; the result is returned to the current AI model.",
            )
        ) return AgentToolResult("You declined. No EMI payment was recorded.")
        val loan = withContext(Dispatchers.IO) { repository.getAll().firstOrNull { it.id == loanId } }
            ?: return AgentToolResult("Loan not found. No payment was recorded.", true)
        val target = if (installmentNumber > 0) installmentNumber else {
            loan.schedule().firstOrNull { it.status != LoanInstallmentStatus.PAID }?.installmentNumber
                ?: return AgentToolResult("There is no unpaid installment for this loan.", true)
        }
        withContext(Dispatchers.IO) { repository.recordPayment(loanId, target, amount, date, remarks) }
        val updated = withContext(Dispatchers.IO) { repository.getAll().first { it.id == loanId } }
        return AgentToolResult(
            "EMI payment recorded in encrypted local storage. Lender: " + updated.lender +
                "; installment: " + target + "; payment: " + money(amount) +
                "; outstanding principal: " + money(updated.outstandingPrincipalPaise) +
                "; remaining EMI total: " + money(LoanTrackerMath.calculatePendingTotal(updated.schedule())) + ".",
        )
    }

    private suspend fun updateInstallment(json: JSONObject, context: AgentToolExecutionContext): AgentToolResult {
        val loanId = json.getString("loanId")
        val installmentNumber = json.getInt("installmentNumber")
        val status = LoanInstallmentStatus.valueOf(json.getString("status").uppercase())
        val rescheduledDate = json.optString("rescheduledDate").takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
        val override = if (json.has("amountOverrideRupees")) paise(json, "amountOverrideRupees") else null
        if (!confirm(
                context,
                "Update EMI installment?",
                "Change installment " + installmentNumber + " for loan ID " + loanId + " to " + status.name +
                    (rescheduledDate?.let { ", due date " + it } ?: "") +
                    (override?.let { ", amount " + money(it) } ?: "") +
                    ". This changes encrypted local data.",
            )
        ) return AgentToolResult("You declined. The installment was not changed.")
        withContext(Dispatchers.IO) {
            repository.updateInstallment(loanId, installmentNumber, status, rescheduledDate, override)
        }
        return AgentToolResult("Installment " + installmentNumber + " updated in encrypted local storage.")
    }

    private suspend fun deleteLoan(json: JSONObject, context: AgentToolExecutionContext): AgentToolResult {
        val loanId = json.getString("loanId")
        if (!confirm(context, "Delete loan record?", "Delete loan ID " + loanId + ", all installment overrides and its payment history from encrypted local storage? This cannot be undone.")) {
            return AgentToolResult("You declined. The loan was not deleted.")
        }
        withContext(Dispatchers.IO) { repository.delete(loanId) }
        return AgentToolResult("Loan " + loanId + " and its payment history were deleted from encrypted local storage.")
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
