package com.mokuyueh.msgboxkeeper2026.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import com.mokuyueh.msgboxkeeper2026.ui.theme.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.ConversationRef
import com.mokuyueh.msgboxkeeper2026.data.LineChatImporter
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 「匯入 LINE 聊天記錄」：回傳一個「開始匯入」的動作（打開選檔），確認視窗由這裡顯示。
 * fixedKey 有值：從聊天室裡匯入，直接放進那個聊天室。
 */
@Composable
fun rememberLineImport(
    fixedKey: String? = null,
    fixedTitle: String? = null,
    fixedIsGroup: Boolean = false,
    onImported: (String) -> Unit = {}
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var parsed by remember { mutableStateOf<LineChatImporter.Parsed?>(null) }
    var refs by remember { mutableStateOf<List<ConversationRef>>(emptyList()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { LineChatImporter.parse(context, uri) }
                .onSuccess { p ->
                    if (p.items.isEmpty()) {
                        Toast.makeText(context, context.getString(R.string.import_not_line), Toast.LENGTH_LONG).show()
                    } else {
                        refs = AppDatabase.get(context).messageDao().conversationRefs()
                        parsed = p
                    }
                }
                .onFailure {
                    Toast.makeText(context, context.getString(R.string.import_not_line), Toast.LENGTH_LONG).show()
                }
        }
    }

    parsed?.let { p ->
        ImportDialog(
            parsed = p,
            refs = refs,
            fixed = fixedKey?.let { ConversationRef(it, fixedTitle.orEmpty(), fixedIsGroup) },
            onDismiss = { parsed = null },
            onDone = { key ->
                parsed = null
                onImported(key)
            }
        )
    }

    return { picker.launch(arrayOf("text/plain", "text/*", "application/octet-stream")) }
}

/** 從其他 APP「分享」進來的聊天記錄（LINE 的「傳送聊天記錄」）：檔案或文字 */
/** themeOnly：從「檔案」APP 用「開啟」進來的（只接受 LINE 主題檔） */
data class SharedImport(val uri: Uri?, val text: String?, val themeOnly: Boolean = false)

/**
 * 處理分享進來的聊天記錄：解析後直接顯示匯入確認畫面。
 * onFinished：匯入完成回傳聊天室識別，取消或失敗回傳 null。
 */
@Composable
fun LineImportFromShare(shared: SharedImport, onFinished: (String?) -> Unit) {
    val context = LocalContext.current
    var parsed by remember(shared) { mutableStateOf<LineChatImporter.Parsed?>(null) }
    var refs by remember(shared) { mutableStateOf<List<ConversationRef>>(emptyList()) }
    LaunchedEffect(shared) {
        val result = runCatching {
            when {
                shared.uri != null -> LineChatImporter.parse(context, shared.uri)
                !shared.text.isNullOrBlank() -> LineChatImporter.parseText(shared.text)
                else -> null
            }
        }.getOrNull()
        if (result == null || result.items.isEmpty()) {
            Toast.makeText(context, context.getString(R.string.import_not_line), Toast.LENGTH_LONG).show()
            onFinished(null)
        } else {
            refs = AppDatabase.get(context).messageDao().conversationRefs()
            parsed = result
        }
    }
    parsed?.let { p ->
        ImportDialog(
            parsed = p,
            refs = refs,
            fixed = null,
            onDismiss = { onFinished(null) },
            onDone = { key -> onFinished(key) }
        )
    }
}

@Composable
private fun ImportDialog(
    parsed: LineChatImporter.Parsed,
    refs: List<ConversationRef>,
    fixed: ConversationRef?,
    onDismiss: () -> Unit,
    onDone: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val newRef = remember(parsed) {
        ConversationRef(LineChatImporter.newConversationKey(parsed), parsed.title, parsed.isGroup)
    }
    // 自動配對：同名同類型 → 同名 → 建立新的
    var target by remember(parsed) {
        mutableStateOf(
            fixed ?: refs.firstOrNull { it.conversationTitle == parsed.title && it.isGroup == parsed.isGroup }
                ?: refs.firstOrNull { it.conversationTitle == parsed.title }
                ?: newRef
        )
    }
    var targetMenu by remember { mutableStateOf(false) }
    var myName by remember(parsed) {
        mutableStateOf(LineChatImporter.rememberedMyName(context)?.takeIf { it in parsed.senders })
    }
    var working by remember { mutableStateOf(false) }
    val fmt = remember { SimpleDateFormat("yyyy/M/d", displayLocale()) }

    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        title = { Text(stringResource(R.string.import_title)) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    stringResource(
                        if (parsed.isGroup) R.string.import_file_group else R.string.import_file_person,
                        parsed.title
                    ),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    stringResource(
                        R.string.import_summary,
                        parsed.items.size,
                        fmt.format(Date(parsed.firstTime)),
                        fmt.format(Date(parsed.lastTime))
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // ① 匯入到哪個聊天室
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.import_target), style = MaterialTheme.typography.titleSmall)
                if (fixed != null) {
                    Text(fixed.conversationTitle, modifier = Modifier.padding(vertical = 6.dp))
                    if (fixed.conversationTitle != parsed.title) {
                        Text(
                            stringResource(R.string.import_name_mismatch, parsed.title, fixed.conversationTitle),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    Box {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { targetMenu = true }
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (target.conversationKey == newRef.conversationKey) {
                                        stringResource(R.string.import_new_chat, parsed.title)
                                    } else target.conversationTitle,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                            }
                        }
                        DropdownMenu(expanded = targetMenu, onDismissRequest = { targetMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.import_new_chat, parsed.title)) },
                                onClick = { target = newRef; targetMenu = false }
                            )
                            HorizontalDivider()
                            refs.forEach { r ->
                                DropdownMenuItem(
                                    text = { Text(r.conversationTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    onClick = { target = r; targetMenu = false }
                                )
                            }
                        }
                    }
                }

                // ② 哪個名字是你
                Text(
                    stringResource(R.string.import_who_is_me),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 12.dp)
                )
                parsed.senders.forEach { name ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { myName = name }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = myName == name, onClick = { myName = name })
                        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                // 名單裡都不是你（例如群組裡你沒說過話）
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { myName = "" }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = myName == "", onClick = { myName = "" })
                    Text(stringResource(R.string.import_none_is_me))
                }
                if (myName == null) {
                    Text(
                        stringResource(R.string.import_pick_me_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (working) {
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.import_working))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !working && myName != null,
                onClick = {
                    working = true
                    val t = target
                    scope.launch {
                        runCatching {
                            LineChatImporter.import(
                                context, parsed, t.conversationKey, t.conversationTitle, t.isGroup,
                                myName?.takeIf { it.isNotEmpty() }
                            )
                        }.onSuccess { r ->
                            Toast.makeText(
                                context, context.getString(R.string.import_done, r.added, r.skipped), Toast.LENGTH_LONG
                            ).show()
                            onDone(t.conversationKey)
                        }.onFailure {
                            working = false
                            Toast.makeText(context, context.getString(R.string.import_failed), Toast.LENGTH_LONG).show()
                        }
                    }
                }
            ) { Text(stringResource(R.string.import_confirm)) }
        },
        dismissButton = {
            TextButton(enabled = !working, onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
