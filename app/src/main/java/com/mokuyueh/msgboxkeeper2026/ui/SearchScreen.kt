package com.mokuyueh.msgboxkeeper2026.ui

import com.mokuyueh.msgboxkeeper2026.ui.theme.themeHeader
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.AvatarStore
import com.mokuyueh.msgboxkeeper2026.data.MessageDao
import com.mokuyueh.msgboxkeeper2026.data.MessageEntity
import kotlinx.coroutines.flow.flowOf

/** 搜尋頁：在所有聊天記錄中找關鍵字，點結果跳到該聊天室的那則訊息 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenMessage: (conversationKey: String, messageId: Long) -> Unit,
    /** 只搜收藏的內容（收藏右上角的搜尋） */
    keepOnly: Boolean = false
) {
    val context = LocalContext.current
    val dao = remember { AppDatabase.get(context).messageDao() }
    var query by rememberSaveable { mutableStateOf("") }
    val keyword = query.trim()
    val allResults by remember(keyword) {
        if (keyword.isEmpty()) flowOf(emptyList()) else dao.search(MessageDao.searchPattern(keyword))
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val results = remember(allResults, keepOnly, keyword) {
        allResults
            .filter { !keepOnly || com.mokuyueh.msgboxkeeper2026.data.KeepStore.isKeep(it.conversationKey) }
            // 附件只比對檔名（不要因為網址裡的字被搜到）
            .filter { m ->
                m.text.contains(keyword, true) || m.sender.contains(keyword, true) || m.conversationTitle.contains(keyword, true) ||
                    com.mokuyueh.msgboxkeeper2026.data.Attachments.decode(m.attachments).any { it.name?.contains(keyword, true) == true }
            }
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    Scaffold(
        topBar = {
            TopAppBar(colors = themedTopBarColors(), modifier = Modifier.themeHeader(), 
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                },
                title = {
                    DoubleTapSelect {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text(stringResource(R.string.search_hint)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focus),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                    }
                },
                actions = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_clear))
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            if (keyword.isNotEmpty()) {
                if (results.isEmpty()) {
                    item { EmptyState(stringResource(R.string.search_empty)) }
                } else {
                    item {
                        Text(
                            text = stringResource(R.string.search_count, results.size),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(results, key = { it.id }) { m ->
                        SearchResultRow(m, keyword) { onOpenMessage(m.conversationKey, m.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(message: MessageEntity, keyword: String, onClick: () -> Unit) {
    val highlight = MaterialTheme.colorScheme.primary
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = {
            Avatar(message.sender, isGroup = false, imageKey = AvatarStore.personKey(message.sourceApp, message.sender))
        },
        overlineContent = if (message.isGroup) {
            { Text(highlighted(message.conversationTitle, keyword, highlight), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        } else null,
        headlineContent = { Text(highlighted(message.sender, keyword, highlight), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Text(highlighted(message.text, keyword, highlight), maxLines = 3, overflow = TextOverflow.Ellipsis) },
        trailingContent = { Text(formatTime(message.timestamp), style = MaterialTheme.typography.labelSmall) }
    )
}

/** 把關鍵字標成粗體並換色 */
private fun highlighted(text: String, keyword: String, color: Color): AnnotatedString = buildAnnotatedString {
    if (keyword.isEmpty()) {
        append(text)
        return@buildAnnotatedString
    }
    var index = 0
    while (index < text.length) {
        val found = text.indexOf(keyword, index, ignoreCase = true)
        if (found < 0) {
            append(text.substring(index))
            break
        }
        append(text.substring(index, found))
        withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) {
            append(text.substring(found, found + keyword.length))
        }
        index = found + keyword.length
    }
}
