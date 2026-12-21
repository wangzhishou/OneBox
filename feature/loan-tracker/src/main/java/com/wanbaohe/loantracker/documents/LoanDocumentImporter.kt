package com.wanbaohe.loantracker.documents

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LoanDocumentImportResult(
    val extraction: LoanDocumentExtraction,
    val installments: List<LoanDatedInstallment>,
    val warnings: List<String>,
    val pageCount: Int,
)

object LoanDocumentImporter {
    suspend fun read(context: Context, uri: Uri): LoanDocumentImportResult = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= 50 * 1024 * 1024) { "PDF exceeds the 50 MB import limit." }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: throw IllegalArgumentException("Could not read the selected PDF. Please choose it again.")
        require(bytes.size >= 8 && bytes.copyOfRange(0, 5).toString(Charsets.US_ASCII).startsWith("%PDF-")) {
            "This file is not a readable PDF."
        }
        PDFBoxResourceLoader.init(context.applicationContext)
        val (extractedText, pageCount) = PDDocument.load(bytes).use { document ->
            require(!document.isEncrypted) { "Password-protected PDFs are not supported. Choose an unlocked PDF." }
            require(document.numberOfPages in 1..300) { "The PDF has an unsupported page count." }
            PDFTextStripper().apply { setSortByPosition(true) }.getText(document) to document.numberOfPages
        }
        require(extractedText.length <= 3 * 1024 * 1024) { "The extracted PDF text exceeds the supported import size." }
        require(!LoanPdfTextQuality.needsOcr(extractedText)) {
            "This PDF appears to be scanned or does not contain readable loan schedule text. Select a text-searchable lender PDF."
        }
        val extraction = LoanDocumentParser.parse(extractedText)
        require(extraction.principal != null || extraction.scheduleRows.isNotEmpty()) {
            "No loan principal or repayment schedule could be extracted from this PDF."
        }
        val mapped = LoanDocumentScheduleMapper.map(extraction.scheduleRows, extraction.repaymentStartDate)
        val warnings = extraction.warnings.toMutableList()
        if (extraction.scheduleRows.isNotEmpty() && mapped.size != extraction.scheduleRows.size) {
            warnings += "Repayment rows were found, but reliable installment dates could not be mapped. Enter the first due date from the lender document."
        }
        if (mapped.isNotEmpty()) {
            val rows = extraction.scheduleRows.map { row ->
                FinancialScheduleRow(
                    installmentNumber = row.installmentNumber,
                    dueDate = row.dueDate,
                    openingBalance = row.openingPrincipal,
                    installmentAmount = row.installment,
                    principal = row.principal,
                    interest = row.interest,
                    closingBalance = row.closingPrincipal,
                )
            }
            val validation = LoanFinancialValidator.validate(
                rows = rows,
                declaredTenure = extraction.tenureMonths,
                declaredPrincipal = extraction.principal,
                declaredInterest = extraction.totalInterest,
                declaredRepayment = extraction.declaredTotalRepayment.takeUnless { extraction.illustrativeSchedule },
                processingFee = extraction.processingFee,
            )
            require(validation.accepted) {
                "PDF schedule failed exact financial reconciliation. Nothing was imported: " + validation.errors.joinToString(" ")
            }
            warnings += validation.warnings
            if (extraction.illustrativeSchedule && extraction.declaredTotalRepayment != null) {
                val scheduleTotal = LoanMoney.sumPaise(extraction.scheduleRows.map { it.installment })
                if (scheduleTotal != extraction.declaredTotalRepayment) {
                    warnings += "Illustrative schedule instalments total " + LoanMoney.formatPaise(scheduleTotal) +
                        ", while the KFS declares " + LoanMoney.formatPaise(extraction.declaredTotalRepayment) +
                        ". Both source figures are preserved; this is not a verified final repayment schedule."
                }
            }
        }
        LoanDocumentImportResult(
            extraction = extraction,
            installments = mapped,
            warnings = warnings.distinct(),
            pageCount = pageCount,
        )
    }
}
