package com.dhandrishti.app.data

import android.content.Context
import com.dhandrishti.app.data.db.AppDatabase
import com.dhandrishti.app.data.db.LedgerDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug/demo only (spec §6.4). Edits a stored payload with RAW SQL to show that the chain
 * detects it. This is the only code allowed to modify a ledger row.
 */
@Singleton
class TamperSimulator @Inject constructor(
    @ApplicationContext context: Context,
    private val db: AppDatabase,
    private val dao: LedgerDao,
) {
    /** The original row is kept in a private file, so Restore also works after an app restart. */
    private val backup = File(context.noBackupFilesDir, "tamper_original.txt")

    val canRestore: Boolean get() = backup.exists()

    /** Multiplies the recorded amount of the newest SALE by 10. Returns (seq, oldPaise, newPaise) or null. */
    suspend fun simulateEdit(): Triple<Long, Long, Long>? = withContext(Dispatchers.IO) {
        if (backup.exists()) return@withContext null // restore the previous edit first
        val target = dao.all().lastOrNull { it.type == "SALE" } ?: return@withContext null
        val m = Regex("\"amountPaise\":(\\d+)").find(target.payloadJson) ?: return@withContext null
        val old = m.groupValues[1].toLong()
        val new = old * 10
        val edited = target.payloadJson.replaceFirst(m.value, "\"amountPaise\":$new")
        if (!backup.exists()) backup.writeText("${target.seq}\n${target.payloadJson}")
        db.openHelper.writableDatabase.execSQL("UPDATE ledger SET payloadJson = ? WHERE seq = ?", arrayOf<Any>(edited, target.seq))
        Triple(target.seq, old, new)
    }

    suspend fun restore(): Boolean = withContext(Dispatchers.IO) {
        if (!backup.exists()) return@withContext false
        val (seq, json) = backup.readText().split('\n', limit = 2)
        db.openHelper.writableDatabase.execSQL("UPDATE ledger SET payloadJson = ? WHERE seq = ?", arrayOf<Any>(json, seq.toLong()))
        backup.delete()
        true
    }
}
