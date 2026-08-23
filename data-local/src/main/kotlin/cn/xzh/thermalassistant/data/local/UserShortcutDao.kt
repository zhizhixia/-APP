package cn.xzh.thermalassistant.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UserShortcutDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(shortcut: UserShortcutEntity)

    @Query("SELECT * FROM user_shortcuts ORDER BY favorite DESC, lastUsedAtEpochMillis DESC")
    fun observeAll(): Flow<List<UserShortcutEntity>>

    @Query("UPDATE user_shortcuts SET favorite = :favorite WHERE `key` = :key")
    suspend fun setFavorite(key: String, favorite: Boolean)

    @Query("DELETE FROM user_shortcuts WHERE `key` = :key")
    suspend fun delete(key: String)
}
