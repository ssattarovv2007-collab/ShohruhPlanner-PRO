package uz.shohruh.planner

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: String,
    val text: String,
    val plan: Int = 0,
    val done: Boolean = false,
    val actual: Int = 0
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: String,
    val amount: Long,
    val category: String,
    val product: String = "",
    val note: String = ""
)

@Entity(tableName = "limits")
data class LimitEntity(@PrimaryKey val pkg: String, val minutes: Int)

@Entity(tableName = "settings")
data class SettingEntity(@PrimaryKey val key: String, val value: String)

data class DayTotal(val day: String, val total: Long)
data class NameTotal(val name: String, val total: Long)

@Dao
interface PlannerDao {
    @Query("SELECT * FROM tasks WHERE day = :day ORDER BY id")
    fun tasks(day: String): Flow<List<TaskEntity>>
    @Insert suspend fun addTask(t: TaskEntity)
    @Update suspend fun updateTask(t: TaskEntity)
    @Delete suspend fun deleteTask(t: TaskEntity)

    @Query("SELECT day AS day, SUM(actual) AS total FROM tasks WHERE day >= :from GROUP BY day")
    fun taskTotals(from: String): Flow<List<DayTotal>>

    @Query("SELECT * FROM expenses WHERE day = :day ORDER BY id DESC")
    fun expenses(day: String): Flow<List<ExpenseEntity>>
    @Insert suspend fun addExpense(e: ExpenseEntity)
    @Delete suspend fun deleteExpense(e: ExpenseEntity)

    @Query("SELECT day AS day, SUM(amount) AS total FROM expenses WHERE day >= :from GROUP BY day")
    fun expenseDayTotals(from: String): Flow<List<DayTotal>>

    @Query("SELECT category AS name, SUM(amount) AS total FROM expenses WHERE day >= :from GROUP BY category ORDER BY total DESC")
    fun categoryTotals(from: String): Flow<List<NameTotal>>

    @Query("SELECT product AS name, SUM(amount) AS total FROM expenses WHERE day >= :from AND category = 'Oziq-ovqat' AND product != '' GROUP BY product ORDER BY total DESC")
    fun productTotals(from: String): Flow<List<NameTotal>>

    @Query("SELECT * FROM limits")
    fun limits(): Flow<List<LimitEntity>>
    @Query("SELECT minutes FROM limits WHERE pkg = :pkg")
    suspend fun limitFor(pkg: String): Int?
    @Upsert suspend fun setLimit(l: LimitEntity)
    @Query("DELETE FROM limits WHERE pkg = :pkg")
    suspend fun removeLimit(pkg: String)

    @Query("SELECT value FROM settings WHERE key = :key")
    fun setting(key: String): Flow<String?>
    @Upsert suspend fun putSetting(s: SettingEntity)
}

@Database(
    entities = [TaskEntity::class, ExpenseEntity::class, LimitEntity::class, SettingEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): PlannerDao

    companion object {
        @Volatile private var instance: AppDb? = null
        fun get(ctx: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "planner.db")
                .fallbackToDestructiveMigration()
                .build().also { instance = it }
        }
    }
}
