package com.myspace

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String = "", val body: String = "", val color: Int = 0,
    val pinned: Boolean = false, val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** amount is stored in poisha (1 taka = 100) to avoid floating point errors. */
@Entity(tableName = "transactions")
data class Txn(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val type: String, val title: String, val amount: Long, val category: String,
    val date: Long = System.currentTimeMillis()
)

/** priority: 0 low, 1 medium, 2 high. reminderMin: -1 none, 0 at time, N minutes before. repeat: none/daily/weekly/monthly */
@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String, val description: String = "", val dueAt: Long, val priority: Int = 1,
    val category: String = "", val reminderMin: Int = -1, val repeat: String = "none",
    val done: Boolean = false, val completedAt: Long? = null, val createdAt: Long = System.currentTimeMillis()
)

/** kind: "receivable" (money others owe me) or "payable" (money I owe). */
@Entity(tableName = "debts")
data class Debt(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val kind: String, val person: String, val amount: Long, val dueAt: Long? = null,
    val note: String = "", val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "debt_payments")
data class DebtPayment(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val debtId: String, val amount: Long, val date: Long = System.currentTimeMillis()
)

@Dao interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAt DESC") fun observe(): Flow<List<Note>>
    @Upsert suspend fun upsert(n: Note)
    @Query("DELETE FROM notes WHERE id = :id") suspend fun delete(id: String)
}

@Dao interface TxnDao {
    @Query("SELECT * FROM transactions ORDER BY date DESC") fun observe(): Flow<List<Txn>>
    @Upsert suspend fun upsert(t: Txn)
    @Query("DELETE FROM transactions WHERE id = :id") suspend fun delete(id: String)
}

@Dao interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY done ASC, dueAt ASC") fun observe(): Flow<List<Task>>
    @Query("SELECT * FROM tasks WHERE id = :id") suspend fun get(id: String): Task?
    @Query("SELECT * FROM tasks WHERE done = 0") suspend fun pending(): List<Task>
    @Upsert suspend fun upsert(t: Task)
    @Query("DELETE FROM tasks WHERE id = :id") suspend fun delete(id: String)
}

@Dao interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY createdAt DESC") fun observe(): Flow<List<Debt>>
    @Query("SELECT * FROM debt_payments ORDER BY date DESC") fun observePayments(): Flow<List<DebtPayment>>
    @Upsert suspend fun upsert(d: Debt)
    @Upsert suspend fun upsertPayment(p: DebtPayment)
    @Query("DELETE FROM debts WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM debt_payments WHERE debtId = :id") suspend fun deletePayments(id: String)
}

@Database(entities = [Note::class, Txn::class, Task::class, Debt::class, DebtPayment::class], version = 2, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun notes(): NoteDao
    abstract fun txns(): TxnDao
    abstract fun tasks(): TaskDao
    abstract fun debts(): DebtDao

    companion object {
        @Volatile private var inst: AppDb? = null
        fun get(c: Context): AppDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, AppDb::class.java, "myspace.db")
                .fallbackToDestructiveMigration().build().also { inst = it }
        }
    }
}

class AppVm(private val app: Application) : AndroidViewModel(app) {
    private val db = AppDb.get(app)
    private fun <T> Flow<T>.keep(init: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), init)
    val notes = db.notes().observe().keep(emptyList())
    val txns = db.txns().observe().keep(emptyList())
    val tasks = db.tasks().observe().keep(emptyList())
    val debts = db.debts().observe().keep(emptyList())
    val payments = db.debts().observePayments().keep(emptyList())

    fun saveNote(n: Note) = viewModelScope.launch { db.notes().upsert(n.copy(updatedAt = System.currentTimeMillis())) }
    fun deleteNote(id: String) = viewModelScope.launch { db.notes().delete(id) }
    fun saveTxn(t: Txn) = viewModelScope.launch { db.txns().upsert(t) }
    fun deleteTxn(id: String) = viewModelScope.launch { db.txns().delete(id) }

    fun saveTask(t: Task) = viewModelScope.launch { db.tasks().upsert(t); Reminders.schedule(app, t) }
    fun deleteTask(id: String) = viewModelScope.launch { db.tasks().delete(id); Reminders.cancel(app, id) }
    fun toggleTask(t: Task) = viewModelScope.launch {
        if (t.done) { val u = t.copy(done = false, completedAt = null); db.tasks().upsert(u); Reminders.schedule(app, u) }
        else Reminders.complete(app, db.tasks(), t)
    }

    fun saveDebt(d: Debt) = viewModelScope.launch { db.debts().upsert(d) }
    fun addPayment(p: DebtPayment) = viewModelScope.launch { db.debts().upsertPayment(p) }
    fun deleteDebt(id: String) = viewModelScope.launch {
        db.withTransaction { db.debts().deletePayments(id); db.debts().delete(id) }
    }
}
