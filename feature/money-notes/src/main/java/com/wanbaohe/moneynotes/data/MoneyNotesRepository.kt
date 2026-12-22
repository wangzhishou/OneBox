package com.wanbaohe.moneynotes.data

import com.wanbaohe.moneynotes.domain.MoneyNote
import com.wanbaohe.moneynotes.domain.MoneyNotePayment
import com.wanbaohe.moneynotes.domain.MoneyNotesInterest
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MoneyNotesRepository @Inject constructor(
    private val store: EncryptedMoneyNotesStore,
) {
    @Synchronized
    fun getAll(): List<MoneyNote> = store.load()

    @Synchronized
    fun exportEncryptedBackup(passphrase: CharArray): ByteArray = store.exportEncryptedBackup(passphrase)

    @Synchronized
    fun importEncryptedBackup(bytes: ByteArray, passphrase: CharArray) {
        val restored = store.decryptEncryptedBackup(bytes, passphrase)
        require(restored.map { it.id }.distinct().size == restored.size) {
            "Backup contains duplicate Money Note IDs and cannot be restored."
        }
        restored.forEach { MoneyNotesInterest.validateLedger(it) }
        store.save(restored)
    }

    @Synchronized
    fun upsert(note: MoneyNote) {
        MoneyNotesInterest.validateLedger(note)
        val current = store.load().toMutableList()
        val index = current.indexOfFirst { it.id == note.id }
        if (index < 0) current += note else current[index] = note
        store.save(current)
    }

    @Synchronized
    fun delete(noteId: String) {
        store.save(store.load().filterNot { it.id == noteId })
    }

    @Synchronized
    fun recordPayment(
        noteId: String,
        payment: MoneyNotePayment,
        today: LocalDate = LocalDate.now(),
    ) {
        val current = store.load().toMutableList()
        val index = current.indexOfFirst { it.id == noteId }
        require(index >= 0) { "Money Note not found" }
        val note = current[index]
        MoneyNotesInterest.validatePayment(note, payment, today)
        current[index] = note.copy(payments = note.payments + payment)
        store.save(current)
    }
}
