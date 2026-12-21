# Loan Tracker

Loan Tracker is a separate OneBox feature ported against the Loans and EMIs workflows in [MoneyLog-Finance-Tracker](https://github.com/Joe-cell-ai/MoneyLog-Finance-Tracker). Money Notes remains a separate feature.

## Implemented functionality

- Loan records with lender, borrower, agreement/account identifiers, original principal, outstanding principal, EMI, annual interest rate, tenure, paid installment count, start/next due dates and statement balance/date.
- Loan list totals, monthly commitment, repayment progress, next due date and overdue/upcoming/partial status.
- Loan overview, estimated reducing-balance EMI schedule, year filters and manual bank-statement amount/date comparison.
- Lender PDF import from both Add Loan and Bank Verify screens.
- PDFBox text extraction plus OneBox on-device OCR for scanned pages, with a 50 MB file limit, page-count limit, text-quality scoring, financial reconciliation, warnings and explicit user review.
- Exact lender schedule rows, dates, opening/closing principal, principal, interest, per-row rate and illustrative-schedule warning preservation.
- Edit/delete, installment status changes, rescheduling, EMI amount overrides and dated payment history.
- Full and partial EMI payments. Payments are allocated to accrued installment interest first, then principal; partial payments retain the unpaid balance.
- Monthly local EMI reminders with Paid, Yet to Pay, Overdue and follow-up actions; reminders can be disabled per loan.
- Passphrase-encrypted backup export/import. Import validates the complete backup before replacing existing records.
- OneBox AI tool `loan_tracker` supports summary, add, edit, EMI payment recording, installment status updates and delete. Every read and write waits for an explicit interactive approval; loan data is shared with the current AI model only after the user approves.
- AES-256-GCM encrypted local file storage. The key is non-exportable in Android Keystore; ciphertext is kept in `noBackupFilesDir`.

## Calculation and storage rules

- Money is stored as integer paise.
- Estimated monthly interest uses annual rate / 12 on the reducing principal balance.
- Exact lender document schedule figures are preserved rather than silently replaced by an EMI estimate.
- The entered or statement-derived outstanding principal is not silently recalculated when loan terms are edited.
- Partial payments allocate interest first, then principal.
- Local app data is encrypted with an Android Keystore key. Encrypted backup files use PBKDF2-HMAC-SHA256 (310,000 iterations) and AES-256-GCM with a user passphrase. The passphrase is never stored.
- The local encrypted store is excluded from Android Auto Backup. Cross-device transfer uses the passphrase-encrypted backup.

## Remaining parity verification

The feature is integrated and substantial source functionality is ported, but it is **not yet certified as a pixel-perfect, one-to-one match**. The complete original UI/options and every lender-specific edge case still require side-by-side verification. MoneyLog transaction-ledger integration and migration of pre-existing MoneyLog loan records are not included. Build and unit-test results must be checked before treating the feature as complete.

Selected PDF parser, schedule mapper, financial validator, money formatting, paid-installment policy, PDF text-quality utilities and corresponding unit tests are ported from MoneyLog under Apache License 2.0. Attribution and the full license are preserved in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) and [LICENSE-MONEYLOG-APACHE-2.0.txt](LICENSE-MONEYLOG-APACHE-2.0.txt).
