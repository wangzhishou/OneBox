/*
 * Reimplemented/ported from MoneyLog-Finance-Tracker.
 * Original project license: Apache License 2.0.
 * Source: https://github.com/Joe-cell-ai/MoneyLog-Finance-Tracker
 */
package com.wanbaohe.loantracker.documents

/**
 * Scores selectable PDF text for loan-document usefulness. OCR is reserved for scanned
 * pages and sparse pages that contain loan or repayment-schedule evidence.
 */
internal object LoanPdfTextQuality {
    private val loanLabels = Regex(
        """\b(?:loan\s+amount|amount\s+financed|principal\s+amount|emi|epi|equated\s+monthly|interest\s+rate|tenure|loan\s+term|borrower|applicant|repayment\s+schedule|install?ment\s+no|opening\s+principal|closing\s+principal|agreement\s+number|outstanding\s+principal)\b""",
        RegexOption.IGNORE_CASE
    )
    private val numberedFinancialRow = Regex(
        """^\s*\d{1,3}\s+.*\d[0-9,]*(?:\.[0-9]{1,2})?.*\d[0-9,]*(?:\.[0-9]{1,2})?.*$"""
    )

    fun score(text: String): Int {
        if (text.isBlank()) return 0
        val labels = loanLabels.findAll(text).count()
        val rows = text.lineSequence().count { numberedFinancialRow.matches(it) }
        return labels * 10 + rows * 4 + (text.length / 500).coerceAtMost(4)
    }

    fun needsOcr(text: String): Boolean {
        val normalized = text.trim()
        if (normalized.length < 24) return true
        if (score(normalized) >= 20) return false
        // Avoid OCR on cover, footer, terms and contact pages. OCR sparse selectable
        // text only when it has loan context and a financial value/date signal.
        val hasLoanContext = loanLabels.containsMatchIn(normalized)
        val hasFinancialSignal = Regex(
            """(?:₹|\bINR\b|\bRs\.?\s*\d|\d{3,}(?:,\d{3})*(?:\.\d{1,2})?|\b\d{1,2}[-/]\d{1,2}[-/]\d{2,4}\b)""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(normalized)
        val hasScheduleCue = Regex(
            """\b(?:repayment|amortization|install?ment)\s+(?:schedule|details|table)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(normalized)
        return hasLoanContext && (hasFinancialSignal || hasScheduleCue)
    }

    /** Prefer the source with stronger financial structure; ties retain selectable PDF text. */
    fun chooseBest(selectableText: String, recognizedText: String): String =
        if (score(recognizedText) > score(selectableText)) recognizedText else selectableText
}
