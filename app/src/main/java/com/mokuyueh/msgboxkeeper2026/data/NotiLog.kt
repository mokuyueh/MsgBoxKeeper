package com.mokuyueh.msgboxkeeper2026.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * 開發者模式的「通知記錄」：所有 APP 的通知（和一般聊天記錄分開存放，不會出現在首頁與訊息頁）。
 * dump＝偵錯資訊用的完整原始資料（文字）。
 */
@Entity(
    tableName = "noti_log",
    indices = [Index("postTime"), Index("pkg"), Index("sbnKey")]
)
data class NotiLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pkg: String,
    val appLabel: String,
    val postTime: Long,
    /** 系統給這則通知的識別碼；同一則通知更新時不變 */
    val sbnKey: String,
    val title: String,
    val text: String,
    val channelId: String?,
    val ongoing: Boolean,
    val dump: String,
    /** 通知右側大圖（頭貼）存成的檔名，在 files/notilog/ 底下 */
    val iconFile: String?,
    /** 展開時顯示的大圖（BigPictureStyle）存成的檔名，在 files/notilog/ 底下 */
    val bigPictureFile: String? = null,
    /** 這則內容本身的時間（對話格式取最後一則訊息的時間，否則用通知的 when）；用來分辨「同一則重新顯示」與「內容相同的新一則」 */
    @ColumnInfo(defaultValue = "0") val msgTime: Long = 0
)

@Dao
interface NotiLogDao {
    @Query("SELECT * FROM noti_log ORDER BY postTime DESC, id DESC")
    fun observeAll(): Flow<List<NotiLogEntity>>

    @Query("SELECT * FROM noti_log WHERE id = :id")
    suspend fun getById(id: Long): NotiLogEntity?

    @Query("SELECT * FROM noti_log WHERE sbnKey = :key ORDER BY postTime DESC, id DESC LIMIT 1")
    suspend fun latestByKey(key: String): NotiLogEntity?

    @Insert
    suspend fun insert(item: NotiLogEntity): Long

    /** 備份：全部記錄（由舊到新） */
    @Query("SELECT * FROM noti_log ORDER BY postTime ASC, id ASC")
    suspend fun allForBackup(): List<NotiLogEntity>

    /** 還原：整批寫入 */
    @Insert
    suspend fun insertAll(items: List<NotiLogEntity>)

    @Query("UPDATE noti_log SET postTime = :time, title = :title, text = :text, dump = :dump, iconFile = :iconFile, bigPictureFile = :bigPictureFile, msgTime = :msgTime WHERE id = :id")
    suspend fun replace(id: Long, time: Long, title: String, text: String, dump: String, iconFile: String?, bigPictureFile: String?, msgTime: Long)

    /** N1：只更新偵錯內容（補記通知的後續更新） */
    @Query("UPDATE noti_log SET dump = :dump WHERE id = :id")
    suspend fun updateDump(id: Long, dump: String)

    @Query("SELECT iconFile FROM noti_log WHERE postTime < :before AND iconFile IS NOT NULL")
    suspend fun iconsOlderThan(before: Long): List<String>

    @Query("SELECT bigPictureFile FROM noti_log WHERE postTime < :before AND bigPictureFile IS NOT NULL")
    suspend fun bigPicsOlderThan(before: Long): List<String>

    @Query("DELETE FROM noti_log WHERE postTime < :before")
    suspend fun deleteOlderThan(before: Long)

    @Query("DELETE FROM noti_log WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM noti_log")
    suspend fun deleteAll()

    @Query("SELECT iconFile FROM noti_log WHERE pkg = :pkg AND iconFile IS NOT NULL")
    suspend fun iconsOfApp(pkg: String): List<String>

    @Query("SELECT bigPictureFile FROM noti_log WHERE pkg = :pkg AND bigPictureFile IS NOT NULL")
    suspend fun bigPicsOfApp(pkg: String): List<String>

    @Query("DELETE FROM noti_log WHERE pkg = :pkg")
    suspend fun deleteApp(pkg: String)

    /** 管理 APP：每個 APP 的名稱、則數、最近一則的時間 */
    @Query("SELECT pkg, MAX(appLabel) AS appLabel, COUNT(*) AS count, MAX(postTime) AS lastTime FROM noti_log GROUP BY pkg ORDER BY lastTime DESC")
    fun observeApps(): Flow<List<NotiLogApp>>

    @Query("SELECT COUNT(*) FROM noti_log")
    fun observeCount(): Flow<Int>
}

/** 管理 APP 列表的一列 */
data class NotiLogApp(val pkg: String, val appLabel: String, val count: Int, val lastTime: Long)
