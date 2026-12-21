# Loan Tracker

This OneBox feature is a separate local loan and EMI tracker. It is being ported against the Loans and EMIs experience in [MoneyLog-Finance-Tracker](https://github.com/Joe-cell-ai/MoneyLog-Finance-Tracker), which is licensed under Apache-2.0. Money Notes remains a separate feature.

## Current implementation

- Loan records with lender, borrower, agreement/account identifiers, original principal, outstanding principal, EMI, annual interest rate, tenure, paid installment count, start date and next due date.
- Loan list with total outstanding, monthly commitment, repayment progress, next due date and overdue/upcoming state.
- Loan overview, estimated reducing-balance EMI schedule and manual bank-statement amount/date comparison.
- Edit and delete, installment status changes, installment rescheduling, EMI amount overrides and payment history.
- Full and partial EMI payments. Partial payments are allocated to accrued installment interest first, then principal; the installment remains partially paid until its due amount is covered.
- AES-256-GCM encrypted local file storage. The key is non-exportable in Android Keystore; ciphertext is kept in `noBackupFilesDir`.

## Calculation and storage rules

- Money is stored as integer paise.
- Monthly interest is calculated on the reducing principal balance using annual rate / 12.
- The entered outstanding principal is not silently recalculated when a loan is edited.
- A payment is rejected if it exceeds the remaining principal plus unpaid interest for that installment.
- The encrypted file is not included in Android Auto Backup. Cross-device transfer requires an explicit encrypted export/import feature.

## Compatibility and remaining parity work

This is not yet a verified one-to-one port of every MoneyLog Loan Tracker workflow. PDF statement import/OCR and exact lender schedule validation, persisted EMI reminder notifications and Paid / Yet to Pay / Overdue notification actions, MoneyLog transaction-ledger integration, legacy MoneyLog loan migration, and encrypted backup/restore still require implementation and verification. Do not treat this module as feature-complete until those paths and the full original UI/options have been audited and tested.

The MoneyLog reference repository is distributed under the Apache License 2.0. This OneBox feature is a reimplementation of its documented workflows; no MoneyLog source file is copied verbatim into this module.
