package com.mokuyueh.msgboxkeeper2026.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.NotificationLogger
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.AppSettings
import com.mokuyueh.msgboxkeeper2026.data.BackupManager
import com.mokuyueh.msgboxkeeper2026.data.KeepStore
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import kotlinx.coroutines.launch

/** 一個動作項目；不能用的時候變淡、點了沒反應 */
@Composable
private fun ActionItem(title: String, desc: String, enabled: Boolean = true, icon: Painter? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    BlockItem(
        modifier = modifier.clickable(enabled = enabled, onClick = onClick).alpha(if (enabled) 1f else 0.38f),
        leadingContent = if (icon != null) ({ Icon(icon, contentDescription = null) }) else null,
        headlineContent = { Text(title) },
        supportingContent = { Text(desc) }
    )
}

/** 設定 → 備份與還原（1.4.6）：聊天室、通知記錄兩組 */
@Composable
fun BackupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { SettingsRepository(context) }
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val pendingRestore by BackupResultBus.pendingRestore.collectAsStateWithLifecycle()

    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) BackupResultBus.scope.launch {
            BackupResultBus.start(restore = false, fraction = 0f)
            runCatching { BackupManager.export(context, uri) { f -> BackupResultBus.progress.value = BackupProgress(false, f) } }
                .onSuccess { BackupResultBus.finish(context, BackupResult(true, context.getString(R.string.backup_done, it))) }
                .onFailure { BackupResultBus.finish(context, BackupResult(false, context.getString(R.string.backup_failed), errorDetail(it))) }
        }
    }
    val pickBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) BackupResultBus.scope.launch {
            // 讀取備份檔也可能要一點時間
            BackupResultBus.start(restore = true)
            runCatching { BackupManager.read(context, uri) }
                .onSuccess { BackupResultBus.progress.value = null; BackupResultBus.pendingRestore.value = it }
                .onFailure { BackupResultBus.finish(context, BackupResult(false, context.getString(R.string.restore_failed), errorDetail(it), restore = true)) }
        }
    }
    val exportNoti = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) BackupResultBus.scope.launch {
            BackupResultBus.start(restore = false)
            val r = runCatching { BackupManager.exportNotiLog(context, uri) }
            BackupResultBus.finish(context, r.fold(
                { BackupResult(true, context.getString(R.string.notilog_backup_done, it)) },
                { BackupResult(false, context.getString(R.string.notilog_backup_failed), errorDetail(it)) }))
        }
    }
    val importNoti = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) BackupResultBus.scope.launch {
            BackupResultBus.start(restore = true)
            val r = runCatching { BackupManager.restoreNotiLog(context, uri) }
            BackupResultBus.finish(context, r.fold(
                { BackupResult(true, context.getString(R.string.notilog_restored, it), restore = true) },
                { BackupResult(false, context.getString(R.string.notilog_restore_failed), errorDetail(it), restore = true) }))
        }
    }
    val chatPrefix = stringResource(R.string.backup_file_prefix)
    val notiPrefix = stringResource(R.string.notilog_backup_prefix)

    SettingsPage(stringResource(R.string.notilog_backup_section), onBack) {
        BlockHeader(stringResource(R.string.data_group_chats))
        BlockGroup {
            ActionItem(
                stringResource(R.string.backup_create), stringResource(R.string.backup_create_desc),
                modifier = Modifier.settingHighlight("backup")
            ) {
                createBackup.launch(BackupManager.suggestFileName(chatPrefix))
            }
            ActionItem(stringResource(R.string.backup_restore), stringResource(R.string.backup_restore_desc)) {
                pickBackup.launch(arrayOf("*/*"))
            }
        }
        BlockHeader(stringResource(R.string.notilog_title))
        if (!settings.notiLogEnabled) PageHint(stringResource(R.string.data_noti_off))
        BlockGroup {
            ActionItem(
                stringResource(R.string.notilog_backup), stringResource(R.string.notilog_backup_desc),
                enabled = settings.notiLogEnabled
            ) { exportNoti.launch(BackupManager.suggestFileName(notiPrefix)) }
            ActionItem(
                stringResource(R.string.notilog_restore), stringResource(R.string.notilog_restore_desc),
                enabled = settings.notiLogEnabled
            ) { importNoti.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
        }
    }

    BackupStatusHost()

    pendingRestore?.let { items ->
        AlertDialog(
            onDismissRequest = { BackupResultBus.pendingRestore.value = null },
            title = { Text(stringResource(R.string.restore_confirm_title)) },
            text = { Text(stringResource(R.string.restore_confirm_msg, items.messages.size)) },
            confirmButton = {
                TextButton(onClick = {
                    BackupResultBus.pendingRestore.value = null
                    BackupResultBus.scope.launch {
                        BackupResultBus.start(restore = true)
                        runCatching { BackupManager.restore(context, items) }
                            .onSuccess { BackupResultBus.finish(context, BackupResult(true, context.getString(R.string.restore_done, items.messages.size), restore = true)) }
                            .onFailure { BackupResultBus.finish(context, BackupResult(false, context.getString(R.string.restore_failed), errorDetail(it), restore = true)) }
                    }
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { BackupResultBus.pendingRestore.value = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

/** 設定 → 清除記錄（1.4.6）：聊天室、通知記錄、收藏分開清除，互不影響 */
@Composable
fun ClearDataScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AppDatabase.get(context).messageDao() }
    val chats by remember { dao.observeChatCount() }.collectAsStateWithLifecycle(initialValue = 0)
    val keeps by remember { dao.observeCountIn(KeepStore.KEY) }.collectAsStateWithLifecycle(initialValue = 0)
    val notis by remember { AppDatabase.get(context).notiLogDao().observeCount() }.collectAsStateWithLifecycle(initialValue = 0)
    var asking by remember { mutableIntStateOf(0) } // 1 聊天室、2 通知記錄、3 收藏

    SettingsPage(stringResource(R.string.data_clear_title), onBack) {
        BlockGroup {
            ActionItem(
                stringResource(R.string.clear_title),
                stringResource(R.string.data_count_messages, chats), enabled = chats > 0,
                icon = rememberVectorPainter(Icons.AutoMirrored.Filled.Chat)
            ) { asking = 1 }
            // 通知記錄關閉時，只要還有舊記錄就可以清
            ActionItem(
                stringResource(R.string.notilog_clear_all),
                stringResource(R.string.notilog_count, notis), enabled = notis > 0,
                icon = painterResource(R.drawable.ic_notilog)
            ) { asking = 2 }
            ActionItem(
                stringResource(R.string.data_clear_keep),
                stringResource(R.string.notilog_count, keeps), enabled = keeps > 0,
                icon = rememberVectorPainter(Icons.Filled.Bookmark)
            ) { asking = 3 }
        }
    }

    fun done(res: Int) = Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    when (asking) {
        1 -> ConfirmDialog(
            title = stringResource(R.string.clear_title),
            text = stringResource(R.string.clear_confirm_msg, chats),
            destructive = true,
            onConfirm = {
                asking = 0
                scope.launch { dao.clearChats(); done(R.string.clear_done) }
            },
            onDismiss = { asking = 0 }
        )
        2 -> ConfirmDialog(
            title = stringResource(R.string.notilog_clear_all),
            text = stringResource(R.string.data_clear_noti_msg, notis),
            destructive = true,
            onConfirm = {
                asking = 0
                scope.launch { NotificationLogger.clearAll(context); done(R.string.notilog_cleared) }
            },
            onDismiss = { asking = 0 }
        )
        3 -> ConfirmDialog(
            title = stringResource(R.string.data_clear_keep),
            text = stringResource(R.string.data_clear_keep_msg, keeps),
            destructive = true,
            onConfirm = {
                asking = 0
                scope.launch {
                    dao.deleteConversation(KeepStore.KEY)
                    KeepStore.deleteAllFiles(context)
                    done(R.string.data_keep_cleared)
                }
            },
            onDismiss = { asking = 0 }
        )
    }
}
