# Money Notes

Money Notes is a local personal borrowing/lending ledger for OneBox.

## Current implementation

- Separate feature module: `:feature:money-notes`.
- Borrowed (Pay) and lent (Collect) records.
- All, Pay, Collect and History tabs.
- Person, loan type, principal, annual interest rate, start date and description.
- Daily simple interest on the remaining principal; annual rates are basis points.
- Interest-only, principal-only and combined repayments (interest is allocated first).
- Dated payment history, details, edit and delete confirmation.
- Encrypted local persistence using AES-256-GCM.
- Encryption key generated and held by Android Keystore.
- Ciphertext stored in `noBackupFilesDir`; it is not included in Android Auto Backup.
- OneBox navigation catalog registration under Money Notes / money_notes / loans.

## Financial calculation rules

- Money is represented as integer paise.
- Annual rate: 150 basis points means 1.50%.
- Daily simple interest = remaining principal paise × annual basis points / (10,000 × 365).
- The loan start date and the as-of date are excluded from accrual.
- Payments are applied chronologically.
- BOTH allocates to accrued interest before principal.
- No EMI or amortization schedule is used.

## Security and backup limitations

Records are encrypted at rest in app-private storage. The AES key is non-exportable in Android Keystore. The encrypted file is intentionally kept in `noBackupFilesDir`, so Android backup/restore does not copy it to another device. Uninstalling the app removes the local data and key.

A user-controlled encrypted export/import flow with a separate passphrase is not part of this initial implementation. Do not promise cross-device backup until that feature is implemented and tested. Financial data must not be passed to a remote AI model without explicit user consent.

## Not yet implemented

- Monthly Gold Loan interest reminders.
- Encrypted passphrase-based export/import.
- AI tools for querying or changing financial records. Write tools must use OneBox interactive confirmation before any mutation.
- Automated instrumentation tests for encryption, process restart, backup exclusion and UI workflows.

## Source attribution

The financial model and daily simple-interest behaviour are ported from Joe-cell-ai/MoneyLog-Finance-Tracker, licensed under Apache License 2.0. The MoneyLog project copyright and license terms remain applicable to the portions derived from it. OneBox's existing Apache-2.0 license and notices remain intact.
