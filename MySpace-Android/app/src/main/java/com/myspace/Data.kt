package com.myspace

import android.app.Application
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

@Database(entities = [Note::class, Txn::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun notes(): NoteDao
    abstract fun txns(): TxnDao
}

class AppVm(app: Application) : AndroidViewModel(app) {
    private val db = Room.databaseBuilder(app, AppDb::class.java, "myspace.db").build()
    val notes = db.notes().observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val txns = db.txns().observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun saveNote(n: Note) = viewModelScope.launch { db.notes().upsert(n.copy(updatedAt = System.currentTimeMillis())) }
    fun deleteNote(id: String) = viewModelScope.launch { db.notes().delete(id) }
    fun saveTxn(t: Txn) = viewModelScope.launch { db.txns().upsert(t) }
    fun deleteTxn(id: String) = viewModelScope.launch { db.txns().delete(id) }
}
