package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.domain.engine.ActiveBoardSnapshot
import com.example.domain.engine.DailyRecord
import com.example.domain.engine.LevelRecord
import com.example.domain.engine.PourMove
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "level_records")
data class LevelRecordEntity(
    @PrimaryKey val levelNumber: Int,
    val bestMoves: Int,
    val moveTarget: Int,
    val stars: Int,
    val completedAt: String
)

@Entity(tableName = "daily_records")
data class DailyRecordEntity(
    @PrimaryKey val dateKey: String,
    val moves: Int,
    val moveTarget: Int,
    val completedAt: String
)

@Entity(tableName = "active_board")
data class ActiveBoardEntity(
    @PrimaryKey val id: Int = 1,
    val levelId: String,
    val levelNumber: Int,
    val initialBottlesJson: String,
    val bottlesJson: String,
    val historyJson: String,
    val moves: Int,
    val extraTubesUsed: Int,
    val savedAt: String
)

@Dao
interface LevelRecordDao {
    @Query("SELECT * FROM level_records ORDER BY levelNumber ASC")
    fun observeAll(): Flow<List<LevelRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: LevelRecordEntity)

    @Query("DELETE FROM level_records")
    suspend fun clearAll()
}

@Dao
interface DailyRecordDao {
    @Query("SELECT * FROM daily_records ORDER BY dateKey DESC")
    fun observeAll(): Flow<List<DailyRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: DailyRecordEntity)

    @Query("DELETE FROM daily_records")
    suspend fun clearAll()
}

@Dao
interface ActiveBoardDao {
    @Query("SELECT * FROM active_board WHERE id = 1")
    fun observeActive(): Flow<ActiveBoardEntity?>

    @Query("SELECT * FROM active_board WHERE id = 1")
    suspend fun getActive(): ActiveBoardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(entity: ActiveBoardEntity)

    @Query("DELETE FROM active_board")
    suspend fun clear()
}

@Database(
    entities = [LevelRecordEntity::class, DailyRecordEntity::class, ActiveBoardEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PourlyDatabase : RoomDatabase() {
    abstract fun levelRecordDao(): LevelRecordDao
    abstract fun dailyRecordDao(): DailyRecordDao
    abstract fun activeBoardDao(): ActiveBoardDao

    companion object {
        @Volatile
        private var INSTANCE: PourlyDatabase? = null

        fun getInstance(context: Context): PourlyDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PourlyDatabase::class.java,
                    "pourly_offline.db"
                ).build().also { INSTANCE = it }
            }
    }
}

object BoardJsonCodec {
    fun encodeBottles(bottles: List<List<Int>>): String {
        val outer = JSONArray()
        for (b in bottles) {
            val inner = JSONArray()
            for (c in b) inner.put(c)
            outer.put(inner)
        }
        return outer.toString()
    }

    fun decodeBottles(json: String): List<List<Int>> {
        val outer = JSONArray(json)
        return List(outer.length()) { i ->
            val inner = outer.getJSONArray(i)
            List(inner.length()) { j -> inner.getInt(j) }
        }
    }

    fun encodeHistory(history: List<PourMove>): String {
        val arr = JSONArray()
        for (m in history) {
            arr.put(
                JSONObject()
                    .put("f", m.from)
                    .put("t", m.to)
                    .put("c", m.color)
                    .put("a", m.amount)
            )
        }
        return arr.toString()
    }

    fun decodeHistory(json: String): List<PourMove> {
        val arr = JSONArray(json)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PourMove(o.getInt("f"), o.getInt("t"), o.optInt("c", -1), o.optInt("a", 0))
        }
    }

    fun ActiveBoardSnapshot.toEntity(): ActiveBoardEntity = ActiveBoardEntity(
        id = 1,
        levelId = levelId,
        levelNumber = levelNumber,
        initialBottlesJson = encodeBottles(initialBottles),
        bottlesJson = encodeBottles(bottles),
        historyJson = encodeHistory(history),
        moves = moves,
        extraTubesUsed = extraTubesUsed,
        savedAt = savedAt
    )

    fun ActiveBoardEntity.toModel(): ActiveBoardSnapshot = ActiveBoardSnapshot(
        levelId = levelId,
        levelNumber = levelNumber,
        initialBottles = decodeBottles(initialBottlesJson),
        bottles = decodeBottles(bottlesJson),
        history = decodeHistory(historyJson),
        moves = moves,
        extraTubesUsed = extraTubesUsed,
        savedAt = savedAt
    )

    fun LevelRecordEntity.toModel() = LevelRecord(levelNumber, bestMoves, moveTarget, stars, completedAt)
    fun LevelRecord.toEntity() = LevelRecordEntity(levelNumber, bestMoves, moveTarget, stars, completedAt)
    fun DailyRecordEntity.toModel() = DailyRecord(dateKey, moves, moveTarget, completedAt)
    fun DailyRecord.toEntity() = DailyRecordEntity(dateKey, moves, moveTarget, completedAt)
}
