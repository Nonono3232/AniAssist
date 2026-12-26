package ph.aniassist.data
import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity data class Farm(@PrimaryKey val id: Int = 1, val municipality: String = "Nueva Ecija", val elevationM: String = "", val soil: String = "", val water: String = "Irrigated")
@Entity data class Parcel(@PrimaryKey(autoGenerate = true) val id: Long = 0, val farmId: Int = 1, val coords: String = "", val areaHa: Double = 1.0)
@Entity data class Diagnosis(@PrimaryKey(autoGenerate = true) val id: Long = 0, val path: String, val note: String, val status: String = "PENDING", val result: String = "")
@Entity data class InputItem(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val price: String, val store: String, val inStock: Boolean = true)
@Entity data class FertSchedule(@PrimaryKey(autoGenerate = true) val id: Long = 0, val epochDay: Long, val dat: Int, val product: String, val kg: Double, val method: String, val actual: String = "")
@Entity data class MarketNote(@PrimaryKey(autoGenerate = true) val id: Long = 0, val text: String, val epochDay: Long)

@Dao interface AppDao {
    @Query("SELECT * FROM Farm WHERE id=1") fun farm(): Flow<Farm?>
    @Upsert suspend fun save(f: Farm)
    @Upsert suspend fun save(p: Parcel)
    @Query("SELECT * FROM Diagnosis ORDER BY id DESC LIMIT 20") fun diagnoses(): Flow<List<Diagnosis>>
    @Query("SELECT * FROM Diagnosis WHERE status='PENDING'") suspend fun pending(): List<Diagnosis>
    @Upsert suspend fun save(d: Diagnosis)
    @Query("SELECT * FROM InputItem ORDER BY name") fun inputs(): Flow<List<InputItem>>
    @Query("SELECT * FROM InputItem") suspend fun stock(): List<InputItem>
    @Upsert suspend fun save(i: InputItem)
    @Delete suspend fun delete(i: InputItem)
    @Query("SELECT * FROM FertSchedule ORDER BY epochDay") fun schedule(): Flow<List<FertSchedule>>
    @Upsert suspend fun save(s: FertSchedule): Long
    @Query("SELECT * FROM MarketNote ORDER BY id DESC") fun notes(): Flow<List<MarketNote>>
    @Upsert suspend fun save(n: MarketNote)
}
@Database(entities = [Farm::class, Parcel::class, Diagnosis::class, InputItem::class, FertSchedule::class, MarketNote::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AppDao
    companion object {
        @Volatile private var db: AppDb? = null
        fun get(c: Context) = db ?: synchronized(this) {
            db ?: Room.databaseBuilder(c.applicationContext, AppDb::class.java, "ani.db").build().also { db = it }
        }
    }
}
