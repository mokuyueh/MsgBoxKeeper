package com.mokuyueh.msgboxkeeper2026.ui

import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.produceState
import com.mokuyueh.msgboxkeeper2026.ui.theme.ChatTextScope
import com.mokuyueh.msgboxkeeper2026.data.ShizukuReader as ShizukuReaderAlias
import com.mokuyueh.msgboxkeeper2026.data.LineAlbum as LineAlbumAlias
import com.mokuyueh.msgboxkeeper2026.data.Instagram
import androidx.compose.foundation.layout.aspectRatio
import kotlinx.coroutines.flow.map
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import com.mokuyueh.msgboxkeeper2026.data.Attachment
import com.mokuyueh.msgboxkeeper2026.data.Attachments
import com.mokuyueh.msgboxkeeper2026.data.KeepStore
import com.mokuyueh.msgboxkeeper2026.data.GalleryItem
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Image
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalFocusManager
import com.mokuyueh.msgboxkeeper2026.ui.theme.LocalLineTheme
import com.mokuyueh.msgboxkeeper2026.ui.theme.ThemeImages
import com.mokuyueh.msgboxkeeper2026.ui.theme.themePxToDp
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import android.content.Intent
import com.mokuyueh.msgboxkeeper2026.ui.theme.themeNinePatch
import com.mokuyueh.msgboxkeeper2026.ui.theme.themeHeader
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import com.mokuyueh.msgboxkeeper2026.ui.theme.Dialog
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableIntStateOf
import com.mokuyueh.msgboxkeeper2026.ui.theme.themePattern
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Checkbox
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.collect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Remove
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.mokuyueh.msgboxkeeper2026.ui.theme.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.foundation.gestures.scrollBy
import kotlinx.coroutines.flow.first
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.LineLauncher
import com.mokuyueh.msgboxkeeper2026.LinkFinder
import com.mokuyueh.msgboxkeeper2026.ReplySender
import com.mokuyueh.msgboxkeeper2026.DelaySender
import androidx.compose.ui.draw.drawBehind
import com.mokuyueh.msgboxkeeper2026.MergedNotifier
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.AvatarStore
import com.mokuyueh.msgboxkeeper2026.data.MessageEntity
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.util.Calendar

private sealed class ChatRow(val key: String) {
    class DayHeader(val label: String) : ChatRow("day-$label")
    class Bubble(val message: MessageEntity) : ChatRow("msg-${message.id}")
}

/** 對話頁：某個人或某個群組的所有訊息，由舊到新 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    conversationKey: String,
    focusMessageId: Long = -1L,
    onBack: () -> Unit,
    /** 在「對話泡泡」小視窗裡：沒有返回鍵、底部有打字框可以直接回覆 */
    inBubble: Boolean = false,
    /** 右上角「檔案」：這個聊天室的照片、影片、檔案與連結 */
    onOpenFiles: (() -> Unit)? = null,
    /** 對話泡泡裡的「在 APP 中開啟」：打開完整的 APP 並進入這個聊天室 */
    onOpenInApp: (() -> Unit)? = null,
    onOpenMessages: (() -> Unit)? = null,
    /** 從檔案頁「在聊天室中顯示」回來：捲到那則訊息並標示 */
    jumpTo: Long = -1L,
    onJumpHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 「實驗室」的收藏開關：關閉時長按選單不顯示「存到收藏」
    val keepOn by remember { SettingsRepository(context).settings.map { it.keepOn } }
        .collectAsStateWithLifecycle(initialValue = false)
    val clipboard = LocalClipboardManager.current
    val dao = remember { AppDatabase.get(context).messageDao() }
    // 大聊天室分批載入：一開始只載最近一批；從搜尋／檔案頁跳轉進來則全載，確保跳得到目標
    val fullLoadOnEnter = focusMessageId >= 0 || jumpTo >= 0
    var msgLimit by remember(conversationKey) { mutableIntStateOf(if (fullLoadOnEnter) Int.MAX_VALUE else 80) }
    val messagesOrNull by remember(conversationKey, msgLimit) { dao.observeConversationRecent(conversationKey, msgLimit) }
        .collectAsStateWithLifecycle(initialValue = null)
    val messagesLoaded = messagesOrNull != null
    val messages = messagesOrNull ?: emptyList()
    val hasMoreOlder = msgLimit != Int.MAX_VALUE && (messagesOrNull?.size ?: 0) >= msgLimit
    val announcements by remember(conversationKey) { dao.observeAnnouncements(conversationKey) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    // 打開對話後，狀態欄上這個人的合併通知就收掉（泡泡裡不收，收掉泡泡也會一起消失）
    LaunchedEffect(conversationKey) { if (!inBubble) MergedNotifier.cancel(context, conversationKey) }
    // 看到的訊息都算已讀，未讀數字歸零（停留期間收到的新訊息也一樣）
    LaunchedEffect(conversationKey, messages.size) { dao.markRead(conversationKey) }

    val title = messages.lastOrNull()?.conversationTitle.orEmpty()

    // A9：LINE 聊天室相簿「依時間對應」（實驗室開啟時）：把「傳送了照片／影片」顯示成那張圖
    val albumChatId = remember(conversationKey) { com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.chatIdOf(conversationKey) }
    val albumOn = albumChatId != null && remember {
        com.mokuyueh.msgboxkeeper2026.data.LineAlbum.enabled(context) && com.mokuyueh.msgboxkeeper2026.data.LineAlbum.matchEnabled(context)
    }
    val albumState = if (albumOn) rememberShizukuState() else com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.State.NOT_RUNNING
    var albumItems by remember(conversationKey) {
        mutableStateOf(if (albumOn && albumChatId != null) com.mokuyueh.msgboxkeeper2026.data.LineAlbum.cachedItems(context, albumChatId) else emptyList())
    }
    LaunchedEffect(albumOn, albumState) {
        if (albumOn && albumChatId != null && albumState == com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.State.READY) {
            val r = com.mokuyueh.msgboxkeeper2026.data.LineAlbum.refresh(context, albumChatId)
            if (r is com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.ListResult.Ok) {
                albumItems = r.items
                // LINE 剛載入的照片：順便補存原圖（有開「預存原圖」時）
                LineAlbumAlias.requestPrefetch(context, albumChatId)
            }
        }
    }
    val albumVisual = remember(albumItems) { albumItems.filter { it.isVisual } }
    var albumViewIndex by remember { mutableStateOf<Int?>(null) }
    // N25：手動指定圖片後加一，重新對應；albumPickFor＝正在替哪一則訊息選圖片
    var albumManualTick by remember { mutableIntStateOf(0) }
    var albumPickFor by remember { mutableStateOf<MessageEntity?>(null) }
    // N24：用整個聊天室的照片訊息推算（不只畫面上載入的），在背景計算
    val albumMap by androidx.compose.runtime.produceState(
        emptyMap<Long, com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.Item>(),
        conversationKey, messages.lastOrNull()?.id, albumItems, albumOn, albumManualTick
    ) {
        value = if (!albumOn || albumChatId == null || albumItems.isEmpty()) emptyMap()
        else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                LineAlbumAlias.match(dao.shortIncoming(conversationKey), albumItems, LineAlbumAlias.manualPicks(context, albumChatId))
            }.getOrDefault(emptyMap())
        }
    }
    val albumMatch = remember(albumMap, albumItems, albumOn) {
        if (!albumOn || albumChatId == null) null
        else AlbumMatch(albumChatId, albumMap) { item ->
            albumViewIndex = albumVisual.indexOf(item).coerceAtLeast(0)
        }
    }
    val isGroup = messages.lastOrNull()?.isGroup == true
    val sourceApp = messages.lastOrNull()?.sourceApp
    var showCard by remember { mutableStateOf(false) }

    val rows = remember(messages) {
        val result = mutableListOf<ChatRow>()
        var lastDay = -1L
        messages.forEach { m ->
            val day = dayNumber(m.timestamp)
            if (day != lastDay) {
                result.add(ChatRow.DayHeader(formatDay(m.timestamp)))
                lastDay = day
            }
            result.add(ChatRow.Bubble(m))
        }
        result
    }

    val listState = rememberLazyListState()
    // 定時／草稿訊息：顯示在對話區底部（跟著對話捲動，不再黏在輸入框上壓縮版面）
    val scheduledPending by remember(conversationKey) { AppDatabase.get(context).scheduledDao().observePending(conversationKey) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val chatDrafts by remember(conversationKey) { AppDatabase.get(context).scheduledDao().observeDrafts(conversationKey) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var draftEditText by remember(conversationKey) { mutableStateOf<String?>(null) }
    var editingDraftId by remember(conversationKey) { mutableStateOf<Long?>(null) }
    // 從搜尋進來：第一次先捲到那則訊息；之後有新訊息就捲到最下面
    var focusHandled by remember { mutableStateOf(focusMessageId < 0) }
    var lastBottomId by remember(conversationKey) { mutableStateOf(-1L) }
    // F2：往上看舊訊息時對方傳來新訊息，不硬跳，改在下方顯示「新訊息」提示
    var newMessageHint by remember(conversationKey) { mutableStateOf(false) }
    // N13：系統正在做捲動截圖時，不自動載入更早的訊息、不自動捲動，否則列表一變動截圖就會失敗
    val capturing = LocalScrollCaptureInProgress.current
    val capturingNow by androidx.compose.runtime.rememberUpdatedState(capturing)
    // N17：三星捲動截圖會自己模擬滑動，再比對前後畫面；這時背景要跟著訊息走，它才判斷得出有在捲動
    val autoScroll = remember(conversationKey) { AutoScrollDetector() }
    val backdropShift = remember(conversationKey) { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(capturing) { if (capturing) AutoScrollDetector.log("系統長截圖（備用方式）開始") }
    val bottomMessage = messages.lastOrNull()
    // F2：訊息只載入最近一批時，新訊息進來、最舊的掉出去，總數不變；所以也要看「最新一則」有沒有換
    LaunchedEffect(rows.size, bottomMessage?.id) {
        if (rows.isEmpty()) return@LaunchedEffect
        // 從檔案頁「在聊天室中顯示」回來：交給下面的跳轉處理
        if (jumpTo >= 0) { focusHandled = true; return@LaunchedEffect }
        val bottomId = messages.lastOrNull()?.id ?: -1L
        if (!focusHandled) {
            val index = rows.indexOfFirst { it is ChatRow.Bubble && it.message.id == focusMessageId }
            listState.scrollToItem(if (index >= 0) maxOf(index - 1, 0) else rows.lastIndex)
            focusHandled = true
        } else if (bottomId != lastBottomId) {
            // 只有「底部來了新訊息」才處理；往上載入更早訊息時維持位置
            // 自己送出的（含圖片、貼圖、延遲發送）一律捲到最底；別人傳來的：原本就在底部附近才跟著捲
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: rows.lastIndex
            val nearBottom = lastBottomId == -1L || lastVisible >= rows.lastIndex - 3
            if (!capturingNow && !autoScroll.active && (bottomMessage?.fromMe == true || nearBottom)) {
                listState.scrollToItem(rows.lastIndex)
                newMessageHint = false
            } else {
                newMessageHint = true
            }
        }
        lastBottomId = bottomId
    }
    // ── A25、A26：往上分批載入更早的訊息 ──
    // 滑到最上面時自動載入下一批並顯示轉動的圈圈；停住沒載入時，在最上面往下拉也能載入。
    // 已經是最早的訊息時，往下拉只會回彈，不出現圈圈。
    var loadingOlder by remember(conversationKey) { mutableStateOf(false) }
    val rowsNow by androidx.compose.runtime.rememberUpdatedState(rows)
    val hasMoreNow by androidx.compose.runtime.rememberUpdatedState(hasMoreOlder)
    fun loadOlder() {
        // 只用「最新的值」（這個函式也會被較早建立的監聽呼叫）
        if (loadingOlder || !hasMoreNow || capturingNow || autoScroll.active) return
        loadingOlder = true
        // 記住目前最上面看到的那則訊息與位置，載入後維持在同一個地方
        val firstVisible = listState.layoutInfo.visibleItemsInfo.firstOrNull { (it.key as? String)?.startsWith("msg-") == true }
        val anchorKey = firstVisible?.key as? String
        val anchorOffset = firstVisible?.offset ?: 0
        val before = messagesOrNull?.size ?: 0
        scope.launch {
            msgLimit += 200
            kotlinx.coroutines.withTimeoutOrNull(4000) {
                snapshotFlow { messagesOrNull?.size ?: 0 }.first { it != before }
            }
            // 等新的一批排好版再定位
            kotlinx.coroutines.delay(50)
            val index = rowsNow.indexOfFirst { it.key == anchorKey }
            if (index >= 0) {
                listState.scrollToItem(index)
                listState.scrollBy(-anchorOffset.toFloat())
            }
            // 圈圈至少轉一下，看得出來有在載入
            kotlinx.coroutines.delay(300)
            loadingOlder = false
        }
    }
    // 滑到最上面（第一個項目出現在畫面上）時自動載入；剛進聊天室捲到底之前不觸發
    LaunchedEffect(listState, conversationKey) {
        snapshotFlow { listState.firstVisibleItemIndex == 0 && listState.layoutInfo.totalItemsCount > 0 && listState.isScrollInProgress }
            .collect { atTop -> if (atTop && hasMoreNow && focusHandled) loadOlder() }
    }

    fun scrollTo(messageId: Long) {
        val index = rows.indexOfFirst { it is ChatRow.Bubble && it.message.id == messageId }
        if (index >= 0) scope.launch { listState.animateScrollToItem(maxOf(index - 1, 0)) }
    }

    // 從檔案頁回來：捲到那則訊息並標示
    var jumpHighlight by remember { mutableStateOf(-1L) }
    LaunchedEffect(jumpTo, rows.size) {
        if (jumpTo >= 0 && rows.isNotEmpty()) {
            val index = rows.indexOfFirst { it is ChatRow.Bubble && it.message.id == jumpTo }
            if (index < 0 && msgLimit != Int.MAX_VALUE) { msgLimit = Int.MAX_VALUE; return@LaunchedEffect }
            if (index >= 0) listState.scrollToItem(maxOf(index - 1, 0))
            jumpHighlight = jumpTo
            onJumpHandled()
        }
    }

    // ── 聊天室內搜尋：只找這個聊天室，用上／下箭頭在符合的訊息間跳動 ──
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val matches = remember(messages, query) {
        val q = query.trim()
        if (q.isEmpty()) emptyList<Long>() else messages.filter { it.text.contains(q, ignoreCase = true) }.map { it.id }
    }
    var matchPos by remember { mutableIntStateOf(-1) }
    // 打字時從最新一則符合的開始
    LaunchedEffect(query) { matchPos = matches.lastIndex }
    val currentMatch = matches.getOrNull(matchPos)
    LaunchedEffect(currentMatch) { currentMatch?.let { scrollTo(it) } }
    fun closeSearch() {
        searching = false
        query = ""
        matchPos = -1
    }
    BackHandler(enabled = searching) { closeSearch() }
    // 圖片放大後可以左右滑動看這個聊天室的所有照片；刪除只刪記錄
    val viewerSource = remember(messages) {
        ViewerSource(viewerItems(messages)) { item -> scope.launch { KeepStore.removeAttachment(context, item.message, item.attachment) } }
    }

    // 長按選單、選擇並複製、多選刪除
    var menuFor by remember { mutableStateOf<MessageEntity?>(null) }
    var selectCopyFor by remember { mutableStateOf<MessageEntity?>(null) }
    val selected = remember { mutableStateListOf<Long>() }
    var selectionMode by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    fun exitSelection() {
        selectionMode = false
        selected.clear()
    }
    BackHandler(enabled = selectionMode) { exitSelection() }

    // 公告區：預設顯示最新一則、展開看全部、或縮成小圖示
    var announceExpanded by remember { mutableStateOf(false) }
    // 縮到最小會記住（每個聊天室各自記），直到手動打開或新設公告
    val announcePrefs = remember { context.getSharedPreferences("announcements", android.content.Context.MODE_PRIVATE) }
    var announceMinimized by remember(conversationKey) {
        mutableStateOf(announcePrefs.getBoolean("min|$conversationKey", false))
    }
    fun setAnnounceMinimized(value: Boolean) {
        announceMinimized = value
        announcePrefs.edit().putBoolean("min|$conversationKey", value).apply()
    }
    // 在公告區長按公告：跳到該則訊息 / 取消公告
    var announceMenuFor by remember { mutableStateOf<MessageEntity?>(null) }
    // 右上角選單、背景設定
    var chatMenuOpen by remember { mutableStateOf(false) }
    var showBgEditor by remember { mutableStateOf(false) }
    // 從聊天室匯入 LINE 聊天記錄：直接放進這個聊天室
    val startImport = rememberLineImport(fixedKey = conversationKey, fixedTitle = title, fixedIsGroup = isGroup)
    // 往上滑、最新一則已不在畫面上時，右下角出現「↓」跳到最新訊息
    val showJumpToLatest by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            last < listState.layoutInfo.totalItemsCount - 1
        }
    }

    // 提示泡泡依序出現：長按訊息 →「打開LINE」→ 打字框的已讀提醒
    val longPressTipSeen = rememberTipSeen(Tips.CHAT_LONG_PRESS) || rows.isEmpty()
    val openLineTipSeen = rememberTipSeen(Tips.CHAT_OPEN_LINE)

    // 底部打字框（或多選刪除列）的高度，含鍵盤與系統導覽列；聊天內容底部留出這麼多空間
    var bottomBarPx by remember { mutableIntStateOf(0) }
    // 打字框變高（開鍵盤、打多行字）時，聊天內容跟著往上移，原本看到的最後一則仍在打字框正上方（像 LINE）；
    // 關鍵盤時一起移回原位。鍵盤升起的動畫每一格都會改變高度，依序逐格跟著移動
    LaunchedEffect(Unit) {
        var prev = -1
        snapshotFlow { bottomBarPx }.collect { h ->
            if (prev > 0 && h != prev) {
                // 使用者剛好在滑動（或同時捲到最新訊息）時這一格會被打斷；只略過這一格，不要讓整個跟隨功能停掉
                try {
                    listState.scrollBy((h - prev).toFloat())
                } catch (e: kotlinx.coroutines.CancellationException) {
                    ensureActive()
                }
            }
            prev = h
        }
    }
    val bottomBarDp = with(LocalDensity.current) { bottomBarPx.toDp() }

    // 好友名片：點聊天室左上名稱跳出，顯示完整名稱與頭像
    if (showCard) {
        Dialog(onDismissRequest = { showCard = false }) {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp) {
                Column(
                    Modifier.padding(24.dp).widthIn(min = 260.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Avatar(title, isGroup, imageKey = conversationKey, size = 160.dp)
                    Spacer(Modifier.height(16.dp))
                    Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    if (isGroup) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.group_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    TextButton(onClick = { showCard = false }, modifier = Modifier.align(Alignment.End)) {
                        Text(stringResource(R.string.close))
                    }
                }
            }
        }
    }

    albumViewIndex?.let { start ->
        if (albumChatId != null) {
            LineAlbumViewer(albumChatId, title, albumVisual, start,
                albumState == com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.State.READY) { albumViewIndex = null }
        }
    }

    CompositionLocalProvider(LocalViewerSource provides viewerSource, LocalAlbumMatch provides albumMatch) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
      Column(Modifier.fillMaxSize()) {
                if (searching) {
                    ChatSearchBar(
                        query = query,
                        onQueryChange = { query = it },
                        position = matchPos,
                        count = matches.size,
                        onOlder = { if (matchPos > 0) matchPos-- },
                        onNewer = { if (matchPos < matches.lastIndex) matchPos++ },
                        onClose = { closeSearch() }
                    )
                } else if (selectionMode) {
                TopAppBar(colors = themedTopBarColors(), modifier = Modifier.themeHeader(), 
                    navigationIcon = {
                        IconButton(onClick = { exitSelection() }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel))
                        }
                    },
                    title = { Text(stringResource(R.string.selected_count, selected.size)) }
                )
            } else {
                TopAppBar(colors = themedTopBarColors(), modifier = Modifier.themeHeader(), 
                    title = {
                        Column(Modifier.clickable { showCard = true }) {
                            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (isGroup) {
                                Text(
                                    stringResource(R.string.group_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        if (!inBubble) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                            }
                        } else if (onOpenMessages != null) {
                            // 泡泡：名稱左側返回箭頭 → 跳到「訊息」分頁（比照 LINE 的 < ）
                            IconButton(onClick = onOpenMessages) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.bubble_open_messages)
                                )
                            }
                        }
                    },
                    actions = {
                        // 泡泡：擴大 → 打開完整 App 並進入這個聊天室
                        if (inBubble && onOpenInApp != null) {
                            IconButton(onClick = onOpenInApp) {
                                Icon(Icons.Filled.OpenInFull, contentDescription = stringResource(R.string.bubble_expand))
                            }
                        }
                        // 右上角依序：搜尋、檔案、打開LINE、選單
                        IconButton(onClick = { searching = true }) {
                            Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search_cd))
                        }
                        if (onOpenFiles != null) {
                            IconButton(onClick = onOpenFiles) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = stringResource(R.string.chat_files_title))
                            }
                        }
                        // 「打開LINE」：右上角的小圖示（底部留給打字框）
                        if (sourceApp != null) {
                            OneTimeTip(
                                Tips.CHAT_OPEN_LINE,
                                stringResource(R.string.tip_chat_open_line),
                                enabled = longPressTipSeen
                            ) {
                                IconButton(onClick = { openLine(context, conversationKey, sourceApp) }) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = stringResource(
                                            if (Instagram.isKey(conversationKey)) R.string.open_ig_button else R.string.open_line_button
                                        )
                                    )
                                }
                            }
                        }
                        // 右上角 ⋮：背景設定
                        Box {
                            IconButton(onClick = { chatMenuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more))
                            }
                            DropdownMenu(expanded = chatMenuOpen, onDismissRequest = { chatMenuOpen = false }) {
                                // G5：匯入 LINE 聊天記錄只給 LINE 聊天室
                                if (!Instagram.isKey(conversationKey)) DropdownMenuItem(
                                    text = { Text(stringResource(R.string.import_menu)) },
                                    onClick = {
                                        chatMenuOpen = false
                                        startImport()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.bg_menu)) },
                                    onClick = {
                                        chatMenuOpen = false
                                        showBgEditor = true
                                    }
                                )
                            }
                        }
                    }
                )
            }

        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .watchTouches(autoScroll)
        ) {
        // 聊天室背景：自訂背景優先，沒有的話用 LINE 主題的背景（有套用時）。
        // 一路鋪到螢幕最底下，打字框與鍵盤蓋在上面，背景不會被往上推或壓縮（主題圖的下緣本來就是給輸入框蓋住的）
        val backdrop = rememberCaptureBackdrop(conversationKey)
        if (autoScroll.everActive) {
            Box(Modifier.matchParentSize().captureBackdrop(backdrop) { backdropShift.floatValue })
        } else {
            ChatBackground(conversationKey, Modifier.matchParentSize())
        }
        val pullState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
        // N13、N16：捲動截圖只會拍到列表本身，底下的背景圖拍不到（會變黑）；截圖時在列表裡補畫背景，
        // 圖案跟著捲動的距離移動，各段接起來才連得上
        val shiftTracker = remember(autoScroll) {
            object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: androidx.compose.ui.input.nestedscroll.NestedScrollSource
                ): Offset {
                    if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput && consumed.y != 0f && !capturingNow) {
                        autoScroll.onUserScroll()
                    }
                    if (capturingNow || autoScroll.active) backdropShift.floatValue += consumed.y
                    return Offset.Zero
                }
            }
        }
        ChatTextScope {
            LazyColumn(
                state = listState,
                // N15：列表只到打字框（含鍵盤）的上緣，不延伸到打字框底下；
                // 三星捲動截圖會在列表範圍內滑動，滑到打字框上就捲不動
                modifier = Modifier.fillMaxSize().padding(bottom = bottomBarDp).then(
                    if (capturing) Modifier.captureBackdrop(backdrop) { backdropShift.floatValue } else Modifier
                ).nestedScroll(shiftTracker).pullToRefresh(
                    isRefreshing = loadingOlder,
                    state = pullState,
                    enabled = hasMoreOlder && !capturing && !autoScroll.active,
                    onRefresh = { loadOlder() }
                ),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(rows, key = { _, it -> it.key }) { index, row ->
                    when (row) {
                        is ChatRow.DayHeader -> DayHeader(row.label)
                        is ChatRow.Bubble -> {
                            val m = row.message
                            // 提示泡泡：第一次進聊天室時，在最新一則訊息旁說明長按功能
                            OneTimeTip(
                                Tips.CHAT_LONG_PRESS,
                                stringResource(R.string.tip_chat_long_press),
                                enabled = index == rows.lastIndex && !selectionMode
                            ) {
                            MessageBubble(
                                message = m,
                                showSender = isGroup && !m.fromMe,
                                highlighted = m.id == focusMessageId || m.id == currentMatch || m.id == jumpHighlight,
                                selectionMode = selectionMode,
                                selected = m.id in selected,
                                onClick = {
                                    if (selectionMode) {
                                        if (m.id in selected) selected.remove(m.id) else selected.add(m.id)
                                    }
                                },
                                onLongClick = { if (!selectionMode) menuFor = m },
                                onDeleteMissing = { a -> scope.launch { KeepStore.removeAttachment(context, m, a) } }
                            )
                            }
                        }
                    }
                }
                if (messagesLoaded && scheduledPending.isNotEmpty()) item(key = "__scheduled_strip") { ScheduledStrip(scheduledPending) }
                if (messagesLoaded && chatDrafts.isNotEmpty()) item(key = "__draft_strip") {
                    DraftStrip(chatDrafts, onEdit = { m ->
                        draftEditText = m.text
                        editingDraftId = m.id
                    })
                }
            }
        }
        // 載入更早訊息的轉動圈圈（像 Chrome 的下拉重新整理，顏色跟著主題）
        androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(
            state = pullState,
            isRefreshing = loadingOlder,
            modifier = Modifier.align(Alignment.TopCenter)
        )
        // 公告：浮在聊天內容上方，展開、收合、縮小都不推動訊息（像 LINE）
        if (announcements.isNotEmpty() && !selectionMode) {
            Box(
                if (announceMinimized) Modifier.align(Alignment.TopEnd)
                else Modifier.align(Alignment.TopCenter).fillMaxWidth()
            ) {
                ChatTextScope {
                    AnnouncementBar(
                        items = announcements,
                        expanded = !announceMinimized && announceExpanded,
                        minimized = announceMinimized,
                        onToggleExpand = { announceExpanded = !announceExpanded },
                        onMinimize = {
                            setAnnounceMinimized(true)
                            announceExpanded = false
                        },
                        onRestore = { setAnnounceMinimized(false) },
                        onOpen = { scrollTo(it.id) },
                        onLongPress = { announceMenuFor = it }
                    )
                }
            }
        }
        // F2：「新訊息」提示：點一下跳到最新；自己捲到底部時自動消失
        LaunchedEffect(showJumpToLatest) { if (!showJumpToLatest) newMessageHint = false }
        if (newMessageHint && !selectionMode && rows.isNotEmpty()) {
            androidx.compose.material3.Surface(
                onClick = {
                    newMessageHint = false
                    scope.launch { listState.animateScrollToItem(rows.lastIndex) }
                },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 3.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomBarDp + 16.dp)
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.chat_new_message_hint), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        // 「↓」跳到最新訊息：圓形，套用主題時用主題對聊天室浮動按鈕指定的顏色
        // 捲動時先收起來（固定不動的按鈕會干擾三星長截圖的拼接），停下來再出現
        if (!selectionMode && !autoScroll.active && !listState.isScrollInProgress && showJumpToLatest && rows.isNotEmpty()) {
            val t = LocalLineTheme.current
            SmallFloatingActionButton(
                onClick = { scope.launch { listState.animateScrollToItem(rows.lastIndex) } },
                shape = CircleShape,
                containerColor = t?.chatFloatingButton ?: t?.floatingButton ?: MaterialTheme.colorScheme.secondaryContainer,
                contentColor = t?.chatFloatingIcon ?: t?.floatingButtonIcon ?: MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = bottomBarDp + 16.dp)
            ) {
                Icon(Icons.Filled.ArrowDownward, contentDescription = stringResource(R.string.jump_latest))
            }
        }
        // 底部：打字框（或多選時的刪除列），蓋在背景與聊天內容上
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                // X13：寬螢幕時打字框限制最大寬度並置中
                .widthIn(max = InputMaxWidth)
                .fillMaxWidth()
                .onSizeChanged { bottomBarPx = it.height }
        ) {
            if (selectionMode) {
                Surface(tonalElevation = 3.dp) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = { confirmDelete = true },
                        enabled = selected.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) { Text(stringResource(R.string.delete_selected, selected.size)) }
                }
            }
            } else {
                ChatInputBar(
                    conversationKey,
                    refreshKey = messages.size,
                    readTipEnabled = longPressTipSeen && (openLineTipSeen || sourceApp == null),
                    pendingEditText = draftEditText,
                    onConsumeEdit = { draftEditText = null },
                    editingDraftId = editingDraftId,
                    onEditDone = { editingDraftId = null }
                )
            }
        }
        }
      }
    }
    }

    if (showBgEditor) {
        BackgroundEditorDialog(conversationKey) { showBgEditor = false }
    }

    // ── 長按選單：複製 / 選擇並複製 / 刪除 / 設為公告（或取消公告） ──
    menuFor?.let { m ->
        AlertDialog(
            onDismissRequest = { menuFor = null },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    MessageMenuOption(stringResource(R.string.msg_copy)) {
                        menuFor = null
                        clipboard.setText(AnnotatedString(m.text))
                        // Android 13 以上系統自己會顯示「已複製」
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            Toast.makeText(context, context.getString(R.string.copied), Toast.LENGTH_SHORT).show()
                        }
                    }
                    MessageMenuOption(stringResource(R.string.msg_select_copy)) {
                        menuFor = null
                        selectCopyFor = m
                    }
                    MessageMenuOption(stringResource(R.string.chat_action_delete)) {
                        menuFor = null
                        selected.clear()
                        selected.add(m.id)
                        selectionMode = true
                    }
                    // 存到收藏：文字與照片都帶過去，並標註來自哪個聊天室（收藏在「實驗室」關閉時不顯示）
                    if (keepOn) MessageMenuOption(stringResource(R.string.keep_save_to)) {
                        menuFor = null
                        scope.launch {
                            val atts = Attachments.decode(m.attachments)
                            if (atts.isNotEmpty()) KeepStore.addMedia(context, atts, m.text, sourceLabel = title)
                            else KeepStore.addText(context, m.text, sourceLabel = title)
                            Toast.makeText(context, context.getString(R.string.keep_saved_toast), Toast.LENGTH_SHORT).show()
                        }
                    }
                    // F3：「傳送了照片」而 Shizuku 沒在執行：可以直接打開 Shizuku
                    if (albumChatId != null && !ShizukuReaderAlias.direct && LineAlbumAlias.enabled(context) &&
                        LineAlbumAlias.isPhotoMessage(m.text) &&
                        ShizukuReaderAlias.state(context) != ShizukuReaderAlias.State.READY
                    ) MessageMenuOption(stringResource(R.string.shz_open_app)) {
                        menuFor = null
                        if (!ShizukuReaderAlias.openShizukuApp(context)) {
                            Toast.makeText(context, context.getString(R.string.shz_app_missing), Toast.LENGTH_SHORT).show()
                        }
                    }
                    if (LineAlbumAlias.isMediaMessage(m) && albumChatId != null) {
                        // N26：LINE 不再預先下載，要先在 LINE 打開過才讀得到
                        if (albumMatch?.map?.containsKey(m.id) != true) {
                            MessageMenuOption(stringResource(R.string.la_open_in_line)) {
                                menuFor = null
                                openLine(context, conversationKey, m.sourceApp)
                            }
                        }
                        // N25：手動指定、維持文字、恢復自動
                        if (albumOn && albumVisual.isNotEmpty()) {
                            MessageMenuOption(stringResource(R.string.la_pick)) {
                                menuFor = null
                                albumPickFor = m
                            }
                            fun setPick(id: String?) {
                                menuFor = null
                                LineAlbumAlias.setManualPick(context, albumChatId, m.timestamp, id)
                                albumManualTick++
                            }
                            if (albumMatch?.map?.containsKey(m.id) == true) {
                                MessageMenuOption(stringResource(R.string.la_pick_text)) { setPick(LineAlbumAlias.NONE) }
                            }
                            if (LineAlbumAlias.manualPicks(context, albumChatId).containsKey(m.timestamp)) {
                                MessageMenuOption(stringResource(R.string.la_pick_auto)) { setPick(null) }
                            }
                        }
                    }
                    val announced = m.announcedAt != null
                    MessageMenuOption(stringResource(if (announced) R.string.msg_unannounce else R.string.msg_announce)) {
                        menuFor = null
                        scope.launch {
                            dao.setAnnouncedAt(m.id, if (announced) null else System.currentTimeMillis())
                            if (!announced) setAnnounceMinimized(false)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { menuFor = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    // ── N25：從 LINE 相簿選擇圖片 ──
    albumPickFor?.let { m ->
        if (albumChatId == null) return@let
        AlbumPickDialog(albumChatId, albumVisual, m.timestamp, onDismiss = { albumPickFor = null }) { item ->
            albumPickFor = null
            LineAlbumAlias.setManualPick(context, albumChatId, m.timestamp, item.id)
            albumManualTick++
        }
    }

    // ── 公告區長按：跳到該則訊息 / 取消公告 ──
    announceMenuFor?.let { m ->
        AlertDialog(
            onDismissRequest = { announceMenuFor = null },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    MessageMenuOption(stringResource(R.string.msg_jump)) {
                        announceMenuFor = null
                        scrollTo(m.id)
                    }
                    MessageMenuOption(stringResource(R.string.msg_unannounce)) {
                        announceMenuFor = null
                        scope.launch { dao.setAnnouncedAt(m.id, null) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { announceMenuFor = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    // ── 選擇並複製：顯示全文，可以自己反白選取一部分 ──
    selectCopyFor?.let { m ->
        AlertDialog(
            onDismissRequest = { selectCopyFor = null },
            title = { Text(stringResource(R.string.msg_select_copy)) },
            text = {
                DoubleTapSelect {
                    SelectionContainer {
                        Text(
                            text = m.text,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState())
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectCopyFor = null }) { Text(stringResource(R.string.close)) }
            }
        )
    }

    // ── 多選刪除：確認 ──
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.chat_action_delete),
            text = stringResource(R.string.delete_selected_msg, selected.size),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                val ids = selected.toList()
                scope.launch {
                    dao.deleteByIds(ids)
                    exitSelection()
                }
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

/** 聊天室內搜尋列：輸入框、第幾筆／共幾筆、往上（較舊）／往下（較新） */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    position: Int,
    count: Int,
    onOlder: () -> Unit,
    onNewer: () -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    TopAppBar(
        colors = themedTopBarColors(),
        modifier = Modifier.themeHeader(),
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
            }
        },
        title = {
            val color = LocalContentColor.current
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        stringResource(R.string.chat_search_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = color.copy(alpha = 0.6f)
                    )
                }
                DoubleTapSelect {
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = color),
                        cursorBrush = SolidColor(color),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                    )
                }
            }
        },
        actions = {
            if (query.isNotBlank()) {
                Text(
                    if (count == 0) "0" else "${position + 1}/$count",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            IconButton(onClick = onOlder, enabled = position > 0) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.chat_search_older))
            }
            IconButton(onClick = onNewer, enabled = count > 0 && position < count - 1) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.chat_search_newer))
            }
        }
    )
}

private fun openLine(context: Context, conversationKey: String, sourceApp: String) {
    if (LineLauncher.open(context, conversationKey, sourceApp) == LineLauncher.Result.NOT_INSTALLED) {
        Toast.makeText(context, context.getString(R.string.line_not_installed), Toast.LENGTH_SHORT).show()
    }
}

/**
 * 聊天室底部的打字框：
 * - 這個聊天室最近收過通知（能用 LINE 的「回覆」）：右側是「傳送」，直接送出並記在右側
 * - 沒有最近的通知：右側是「分享到 LINE」，直接打開 LINE 的「選擇傳送對象」並帶入文字，手動選人後送出
 *   （分享出去的訊息無法確認最後有沒有送出，所以不記錄）
 * 套用 LINE 主題時，背景、文字與傳送按鈕用主題的設定。
 * 開發者選項開啟「延遲發送」時：長按傳送鈕可以排定送出時間。
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun ChatInputBar(
    conversationKey: String,
    refreshKey: Int,
    readTipEnabled: Boolean = false,
    /** 收藏：送出就存進收藏，可以選影片與檔案 */
    keep: Boolean = false,
    /** 放在有底部導覽列的分頁裡：系統導覽列的空間由導覽列處理，這裡只讓開鍵盤 */
    inTab: Boolean = false,
    pendingEditText: String? = null,
    onConsumeEdit: () -> Unit = {},
    editingDraftId: Long? = null,
    onEditDone: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val t = LocalLineTheme.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    // 圖片格子是否展開、已選的照片
    var pickerOpen by remember { mutableStateOf(false) }
    val picked = remember { mutableStateListOf<GalleryItem>() }
    // 有新訊息（新通知）進來時重新判斷能不能直接回覆
    val canReply = remember(conversationKey, refreshKey) { !keep && LineLauncher.canReply(conversationKey) }
    // 延遲發送（開發者選項測試）
    val delayOn by remember { SettingsRepository(context).settings.map { it.delayOn } }
        .collectAsStateWithLifecycle(initialValue = false)
    var delayMenu by remember { mutableStateOf(false) }
    var customTime by remember { mutableStateOf(false) }
    // 草稿模式（上拉切換）、首次對話框、該聊天室的草稿
    var draftMode by remember { mutableStateOf(false) }
    var introDialog by remember { mutableStateOf(false) }
    val delayIntroShown by remember { SettingsRepository(context).settings.map { it.delayIntroShown } }
        .collectAsStateWithLifecycle(initialValue = true)
    LaunchedEffect(delayOn) { if (!delayOn) draftMode = false }
    // 訊息分頁鉛筆提示：載入並保存這個聊天室輸入框的草稿（收藏頁不處理）
    if (!keep) {
        LaunchedEffect(conversationKey) {
            val saved = AppDatabase.get(context).messageDao().getInputDraft(conversationKey)
            if (!saved.isNullOrEmpty() && text.isEmpty()) text = saved
            snapshotFlow { text }.collect { v ->
                AppDatabase.get(context).messageDao().setInputDraft(conversationKey, v)
            }
        }
    }
    // 在對話區點草稿 → 把草稿文字載入輸入框編輯
    LaunchedEffect(pendingEditText) {
        if (pendingEditText != null) {
            text = pendingEditText
            onConsumeEdit()
        }
    }
    fun scheduleAt(sendAt: Long) {
        val toSend = text.trim()
        if (toSend.isEmpty()) return
        text = ""
        scope.launch {
            val title = AppDatabase.get(context).messageDao().latestInConversation(conversationKey, 1)
                .firstOrNull()?.conversationTitle.orEmpty()
            DelaySender.schedule(context, conversationKey, title, toSend, sendAt)
            Toast.makeText(
                context,
                context.getString(R.string.delay_scheduled, formatClock(sendAt)),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    // 草稿模式：把輸入框的文字存成草稿（本機、沒有時間）
    fun saveDraft() {
        val toSave = text.trim()
        if (toSave.isEmpty()) return
        text = ""
        scope.launch {
            val title = AppDatabase.get(context).messageDao().latestInConversation(conversationKey, 1)
                .firstOrNull()?.conversationTitle.orEmpty()
            AppDatabase.get(context).scheduledDao().insert(
                com.mokuyueh.msgboxkeeper2026.data.ScheduledMessage(
                    conversationKey = conversationKey,
                    conversationTitle = title,
                    text = toSave,
                    createdAt = System.currentTimeMillis(),
                    sendAt = 0L,
                    status = com.mokuyueh.msgboxkeeper2026.data.ScheduledMessage.DRAFT
                )
            )
        }
    }

    // 收藏的迴紋針：跳出選單列出手機裡所有的檔案管理 APP（我的檔案、Solid Explorer…），可選多個任何檔案，
    // 存一份到手機的 MsgBoxKeeper 資料夾
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data ?: return@rememberLauncherForActivityResult
        val uris = buildList {
            data.clipData?.let { clip -> for (i in 0 until clip.itemCount) clip.getItemAt(i).uri?.let { add(it) } }
            if (isEmpty()) data.data?.let { add(it) }
        }
        if (uris.isNotEmpty()) scope.launch {
            val saved = uris.mapNotNull { KeepStore.copyIn(context, it) }
            val visual = saved.filter { it.isVisual }
            if (visual.isNotEmpty()) KeepStore.addMedia(context, visual)
            KeepStore.addFiles(context, saved.filterNot { it.isVisual })
            if (saved.size < uris.size) Toast.makeText(context, context.getString(R.string.keep_save_failed), Toast.LENGTH_SHORT).show()
        }
    }
    // 迴紋針：本 APP 自己列出能提供檔案的 APP，點哪個就直接打開哪個（不會被強制用系統「檔案」開啟）
    var fileAppList by remember { mutableStateOf<List<FileApp>?>(null) }
    fun launchWith(app: FileApp) {
        try {
            pickFiles.launch(fileAppIntent(app))
        } catch (_: Exception) {
            Toast.makeText(context, context.getString(R.string.media_no_app), Toast.LENGTH_SHORT).show()
        }
    }
    fun launchFilePicker() {
        val apps = fileApps(context)
        when (apps.size) {
            0 -> {
                // 找不到任何 APP：用系統的選檔畫面
                val get = Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                runCatching { pickFiles.launch(get) }.onFailure {
                    Toast.makeText(context, context.getString(R.string.media_no_app), Toast.LENGTH_SHORT).show()
                }
            }
            1 -> launchWith(apps[0])
            else -> fileAppList = apps
        }
    }
    fileAppList?.let { apps ->
        FileAppDialog(apps, onPick = { fileAppList = null; launchWith(it) }, onDismiss = { fileAppList = null })
    }
    if (customTime) {
        DelayTimeDialog(onDismiss = { customTime = false }, onPick = { at -> customTime = false; scheduleAt(at) })
    }
    if (introDialog) {
        DelayIntroDialog(
            onDismiss = { introDialog = false },
            onConfirm = { dontShow ->
                introDialog = false
                if (dontShow) scope.launch { SettingsRepository(context).setDelayIntroShown(true) }
                delayMenu = true
            }
        )
    }

    fun share(toShare: String) {
        if (LineLauncher.shareText(context, toShare, conversationKey)) {
            text = ""
        } else {
            Toast.makeText(context, context.getString(R.string.line_not_installed), Toast.LENGTH_SHORT).show()
        }
    }

    /** 照片分享到 LINE，並在聊天室右邊留一則記錄（指向相簿原圖） */
    fun shareMedia() {
        val items = picked.toList()
        val caption = text.trim()
        // LINE 接收分享的照片時會丟掉一起帶的文字：文字改成先複製，請使用者在 LINE 貼上
        if (!LineLauncher.shareMedia(context, items.map { it.uri }, "", conversationKey = conversationKey)) {
            Toast.makeText(context, context.getString(R.string.line_not_installed), Toast.LENGTH_SHORT).show()
            return
        }
        if (caption.isNotEmpty()) {
            context.getSystemService(android.content.ClipboardManager::class.java)
                ?.setPrimaryClip(android.content.ClipData.newPlainText("MsgBox", caption))
            Toast.makeText(context, context.getString(R.string.chat_text_copied_hint), Toast.LENGTH_LONG).show()
        }
        scope.launch {
            val dao = AppDatabase.get(context).messageDao()
            val last = dao.latestInConversation(conversationKey, 1).firstOrNull() ?: return@launch
            dao.insertAll(
                listOf(
                    MessageEntity(
                        sourceApp = last.sourceApp,
                        conversationKey = conversationKey,
                        conversationTitle = last.conversationTitle,
                        isGroup = last.isGroup,
                        sender = context.getString(R.string.notif_me),
                        text = caption,
                        timestamp = System.currentTimeMillis(),
                        fromMe = true,
                        attachments = Attachments.encode(items.map { it.toAttachment() })
                    )
                )
            )
        }
        picked.clear()
        text = ""
        pickerOpen = false
    }

    fun saveToKeep() {
        val items = picked.toList()
        val caption = text.trim()
        scope.launch {
            if (items.isNotEmpty()) KeepStore.addMedia(context, items.map { it.toAttachment() }, caption)
            else KeepStore.addText(context, caption)
        }
        picked.clear()
        text = ""
        pickerOpen = false
    }

    val textColor = t?.inputTextColor ?: MaterialTheme.colorScheme.onSurface
    val hintColor = t?.inputHintColor ?: MaterialTheme.colorScheme.onSurfaceVariant
    val iconColor = t?.sendButtonColor ?: MaterialTheme.colorScheme.primary
    // 迴紋針等小圖示：主題有指定就用主題的顏色
    val toolColor = t?.inputIconTint ?: hintColor
    // 主題的相片按鈕圖（一般／展開中）
    val photoIcon = remember(t) { t?.inputPhotoIcon?.let { ThemeImages.bitmap(it) } }
    val photoIconSelected = remember(t) { t?.inputPhotoIconSelected?.let { ThemeImages.bitmap(it) } }
    // 輸入框底色：文字是淺色時用深一點的半透明底，文字是深色時用白色半透明底
    val fieldColor = if (t != null) {
        if (textColor.luminance() > 0.5f) Color.Black.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.85f)
    } else MaterialTheme.colorScheme.surfaceContainerHighest
    val barModifier = if (t != null) {
        if (t.inputBackgroundPattern) Modifier.themePattern(t.inputBackground, t.listBackground)
        else Modifier.background(t.listBackground ?: MaterialTheme.colorScheme.surface).themeNinePatch(t.inputBackground)
    } else Modifier

    // 圖片格子展開時，返回鍵先收起格子
    BackHandler(enabled = pickerOpen) { pickerOpen = false }

    Surface(tonalElevation = if (t == null) 3.dp else 0.dp, color = if (t == null) MaterialTheme.colorScheme.surface else Color.Transparent) {
        Column(
            barModifier
                .fillMaxWidth()
                .then(if (inTab || pickerOpen) Modifier else Modifier.navigationBarsPadding())
                .then(if (pickerOpen) Modifier else Modifier.imePadding())
        ) {
            SelectedStrip(picked) { picked.remove(it) }
            Row(
                Modifier.padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 圖片按鈕：展開／收起相簿格子
                IconButton(onClick = {
                    pickerOpen = !pickerOpen
                    if (pickerOpen) { keyboard?.hide(); focus.clearFocus() }
                }) {
                    val themed = if (pickerOpen) photoIconSelected ?: photoIcon else photoIcon
                    if (themed != null) {
                        // 套用 LINE 主題：用主題自己的相片按鈕圖
                        Image(
                            themed.asImageBitmap(),
                            contentDescription = stringResource(R.string.media_button),
                            modifier = Modifier.size(themePxToDp(themed.width).coerceAtMost(40.dp), themePxToDp(themed.height).coerceAtMost(40.dp))
                        )
                    } else {
                        Icon(Icons.Filled.Image, contentDescription = stringResource(R.string.media_button), tint = if (pickerOpen) iconColor else toolColor)
                    }
                }
                if (keep) {
                    IconButton(onClick = { launchFilePicker() }) {
                        Icon(Icons.Filled.AttachFile, contentDescription = stringResource(R.string.keep_attach_file), tint = toolColor)
                    }
                }
                // weight 要放在 Row 的直接子元件上（提示泡泡外層還包了一層 Box，放在裡面不會生效）
                Box(Modifier.weight(1f)) {
                OneTimeTip(
                    Tips.CHAT_INPUT_READ,
                    stringResource(R.string.tip_chat_input_read),
                    enabled = readTipEnabled && !keep
                ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(fieldColor)
                        .padding(horizontal = 16.dp, vertical = 11.dp)
                ) {
                    if (text.isEmpty()) {
                        Text(
                            stringResource(if (keep) R.string.keep_input_hint else R.string.notif_reply_hint),
                            color = hintColor,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    DoubleTapSelect {
                        BasicTextField(
                            value = text,
                            onValueChange = { text = it },
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = textColor),
                            cursorBrush = SolidColor(textColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                // 點打字框打字時收起圖片格子
                                .onFocusChanged { if (it.isFocused) pickerOpen = false }
                        )
                    }
                }
                }
                }
                Spacer(Modifier.width(8.dp))
                val hasMedia = picked.isNotEmpty()
                val enabled = ((text.isNotBlank() || hasMedia) && !sending) || editingDraftId != null
                // 收藏：存進收藏；有選照片：分享到 LINE（綠色）；最近收過通知：直接回覆；否則分享到 LINE
                val shareMode = !keep && (hasMedia || !canReply)
                val buttonColor = if (shareMode) LINE_GREEN else (t?.sendButtonColor ?: MaterialTheme.colorScheme.primary)
                // 長按傳送鈕：延遲發送（只有能直接回覆、而且是純文字時）
                val canDelay = delayOn && !keep && canReply && !hasMedia && text.isNotBlank() && !sending
                val draftSwipe = delayOn && !keep
                val draftActive = draftMode && !keep && !hasMedia
                val sendOffsetY = remember { Animatable(0f) }
                Box {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (enabled) buttonColor else buttonColor.copy(alpha = 0.4f))
                        .pointerInput(draftSwipe) {
                            if (draftSwipe) {
                                val threshold = 24.dp.toPx()
                                val maxPull = 14.dp.toPx()
                                var dy = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { dy = 0f },
                                    onDragEnd = {
                                        // 滑過門檻就切到下一個模式（同方向連續滑動即可循環）
                                        if (kotlin.math.abs(dy) > threshold) draftMode = !draftMode
                                        scope.launch { sendOffsetY.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 600f)) }
                                    },
                                    onDragCancel = { scope.launch { sendOffsetY.animateTo(0f) } }
                                ) { change, amount ->
                                    change.consume()
                                    dy += amount
                                    // 圖示跟著手指移動（限制在按鈕內），放開回彈
                                    scope.launch { sendOffsetY.snapTo(dy.coerceIn(-maxPull, maxPull)) }
                                }
                            }
                        }
                        .combinedClickable(
                            enabled = enabled,
                            onLongClick = if (canDelay && editingDraftId == null) ({ if (delayIntroShown) delayMenu = true else introDialog = true }) else null
                        ) {
                            val toSend = text.trim()
                            when {
                                editingDraftId != null -> {
                                    val id = editingDraftId
                                    val newText = toSend
                                    scope.launch {
                                        val dao = AppDatabase.get(context).scheduledDao()
                                        if (newText.isEmpty()) dao.deleteById(id) else dao.updateText(id, newText)
                                        text = ""
                                        onEditDone()
                                    }
                                }
                                keep -> saveToKeep()
                                draftActive -> saveDraft()
                                hasMedia -> shareMedia()
                                !canReply -> share(toSend)
                                else -> {
                                    sending = true
                                    scope.launch {
                                        val ok = ReplySender.send(context, conversationKey, toSend)
                                        sending = false
                                        if (ok) {
                                            text = ""
                                        } else {
                                            // 直接送不出去（例如通知已失效）：改用分享到 LINE
                                            Toast.makeText(context, context.getString(R.string.reply_fallback_share), Toast.LENGTH_SHORT).show()
                                            share(toSend)
                                        }
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        when {
                            editingDraftId != null -> Icons.Filled.Check
                            draftActive -> Icons.Filled.Edit
                            shareMode -> Icons.Filled.Share
                            else -> Icons.AutoMirrored.Filled.Send
                        },
                        contentDescription = stringResource(
                            when {
                                editingDraftId != null -> R.string.confirm
                                keep -> R.string.keep_save
                                draftActive -> R.string.delay_title
                                shareMode -> if (Instagram.isKey(conversationKey)) R.string.share_to_ig else R.string.share_to_line
                                else -> R.string.notif_reply
                            }
                        ),
                        tint = Color.White,
                        modifier = Modifier.graphicsLayer { translationY = sendOffsetY.value }
                    )
                }
                DropdownMenu(expanded = delayMenu, onDismissRequest = { delayMenu = false }) {
                    Text(
                        stringResource(R.string.delay_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    listOf(
                        1 to R.string.delay_opt_1m,
                        10 to R.string.delay_opt_10m,
                        30 to R.string.delay_opt_30m,
                        60 to R.string.delay_opt_1h,
                        180 to R.string.delay_opt_3h,
                        360 to R.string.delay_opt_6h
                    ).forEach { (minutes, label) ->
                        DropdownMenuItem(
                            text = { Text(stringResource(label)) },
                            onClick = {
                                delayMenu = false
                                scheduleAt(System.currentTimeMillis() + minutes * 60_000L)
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delay_opt_custom)) },
                        onClick = {
                            delayMenu = false
                            customTime = true
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    // 灰色小字提醒：時間可能有誤差、無法確認 LINE 是否送出
                    Text(
                        stringResource(R.string.delay_menu_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).widthIn(max = 240.dp)
                    )
                }
                }
            }
            if (pickerOpen) {
                MediaPickerPanel(
                    includeVideo = keep,
                    selected = picked,
                    onChange = { list -> picked.clear(); picked.addAll(list) },
                    onClose = { pickerOpen = false },
                    modifier = if (inTab) Modifier else Modifier.navigationBarsPadding()
                )
            }
        }
    }
}

/** LINE 的品牌綠（分享到 LINE 按鈕） */
private val LINE_GREEN = Color(0xFF06C755)

private fun dayNumber(timestamp: Long): Long {
    val c = Calendar.getInstance().apply { timeInMillis = timestamp }
    return c.get(Calendar.YEAR) * 1000L + c.get(Calendar.DAY_OF_YEAR)
}

/** 公告區：預設顯示最新一則，可展開看全部，也可以縮成小圖示；長按公告可取消 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AnnouncementBar(
    items: List<MessageEntity>,
    expanded: Boolean,
    minimized: Boolean,
    onToggleExpand: () -> Unit,
    onMinimize: () -> Unit,
    onRestore: () -> Unit,
    onOpen: (MessageEntity) -> Unit,
    onLongPress: (MessageEntity) -> Unit
) {
    if (minimized) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(end = 12.dp, top = 4.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.clickable(onClick = onRestore)
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Campaign,
                        contentDescription = stringResource(R.string.announcement),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(items.size.toString(), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        return
    }

    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column {
            val shown = if (expanded) items else items.take(1)
            shown.forEachIndexed { index, m ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(onClick = { onOpen(m) }, onLongClick = { onLongPress(m) })
                        .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = m.text,
                            maxLines = if (expanded) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = m.sender + " · " + formatTime(m.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (index == 0) {
                        if (items.size > 1) {
                            IconButton(onClick = onToggleExpand) {
                                Icon(
                                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = stringResource(if (expanded) R.string.cd_collapse else R.string.cd_expand)
                                )
                            }
                        }
                        IconButton(onClick = onMinimize) {
                            Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.cd_minimize))
                        }
                    }
                }
            }
            if (!expanded && items.size > 1) {
                Text(
                    text = stringResource(R.string.announcement_count, items.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 46.dp, bottom = 6.dp)
                )
            }
        }
    }
}

@Composable
internal fun DayHeader(label: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val t = LocalLineTheme.current
        if (t?.dateBar != null) {
            // LINE 主題的日期標籤
            Text(
                text = label,
                modifier = Modifier
                    .themeNinePatch(t.dateBar)
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = t.dateTextColor ?: Color.White
            )
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MessageBubble(
    message: MessageEntity,
    showSender: Boolean,
    highlighted: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    /** 附件的原檔遺失、按了提示裡的「刪除」 */
    onDeleteMissing: (Attachment) -> Unit = {}
) {
    // 一般模式：長按訊息本身跳出選單；多選模式：點整列切換勾選
    val press = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (selectionMode) press else Modifier),
        verticalAlignment = Alignment.Top
    ) {
        if (selectionMode) {
            Icon(
                if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(top = 8.dp, end = 8.dp)
            )
        }

        if (message.fromMe) {
            // 自己的訊息：跟 LINE 一樣靠右對齊，時間緊貼在泡泡左下方；左邊留空，泡泡最寬約八成
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 56.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = formatClock(message.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalLineTheme.current?.timeColor ?: MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
                val attachments = remember(message.attachments) { Attachments.decode(message.attachments) }
                Column(Modifier.weight(1f, fill = false).widthIn(max = BubbleMaxWidth), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // 照片、影片排成格子，檔案一列一個（點照片放大、點影片與檔案用其他 APP 打開）
                    val visual = attachments.filter { it.isVisual }
                    if (visual.isNotEmpty()) {
                        AttachmentBlock(visual, message, onLongClick = { if (!selectionMode) onLongClick() }, onDeleteMissing = onDeleteMissing)
                    }
                    val files = attachments.filterNot { it.isVisual }
                    if (message.text.isNotBlank() || files.isNotEmpty() || message.sourceLabel != null) {
                        BubbleFrame(
                            send = true,
                            highlighted = highlighted,
                            modifier = if (selectionMode) Modifier else press
                        ) { color, framed ->
                            Column {
                                message.sourceLabel?.let {
                                    Text(
                                        "💬 " + stringResource(R.string.keep_from, it),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = color.copy(alpha = 0.75f),
                                        modifier = Modifier.padding(start = if (framed) 4.dp else 14.dp, end = if (framed) 4.dp else 14.dp, top = if (framed) 2.dp else 8.dp)
                                    )
                                }
                                if (files.isNotEmpty()) {
                                    AttachmentBlock(files, message, onLongClick = { if (!selectionMode) onLongClick() }, onDeleteMissing = onDeleteMissing, contentColor = color)
                                }
                                if (message.text.isNotBlank()) BubbleContent(message.text, color, framed, send = true)
                            }
                        }
                    }
                }
            }
        } else {
            // 群組：左邊顯示發話者頭貼與名字（像 LINE 一樣）
            if (showSender) {
                Avatar(
                    name = message.sender,
                    isGroup = false,
                    imageKey = AvatarStore.personKey(message.sourceApp, message.sender),
                    size = 34.dp
                )
                Spacer(Modifier.width(8.dp))
            }
            Column(Modifier.weight(1f)) {
                if (showSender) {
                    Text(
                        text = message.sender,
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalLineTheme.current?.nameColor ?: MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    val sticker = message.stickerUrl
                    val albumMatch = LocalAlbumMatch.current
                    val albumItem = albumMatch?.map?.get(message.id)
                    if (albumItem != null && albumMatch != null) {
                        // A9：依時間對到的 LINE 圖片，直接顯示成圖（點開看大圖；長按照常跳選單）
                        AlbumThumb(
                            albumMatch.chatId, albumItem,
                            Modifier.width(200.dp).aspectRatio(1f),
                            onLongClick = { if (!selectionMode) onLongClick() else onClick() }
                        ) { if (selectionMode) onClick() else albumMatch.onOpen(albumItem) }
                    } else if (sticker != null) {
                        // 貼圖跟 LINE 一樣不加對話框
                        Box(if (selectionMode) Modifier else press) {
                            StickerImage(sticker, message.text, 140.dp)
                        }
                    } else {
                        // K5：收到的訊息附了圖（例如 IG 的 Reel／貼文縮圖）時，圖放在文字泡泡上方
                        val recvAtts = remember(message.attachments) { Attachments.decode(message.attachments) }
                        val recvVisual = recvAtts.filter { it.isVisual }
                        val igThumb = if (com.mokuyueh.msgboxkeeper2026.data.Instagram.isKey(message.conversationKey)) recvVisual.firstOrNull() else null
                        if (igThumb != null) {
                            // 1.3.3.1 M1／M2：IG 分享的縮圖和文字合成一張預覽卡片（像連結預覽，只預覽、不放大）
                            BubbleFrame(
                                send = false,
                                highlighted = highlighted,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .widthIn(max = BubbleMaxWidth)
                                    .then(if (selectionMode) Modifier else press)
                            ) { color, framed -> IgPreviewContent(igThumb, message.text, color, framed) }
                        } else
                        Column(
                            Modifier.weight(1f, fill = false).widthIn(max = BubbleMaxWidth),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (recvVisual.isNotEmpty()) {
                                AttachmentBlock(recvVisual, message, onLongClick = { if (!selectionMode) onLongClick() }, onDeleteMissing = onDeleteMissing)
                            }
                            // 網址可以直接點，用預設瀏覽器或對應的 APP 開啟
                            BubbleFrame(
                                send = false,
                                highlighted = highlighted,
                                modifier = if (selectionMode) Modifier else press
                            ) { color, framed -> BubbleContent(message.text, color, framed, send = false) }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = formatClock(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalLineTheme.current?.timeColor ?: MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (message.announcedAt != null) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Filled.Campaign,
                            contentDescription = stringResource(R.string.announcement),
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

/**
 * 對話框外框：套用 LINE 主題時用主題的對話框圖片（九宮格），否則用原本的圓角泡泡。
 * content 拿到「文字顏色」與「是否已經由外框留好內距」。
 */
@Composable
internal fun BubbleFrame(
    send: Boolean,
    highlighted: Boolean,
    modifier: Modifier,
    content: @Composable (Color, Boolean) -> Unit
) {
    val t = LocalLineTheme.current
    val file = if (send) t?.sendBalloon else t?.recvBalloon
    if (t != null && file != null && !highlighted) {
        val p = if (send) t.sendPadding else t.recvPadding
        Box(
            modifier
                .themeNinePatch(file)
                .padding(start = p[0].dp, top = p[1].dp, end = p[2].dp, bottom = p[3].dp)
        ) {
            content((if (send) t.sendTextColor else t.recvTextColor) ?: Color.Black, true)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = if (send) RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
            else RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
            color = when {
                highlighted -> MaterialTheme.colorScheme.tertiaryContainer
                send -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            }
        ) {
            content(
                if (send) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                false
            )
        }
    }
}

/** 泡泡裡的文字；有網址的話下面接連結預覽卡片（LINE 樣式）。framed＝外框已留好內距 */
@Composable
private fun BubbleContent(text: String, contentColor: Color, framed: Boolean = false, send: Boolean = false) {
    val url = remember(text) { LinkFinder.firstUrl(text) }
    // 套用 LINE 主題時，連結與預覽卡片的文字照主題對「自己／對方訊息」指定的顏色
    val t = LocalLineTheme.current
    val linkColor = if (send) t?.sendLinkColor else t?.recvLinkColor
    Column {
        Text(
            text = rememberLinkified(text, linkColor),
            modifier = (if (url != null) Modifier.widthIn(max = LinkPreviewWidth) else Modifier)
                .padding(horizontal = if (framed) 4.dp else 14.dp, vertical = if (framed) 2.dp else 10.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor
        )
        if (url != null) {
            LinkPreviewSection(
                url,
                contentColor,
                titleColor = if (send) t?.sendUrlTitleColor else t?.recvUrlTitleColor,
                subColor = if (send) t?.sendUrlSubColor else t?.recvUrlSubColor
            )
        }
    }
}

@Composable
private fun MessageMenuOption(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** 排定要延遲發送的訊息：虛線框＋預定時間，長按可立即送出或取消 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScheduledStrip(items: List<com.mokuyueh.msgboxkeeper2026.data.ScheduledMessage>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dash = MaterialTheme.colorScheme.primary
    Column(
        Modifier.fillMaxWidth().padding(start = 60.dp, end = 12.dp, top = 6.dp),
        horizontalAlignment = Alignment.End
    ) {
        items.forEach { m ->
            var menu by remember(m.id) { mutableStateOf(false) }
            Box {
                Column(
                    Modifier
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f))
                        .drawBehind {
                            drawRoundRect(
                                color = dash,
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = 1.5.dp.toPx(),
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                                )
                            )
                        }
                        .combinedClickable(onClick = {}, onLongClick = { menu = true })
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(m.text, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(
                        "🕒 " + stringResource(R.string.delay_pending_at, formatClock(m.sendAt)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delay_send_now)) },
                        onClick = {
                            menu = false
                            scope.launch { DelaySender.sendNow(context, m.id) }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delay_cancel)) },
                        onClick = {
                            menu = false
                            scope.launch { DelaySender.cancel(context, m.id) }
                        }
                    )
                }
            }
        }
    }
}

/** 定時發送：自訂時間（選幾點幾分，已經過了就是明天的那個時間，上限 12 小時內） */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DelayTimeDialog(onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val context = LocalContext.current
    val now = remember { Calendar.getInstance() }
    val state = androidx.compose.material3.rememberTimePickerState(
        initialHour = now.get(Calendar.HOUR_OF_DAY),
        initialMinute = now.get(Calendar.MINUTE),
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delay_opt_custom)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                androidx.compose.material3.TimePicker(state = state)
                Text(
                    stringResource(R.string.delay_custom_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val c = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, state.hour)
                    set(Calendar.MINUTE, state.minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1)
                // 上限 12 小時：超過就擋下並提醒
                if (c.timeInMillis - System.currentTimeMillis() > 12 * 60 * 60 * 1000L) {
                    Toast.makeText(context, context.getString(R.string.delay_custom_too_long), Toast.LENGTH_SHORT).show()
                } else {
                    onPick(c.timeInMillis)
                }
            }) { Text(stringResource(R.string.confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}


/** 草稿（各聊天室內）：虛線框、左側小飛機、沒有時間；點一下編輯，長按送出或刪除 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DraftStrip(
    items: List<com.mokuyueh.msgboxkeeper2026.data.ScheduledMessage>,
    onEdit: (com.mokuyueh.msgboxkeeper2026.data.ScheduledMessage) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dash = MaterialTheme.colorScheme.tertiary
    fun sendNow(m: com.mokuyueh.msgboxkeeper2026.data.ScheduledMessage) {
        scope.launch {
            val key = m.conversationKey
            val ok = LineLauncher.canReply(key) && ReplySender.send(context, key, m.text)
            if (ok) AppDatabase.get(context).scheduledDao().deleteById(m.id)
            else if (LineLauncher.shareText(context, m.text, key)) AppDatabase.get(context).scheduledDao().deleteById(m.id)
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(start = 60.dp, end = 12.dp, top = 6.dp),
        horizontalAlignment = Alignment.End
    ) {
        items.forEach { m ->
            var menu by remember(m.id) { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                // 圓圈小飛機：點擊＝立即送出（可直接回覆就回覆，否則分享）
                Box(
                    Modifier
                        .padding(end = 6.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable { sendNow(m) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.notif_reply),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Box {
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f))
                            .drawBehind {
                                drawRoundRect(
                                    color = dash,
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                                        width = 1.5.dp.toPx(),
                                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                                    )
                                )
                            }
                            // 單次點擊無反應；長按才叫出選單
                            .combinedClickable(onClick = {}, onLongClick = { menu = true })
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            m.text,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            stringResource(R.string.draft_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.draft_edit)) },
                            onClick = { menu = false; onEdit(m) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delay_send_now)) },
                            onClick = { menu = false; sendNow(m) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delay_draft_delete)) },
                            onClick = {
                                menu = false
                                scope.launch { AppDatabase.get(context).scheduledDao().deleteById(m.id) }
                            }
                        )
                    }
                }
            }
        }
    }
}

/** 定時發送：首次使用說明（含「不再顯示」） */
@Composable
private fun DelayIntroDialog(onDismiss: () -> Unit, onConfirm: (Boolean) -> Unit) {
    var dontShow by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delay_intro_title)) },
        text = {
            Column {
                Text(stringResource(R.string.delay_intro_body), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { dontShow = !dontShow }
                ) {
                    Checkbox(checked = dontShow, onCheckedChange = { dontShow = it })
                    Text(stringResource(R.string.delay_intro_dont_show), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(dontShow) }) { Text(stringResource(R.string.delay_intro_ok)) }
        }
    )
}

/** N14：IG 預覽卡片縮圖的暫存與尺寸 */
private object IgThumbs {
    /** 小於這個大小的圖直接讀（通知附的縮圖約 30～50 KB，幾毫秒就好） */
    private const val QUICK_BYTES = 300 * 1024L
    private val ratios = java.util.concurrent.ConcurrentHashMap<String, Float>()
    private val cache = object : android.util.LruCache<String, android.graphics.Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: android.graphics.Bitmap) = value.allocationByteCount
    }

    fun ratio(file: java.io.File): Float = ratios.getOrPut(file.path) {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.path, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) 1f
        else (o.outWidth.toFloat() / o.outHeight).coerceIn(0.8f, 1.91f)
    }

    fun quick(file: java.io.File): android.graphics.Bitmap? =
        cache.get(file.path) ?: if (file.length() <= QUICK_BYTES) load(file) else null

    fun load(file: java.io.File): android.graphics.Bitmap? =
        cache.get(file.path) ?: runCatching { android.graphics.BitmapFactory.decodeFile(file.path) }.getOrNull()
            ?.also { cache.put(file.path, it) }
}

/**
 * 1.3.3.1 M1：IG 分享的貼文／Reel 預覽卡片：上面縮圖、下面「傳送了 1 段 Reel 給你」這類文字。
 * 縮圖解析度低，只當預覽用：不能點開放大（M2）。Reel 中間加播放圖示。
 */
@Composable
private fun IgPreviewContent(thumb: com.mokuyueh.msgboxkeeper2026.data.Attachment, text: String, contentColor: Color, framed: Boolean) {
    val context = LocalContext.current
    // N14：第一次排版就用正確的比例與圖片（小圖直接讀，讀過的留在記憶體），卡片高度不會先後不同——
    // 高度一變，捲動截圖的接縫就會錯位
    val file = remember(thumb.uri) { com.mokuyueh.msgboxkeeper2026.data.KeepStore.fileOf(context, thumb) }
    val bitmap by produceState(initialValue = remember(file?.path) { file?.let { IgThumbs.quick(it) } }, file?.path) {
        if (value == null && file != null) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { IgThumbs.load(file) }
        }
    }
    val isReel = remember(text) { Regex("reel|リール|릴스", RegexOption.IGNORE_CASE).containsMatchIn(text) }
    // 圖片比例（限制在直長 4:5 到橫寬 1.91:1 之間）；先只讀檔案開頭的尺寸，不用等整張圖載入
    val ratio = remember(file?.path) { file?.let { IgThumbs.ratio(it) } ?: 1f }
    Column(Modifier.width(LinkPreviewWidth)) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(if (framed) 4.dp else 0.dp)
                .aspectRatio(ratio)
                .clip(RoundedCornerShape(if (framed) 10.dp else 14.dp))
                .background(contentColor.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center
        ) {
            bitmap?.let {
                Image(
                    it.asImageBitmap(), contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isReel) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                }
            }
        }
        Text(
            text,
            modifier = Modifier.padding(horizontal = if (framed) 4.dp else 14.dp, vertical = if (framed) 4.dp else 10.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor
        )
    }
}
