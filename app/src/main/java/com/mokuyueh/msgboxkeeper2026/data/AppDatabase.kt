package com.mokuyueh.msgboxkeeper2026.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MessageEntity::class, ConversationSettings::class, NotiLogEntity::class, ScheduledMessage::class],
    version = 11,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun messageDao(): MessageDao
    abstract fun notiLogDao(): NotiLogDao
    abstract fun scheduledDao(): ScheduledDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        /** 0.3 → 0.4：加上「訊息編號」與「貼圖網址」兩個欄位，舊記錄保留 */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN messageId TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN stickerUrl TEXT")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_messages_sourceApp_messageId " +
                        "ON messages (sourceApp, messageId)"
                )
            }
        }

        /** 0.4 → 0.5：首頁移除標記＋聊天室設定（釘選、靜音、隱藏、已讀），舊記錄保留且視為已讀 */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN hiddenFromHome INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS conversation_settings (" +
                        "conversationKey TEXT NOT NULL, " +
                        "pinned INTEGER NOT NULL DEFAULT 0, " +
                        "muted INTEGER NOT NULL DEFAULT 0, " +
                        "hidden INTEGER NOT NULL DEFAULT 0, " +
                        "lastReadAt INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(conversationKey))"
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO conversation_settings (conversationKey, lastReadAt) " +
                        "SELECT DISTINCT conversationKey, CAST(strftime('%s','now') AS INTEGER) * 1000 FROM messages"
                )
            }
        }

        /** 0.6.0 → 0.6.1：公告、自己的回覆 */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN announcedAt INTEGER")
                db.execSQL("ALTER TABLE messages ADD COLUMN fromMe INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** 1.1.5 → 1.1.6：附件（傳圖片、收藏）與收藏的來源 */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN attachments TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN sourceLabel TEXT")
            }
        }

        /** 1.1.8 → 1.1.9：聊天室「標示為未讀」 */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE conversation_settings ADD COLUMN markedUnread INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** 1.1.9 → 1.1.10：開發者模式的通知記錄（另一張表，舊資料不受影響） */
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `noti_log` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`pkg` TEXT NOT NULL, `appLabel` TEXT NOT NULL, `postTime` INTEGER NOT NULL, `sbnKey` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, `text` TEXT NOT NULL, `channelId` TEXT, `ongoing` INTEGER NOT NULL, " +
                        "`dump` TEXT NOT NULL, `iconFile` TEXT)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_noti_log_postTime` ON `noti_log` (`postTime`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_noti_log_pkg` ON `noti_log` (`pkg`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_noti_log_sbnKey` ON `noti_log` (`sbnKey`)")
            }
        }

        /** 1.1.10 → 1.1.11：通知記錄加上「內容時間」（避免漏記內容相同的新通知）＋延遲發送 */
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `noti_log` ADD COLUMN `msgTime` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `scheduled_msg` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`conversationKey` TEXT NOT NULL, `conversationTitle` TEXT NOT NULL, `text` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `sendAt` INTEGER NOT NULL, `status` INTEGER NOT NULL, " +
                        "`doneAt` INTEGER, `reason` TEXT)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_scheduled_msg_conversationKey` ON `scheduled_msg` (`conversationKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_scheduled_msg_status` ON `scheduled_msg` (`status`)")
            }
        }

        /** 1.1.11 → 1.1.12：聊天室輸入草稿（訊息分頁鉛筆提示） */
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `conversation_settings` ADD COLUMN `inputDraft` TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 1.1.12：通知記錄的大圖（BigPictureStyle）檔名 */
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `noti_log` ADD COLUMN `bigPictureFile` TEXT")
            }
        }

        /** 1.4.6：每個聊天室的「原通知」開關；原本關閉提醒的聊天室，LINE 的通知也會移除，所以換算成兩個都關 */
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `conversation_settings` ADD COLUMN `sourceNotif` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `conversation_settings` SET `sourceNotif` = 2 WHERE `muted` = 1")
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "msgbox.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11).build().also { instance = it }
            }
    }
}
