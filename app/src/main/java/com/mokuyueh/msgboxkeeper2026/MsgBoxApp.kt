package com.mokuyueh.msgboxkeeper2026

import android.app.Application
import com.mokuyueh.msgboxkeeper2026.data.KeepStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MsgBoxApp : Application() {
    companion object {
        /** 沒有 Context 可用的地方（例如解析通知）取文字資源用 */
        @Volatile var instance: MsgBoxApp? = null
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        MergedNotifier.createChannel(this)
        CallMonitor.createChannel(this)
        DelaySender.createChannel(this)
        // 延遲發送：錯過的立刻處理，還沒到的重新排定（重新開機後鬧鐘會被清掉）
        DelaySender.recover(this)
        com.mokuyueh.msgboxkeeper2026.data.LineThemeStore.init(this)
        // 第一個測試版用的資料庫，已不再使用
        deleteDatabase("line_notifications.db")
        // 1.1.7：舊版存在 APP 裡的收藏檔案，搬到手機的 MsgBoxKeeper 資料夾（相簿與檔案管理員看得到）
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            // 1.1.10：收藏的預設開關（有內容的維持開啟）＋分享選單的「存到收藏」
            runCatching { KeepStore.decideDefault(this@MsgBoxApp) }
            runCatching { KeepStore.moveCopiedToPublic(this@MsgBoxApp) }
        }
    }
}
