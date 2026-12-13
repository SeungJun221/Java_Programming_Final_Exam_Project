package edu.kmu.campustaxi
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
@Entity(primaryKeys = ["owner", "id"])
data class HistoryRow(val owner: String, val id: String, val requestJson: String,
    val tripJson: String, val paid: Boolean = false, val savedAt: Long = 0)
@Entity
data class Pending(
    @PrimaryKey val owner: String, val id: String, val requestJson: String, val tripJson: String? = null
)
@Dao
interface TaxiDao {
    @Query("SELECT * FROM HistoryRow WHERE owner=:uid ORDER BY savedAt DESC")
    fun history(uid: String): Flow<List<HistoryRow>>
    @Query("SELECT * FROM HistoryRow WHERE owner=:uid AND id=:id")
    suspend fun find(uid: String, id: String): HistoryRow?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(row: HistoryRow)
    @Query("UPDATE HistoryRow SET paid=1 WHERE owner=:uid AND id=:id")
    suspend fun pay(uid: String, id: String)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun savePending(p: Pending)
    @Query("UPDATE Pending SET tripJson=:tripJson WHERE owner=:uid AND id=:id")
    suspend fun cacheTrip(uid: String, id: String, tripJson: String)
    @Query("SELECT * FROM Pending WHERE owner=:uid") suspend fun pending(uid: String): Pending?
    @Query("DELETE FROM Pending WHERE owner=:uid") suspend fun clearPending(uid: String)
}
val PENDING_TRIP_MIGRATION = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Pending ADD COLUMN tripJson TEXT")
    }
}

@Database(entities = [HistoryRow::class, Pending::class], version = 2, exportSchema = false)
abstract class TaxiDatabase : RoomDatabase() { abstract fun dao(): TaxiDao }
val Context.settings by preferencesDataStore("settings")
private val LARGE_TEXT = booleanPreferencesKey("large_text")
fun Context.largeText() = settings.data.map { it[LARGE_TEXT] ?: false }
suspend fun Context.saveLargeText(enabled: Boolean) {
    settings.edit { it[LARGE_TEXT] = enabled }
}
