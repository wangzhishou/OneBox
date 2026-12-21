# Finance AI Tools

Registers the `money_notes` and `loan_tracker` tools in OneBox's Hilt AgentTool map.

## Privacy and approval

- No repository data is read before the user approves a summary request.
- Every write action (add, edit, payment, status change or delete) requires a separate interactive confirmation.
- Confirmation text identifies the operation and states when financial data/result text will be shared with the current AI model.
- Declining or dismissing confirmation performs no read/write.
- Tool implementations call only local repositories. They do not call network services.
- Money Notes and Loan Tracker repositories persist encrypted local records; backup export/import is passphrase encrypted.

## Tool actions

- `money_notes`: summary, add_note, edit_note, record_payment, delete_note.
- `loan_tracker`: summary, add_loan, edit_loan, record_emi_payment, update_installment_status, delete_loan.

The tools are marked sensitive and interactive, are not injected into the first prompt by default, and are discoverable through OneBox's tool discovery flow.
