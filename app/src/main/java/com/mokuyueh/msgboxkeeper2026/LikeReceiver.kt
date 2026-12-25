package com.mokuyueh.msgboxkeeper2026

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/** G6：Instagram 合併通知的「讚」按鈕：借用 IG 通知自己的「讚」送出（對最新一則按讚） */
class LikeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(EXTRA_CONVERSATION) ?: return
        val app = context.applicationContext
        val ok = LineLauncher.like(app, key)
        Toast.makeText(app, app.getString(if (ok) R.string.ig_liked else R.string.ig_like_failed), Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val EXTRA_CONVERSATION = "conversation_key"
    }
}
