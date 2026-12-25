package com.mokuyueh.msgboxkeeper2026.ui

import android.graphics.BitmapFactory
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedButton
import com.mokuyueh.msgboxkeeper2026.ui.theme.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.ui.theme.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.LineAlbum
import com.mokuyueh.msgboxkeeper2026.data.ShizukuReader
import com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.Item
import com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.ListResult
import com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.State
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import com.mokuyueh.msgboxkeeper2026.ui.theme.themeHeader
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.File
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

/** 相簿縮圖的記憶體快取 */
private val albumThumbCache = android.util.LruCache<String, ImageBitmap>(400)

/** 「要求授權」：Android 10 以下要求「存取檔案」權限，其他交給 Shizuku */
@Composable
internal fun rememberAlbumGrant(onResult: () -> Unit = {}): () -> Unit {
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { onResult() }
    return {
        if (ShizukuReader.direct) launcher.launch(android.Manifest.permission.READ_EXTERNAL_STORAGE)
        else ShizukuReader.requestPermission()
    }
}

/** Shizuku 的狀態：啟動、停止、授權、回到畫面時都會重新檢查 */
@Composable
internal fun rememberShizukuState(): State {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val onBinder = Shizuku.OnBinderReceivedListener { tick++ }
        val onDead = Shizuku.OnBinderDeadListener { tick++ }
        val onPerm = Shizuku.OnRequestPermissionResultListener { _, _ -> tick++ }
        runCatching {
            Shizuku.addBinderReceivedListener(onBinder)
            Shizuku.addBinderDeadListener(onDead)
            Shizuku.addRequestPermissionResultListener(onPerm)
        }
        onDispose {
            runCatching {
                Shizuku.removeBinderReceivedListener(onBinder)
                Shizuku.removeBinderDeadListener(onDead)
                Shizuku.removeRequestPermissionResultListener(onPerm)
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    return remember(tick) { ShizukuReader.state(context) }
}

/**
 * 「LINE 相簿」分頁（聊天室「檔案」畫面裡）：日期分組的縮圖格子，點開看大圖或播放影片。
 * Shizuku 沒開時顯示看過的縮圖（存在 APP 裡），並提示去啟動。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LineAlbumPane(chatId: String, chatTitle: String, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state = rememberShizukuState()
    var items by remember(chatId) { mutableStateOf(LineAlbum.cachedItems(context, chatId)) }
    var result by remember(chatId) { mutableStateOf<ListResult?>(null) }
    var loading by remember(chatId) { mutableStateOf(false) }
    var viewIndex by remember { mutableStateOf<Int?>(null) }
    // A27：在最上方往下拉＝重新讀資料夾
    var reload by remember(chatId) { mutableIntStateOf(0) }
    val prefetchProgress by LineAlbum.progress.collectAsStateWithLifecycle()
    val prefetchOn = remember { LineAlbum.prefetchOn(context) }
    var allPrefetch by remember(chatId) { mutableStateOf(LineAlbum.isPrefetchAll(context, chatId)) }

    LaunchedEffect(chatId, state, reload) {
        if (state != State.READY) return@LaunchedEffect
        loading = true
        val r = LineAlbum.refresh(context, chatId)
        result = r
        if (r is ListResult.Ok) items = r.items
        loading = false
        // Shizuku 剛就緒：順便在背景補存
        LineAlbum.requestPrefetch(context)
    }
    val visual = remember(items) { items.filter { it.isVisual } }
    val days = remember(visual) { visual.groupBy { dayStart(it.time) }.toList().sortedByDescending { it.first } }
    val pullState = rememberPullToRefreshState()

    Box(
        modifier.fillMaxSize().pullToRefresh(
            isRefreshing = loading && visual.isNotEmpty(),
            state = pullState,
            enabled = state == State.READY,
            onRefresh = { reload++ }
        )
    ) {
    LazyVerticalGrid(
        columns = ResponsiveCells(4),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // A15、A16：這個聊天室全部預存的開關＋預存進度（預存原圖開啟時才顯示）
        if (prefetchOn) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.la_pre_chat_all), style = MaterialTheme.typography.bodyMedium)
                        prefetchProgress?.let { p ->
                            Text(
                                stringResource(R.string.la_pre_progress, p.done, p.total),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Switch(checked = allPrefetch, onCheckedChange = {
                        allPrefetch = it
                        LineAlbum.setPrefetchAll(context, chatId, it)
                    })
                }
            }
        }
        if (state != State.READY) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            when {
                                ShizukuReader.direct -> stringResource(R.string.dfa_need)
                                visual.isEmpty() -> stringResource(R.string.shz_err_not_ready)
                                else -> stringResource(R.string.la_offline)
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // F3：Shizuku 沒在執行：直接打開 Shizuku
                            if (!ShizukuReader.direct && state != State.NOT_INSTALLED) {
                                FilledTonalButton(onClick = {
                                    if (!ShizukuReader.openShizukuApp(context)) {
                                        Toast.makeText(context, context.getString(R.string.shz_app_missing), Toast.LENGTH_SHORT).show()
                                    }
                                }) { Text(stringResource(R.string.shz_open_app)) }
                            }
                            OutlinedButton(onClick = onOpenSettings) { Text(stringResource(R.string.la_go_settings)) }
                        }
                    }
                }
            }
        }
        if (loading && visual.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
        }
        when (val r = result) {
            is ListResult.FolderMissing -> item(span = { GridItemSpan(maxLineSpan) }) { AlbumNote(stringResource(R.string.shz_err_missing)) }
            is ListResult.Blocked -> item(span = { GridItemSpan(maxLineSpan) }) { AlbumNote(stringResource(R.string.shz_err_blocked) + "\n" + r.detail) }
            is ListResult.Failed -> item(span = { GridItemSpan(maxLineSpan) }) { AlbumNote(stringResource(R.string.shz_err_other) + "\n" + r.detail) }
            is ListResult.Ok -> if (visual.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { AlbumNote(stringResource(R.string.la_empty)) }
            else -> Unit
        }
        days.forEach { (day, list) ->
            item(span = { GridItemSpan(maxLineSpan) }, key = "d$day") {
                Text(
                    DateFormat.getDateInstance(DateFormat.LONG).format(Date(day)) + " · " + list.size,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp, start = 2.dp)
                )
            }
            items(list, key = { it.id }) { item ->
                AlbumThumb(chatId, item, Modifier.aspectRatio(1f)) { viewIndex = visual.indexOf(item) }
            }
        }
    }
        PullToRefreshDefaults.Indicator(
            state = pullState,
            isRefreshing = loading && visual.isNotEmpty(),
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    viewIndex?.let { start ->
        LineAlbumViewer(chatId, chatTitle, visual, start, state == State.READY) { viewIndex = null }
    }
}

@Composable
private fun AlbumNote(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
}

private fun dayStart(t: Long): Long = Calendar.getInstance().apply {
    timeInMillis = t
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/**
 * A9：聊天室裡「傳送了照片」的訊息對到的圖片（訊息編號 → 圖片）。
 * 由聊天室畫面提供；沒開「依時間對應」時是 null，泡泡照常顯示文字。
 */
internal class AlbumMatch(val chatId: String, val map: Map<Long, Item>, val onOpen: (Item) -> Unit)

internal val LocalAlbumMatch = androidx.compose.runtime.staticCompositionLocalOf<AlbumMatch?> { null }

/** N25：替「傳送了照片」手動選一張 LINE 相簿裡的圖；打開時停在時間最接近的位置 */
@Composable
internal fun AlbumPickDialog(chatId: String, items: List<Item>, around: Long, onDismiss: () -> Unit, onPick: (Item) -> Unit) {
    val sorted = remember(items) { items.sortedByDescending { it.time } }
    val start = remember(sorted) {
        (sorted.indices.minByOrNull { kotlin.math.abs(sorted[it].time - around) } ?: 0).let { (it - 3).coerceAtLeast(0) }
    }
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState(initialFirstVisibleItemIndex = start)
    com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.la_pick)) },
        text = {
            LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                state = gridState,
                modifier = Modifier.fillMaxWidth().height(400.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sorted, key = { it.id }) { item ->
                    Column {
                        AlbumThumb(chatId, item, Modifier.aspectRatio(1f)) { onPick(item) }
                        Text(
                            viewerDateTime(item.time),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

/** 一格縮圖：先看記憶體、再看 APP 裡存的縮圖，最後才透過 Shizuku 讀；影片角落有播放圖示 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AlbumThumb(
    chatId: String,
    item: Item,
    modifier: Modifier = Modifier,
    iconSize: Dp = 22.dp,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val key = "$chatId/${item.id}"
    val bmp by produceState(albumThumbCache.get(key) as ImageBitmap?, key) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                LineAlbum.thumbFile(context, chatId, item)?.let { f ->
                    runCatching { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }.getOrNull()
                }
            }?.also { albumThumbCache.put(key, it) }
        }
    }
    Box(
        modifier.clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Filled.BrokenImage, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (item.isVideo) {
            Icon(
                Icons.Filled.PlayCircle, null, tint = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).size(iconSize)
            )
        }
    }
}

/**
 * 看大圖（A21）：和收藏等處用同一套看圖畫面——點一下隱藏／顯示按鈕、兩指或點兩下縮放、左右滑動。
 * 上方：關閉、日期時間（A24）、第幾張；下方膠囊按鈕（A22）：圖片資訊、存到相簿、存到收藏、分享、刪除快取。
 * 預存過或看過的大圖存在 APP 裡，Shizuku 沒開也能看、能操作（A17）；影片仍要 Shizuku 才能播。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LineAlbumViewer(chatId: String, chatTitle: String, items: List<Item>, start: Int, ready: Boolean, onDismiss: () -> Unit) {
    if (items.isEmpty()) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = start.coerceIn(0, items.lastIndex)) { items.size }
    var busy by remember { mutableStateOf(false) }
    var barsVisible by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    LaunchedEffect(pager.currentPage) { zoomed = false }
    var infoFor by remember { mutableStateOf<Item?>(null) }
    // 刪除快取後，這次看圖不再自動重讀那張的大圖（只顯示縮圖）
    val cleared = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    var cacheTick by remember { mutableIntStateOf(0) }
    val current = items[pager.currentPage.coerceIn(0, items.lastIndex)]
    val currentCached by produceState(false, current.id, cacheTick) {
        value = withContext(Dispatchers.IO) { LineAlbum.cachedFull(context, chatId, current) != null }
    }

    fun toast(res: Int) = Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()
    fun needShizuku() = toast(if (ShizukuReader.direct) R.string.dfa_need else R.string.la_need_shizuku)

    fun act(block: suspend (Item) -> Boolean, okRes: Int?, failRes: Int) {
        if (busy) return
        val item = current
        busy = true
        scope.launch {
            val ok = block(item)
            busy = false
            cacheTick++
            when {
                ok -> okRes?.let { toast(it) }
                // 大圖沒存在 APP 裡、Shizuku 又沒開：提示去啟動
                !ready -> needShizuku()
                else -> toast(failRes)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                key = { items[it].id },
                beyondViewportPageCount = 1,
                userScrollEnabled = !zoomed
            ) { page ->
                val item = items[page]
                AlbumPage(
                    chatId = chatId,
                    item = item,
                    ready = ready,
                    autoLoad = item.id !in cleared,
                    isCurrent = page == pager.currentPage,
                    onTap = { barsVisible = !barsVisible },
                    onZoomChange = { if (page == pager.currentPage) zoomed = it },
                    onLoaded = { if (page == pager.currentPage) cacheTick++ },
                    onPlay = { act({ LineAlbum.play(context, chatId, it) }, null, R.string.la_failed) }
                )
            }

            // 上方：關閉、日期時間、第幾張
            AnimatedVisibility(barsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
                Row(
                    Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.35f)).statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, stringResource(R.string.close), tint = Color.White) }
                    Text(
                        viewerDateTime(current.time),
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1
                    )
                    if (busy) {
                        Spacer(Modifier.width(12.dp))
                        CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    }
                    Spacer(Modifier.weight(1f))
                    if (items.size > 1) {
                        Text(
                            "${pager.currentPage + 1} / ${items.size}",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(end = 16.dp)
                        )
                    }
                }
            }

            // 下方：五個按鈕（和收藏看圖一樣的深色膠囊）
            AnimatedVisibility(barsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
                Row(
                    Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp)).background(Color(0xFF262626).copy(alpha = 0.92f)).padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ViewerButton(Icons.Outlined.Info, stringResource(R.string.viewer_info)) { infoFor = current }
                    ViewerButton(Icons.Outlined.Download, stringResource(R.string.la_save)) {
                        act({ LineAlbum.saveToGallery(context, chatId, it) }, R.string.la_saved, R.string.la_save_failed)
                    }
                    ViewerButton(Icons.Outlined.BookmarkAdd, stringResource(R.string.la_keep)) {
                        act({ LineAlbum.saveToKeep(context, chatId, it, chatTitle.ifEmpty { null }) }, R.string.la_kept, R.string.la_failed)
                    }
                    ViewerButton(Icons.Outlined.Share, stringResource(R.string.la_share)) {
                        act({ LineAlbum.share(context, chatId, it) }, null, R.string.la_failed)
                    }
                    // A23：刪除存在 APP 裡的大圖（縮圖保留）；這張沒存大圖時變灰
                    ViewerButton(Icons.Outlined.DeleteSweep, stringResource(R.string.la_delete_cache), enabled = currentCached) {
                        val item = current
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { LineAlbum.deleteFullCache(context, chatId, item) }
                            if (ok) { cleared.add(item.id); toast(R.string.la_cache_deleted) }
                            cacheTick++
                        }
                    }
                }
            }
        }
        infoFor?.let { AlbumInfoDialog(chatId, it) { infoFor = null } }
    }
}

/** 看圖畫面上方的日期時間（例如 2026年10月26日 12:25） */
internal fun viewerDateTime(t: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT, displayLocale()).format(Date(t))

/**
 * 一頁：照片有大圖（APP 裡存的，或 Shizuku 讀到的）就用可縮放的看圖元件；
 * 還沒有大圖（或是影片）先放縮圖，影片加播放鈕。
 */
@Composable
private fun AlbumPage(
    chatId: String,
    item: Item,
    ready: Boolean,
    autoLoad: Boolean,
    isCurrent: Boolean,
    onTap: () -> Unit,
    onZoomChange: (Boolean) -> Unit,
    onLoaded: () -> Unit,
    onPlay: (Item) -> Unit
) {
    val context = LocalContext.current
    var loaded by remember(item.id) { mutableStateOf(false) }
    val full by produceState<File?>(null, item.id, ready, autoLoad) {
        value = when {
            item.isVideo -> null
            !autoLoad -> null
            // 有存在 APP 裡就直接用；沒有的話 Shizuku 開著才去讀
            else -> withContext(Dispatchers.IO) {
                LineAlbum.cachedFull(context, chatId, item) ?: if (ready) LineAlbum.exportFull(context, chatId, item) else null
            }
        }
        loaded = true
        if (value != null) onLoaded()
    }
    val f = full
    if (f != null) {
        ZoomableImage(
            uri = remember(f) { android.net.Uri.fromFile(f) },
            kind = com.mokuyueh.msgboxkeeper2026.data.Attachment.Kind.IMAGE,
            isCurrent = isCurrent,
            onTap = onTap,
            onZoomChange = onZoomChange
        )
        return
    }
    Box(
        Modifier.fillMaxSize().pointerInput(item.id) { detectTapGestures(onTap = { onTap() }) },
        contentAlignment = Alignment.Center
    ) {
        AlbumThumb(chatId, item, Modifier.fillMaxWidth().aspectRatio(1f), iconSize = 0.dp) { onTap() }
        when {
            item.isVideo -> IconButton(
                onClick = { onPlay(item) },
                modifier = Modifier.size(72.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f))
            ) { Icon(Icons.Filled.PlayArrow, stringResource(R.string.la_play), tint = Color.White, modifier = Modifier.size(48.dp)) }
            !ready -> Text(
                stringResource(if (ShizukuReader.direct) R.string.dfa_need else R.string.la_need_shizuku), color = Color.White,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp)).padding(12.dp)
            )
            !autoLoad -> Unit
            !loaded -> CircularProgressIndicator(color = Color.White)
            else -> Text(
                stringResource(R.string.shz_cannot_show), color = Color.White,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp)
            )
        }
    }
}

/** A22 圖片資訊：日期時間、尺寸、檔案大小、是否原始畫質、大圖是否已存在本 APP */
@Composable
private fun AlbumInfoDialog(chatId: String, item: Item, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val info by produceState<Pair<File?, IntArray?>?>(null, item.id) {
        value = withContext(Dispatchers.IO) {
            val f = LineAlbum.cachedFull(context, chatId, item)
            val wh = f?.let {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(it.path, o)
                if (o.outWidth > 0) intArrayOf(o.outWidth, o.outHeight) else null
            }
            f to wh
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.viewer_info)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val i = info
                val yes = stringResource(R.string.la_yes)
                val no = stringResource(R.string.la_no)
                InfoRow(stringResource(R.string.la_info_time), viewerDateTime(item.time))
                InfoRow(stringResource(R.string.info_resolution), i?.second?.let { "${it[0]} × ${it[1]}" })
                val size = i?.first?.length()?.takeIf { it > 0 } ?: item.size
                InfoRow(stringResource(R.string.info_size), formatSize(context, size).ifEmpty { null })
                if (!item.isVideo) InfoRow(stringResource(R.string.la_info_original), if (item.hasOriginal) yes else no)
                InfoRow(stringResource(R.string.la_info_cached), if (i?.first != null) yes else no)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } }
    )
}

/** 大圖先縮到最長邊約 maxSide，避免超大照片把記憶體用光；依照片的方向轉正 */
private fun decodeAlbumImage(f: File, maxSide: Int): ImageBitmap? = runCatching {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.path, o)
    if (o.outWidth <= 0) return null
    var sample = 1
    while (maxOf(o.outWidth, o.outHeight) / sample > maxSide) sample *= 2
    var bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    val rot = runCatching {
        when (androidx.exifinterface.media.ExifInterface(f.path).getAttributeInt(
            androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, 1)) {
            6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f
        }
    }.getOrDefault(0f)
    if (rot != 0f) {
        val m = android.graphics.Matrix().apply { postRotate(rot) }
        bmp = android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }
    bmp.asImageBitmap()
}.getOrNull()

/**
 * 設定 → 實驗室 →「LINE 聊天室相簿」：開關、Shizuku 狀態與設定說明、依時間對應、縮圖快取。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LineAlbumSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val state = rememberShizukuState()
    var enabled by remember { mutableStateOf(LineAlbum.enabled(context)) }
    var match by remember { mutableStateOf(LineAlbum.matchEnabled(context)) }
    var cacheTick by remember { mutableIntStateOf(0) }
    val cacheSize by produceState(0L, cacheTick) { value = withContext(Dispatchers.IO) { LineAlbum.cacheSize(context) } }
    var showHelp by remember { mutableStateOf(false) }
    var showMatchHelp by remember { mutableStateOf(false) }
    val grant = rememberAlbumGrant()

    LargeTitleScaffold(
        title = stringResource(R.string.la_title),
        topBar = { titleAlpha ->
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = themedTopBarColors(),
                title = { FadingTitle(stringResource(R.string.la_title), titleAlpha) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                }
            )
        }
    ) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).navigationBarsPadding()
        ) {
            BlockGroup {
                BlockItem(
                    modifier = Modifier.settingHighlight("line_album").clickable { enabled = !enabled; LineAlbum.setEnabled(context, enabled) },
                    headlineContent = { Text(stringResource(R.string.la_enable)) },
                    supportingContent = { Text(stringResource(R.string.la_enable_desc)) },
                    trailingContent = { Switch(checked = enabled, onCheckedChange = { enabled = it; LineAlbum.setEnabled(context, it) }) }
                )
            }
            Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                StatusCard(
                    state = state,
                    onRefresh = {},
                    onInstall = {
                        runCatching {
                            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://play.google.com/store/apps/details?id=${ShizukuReader.SHIZUKU_PACKAGE}")))
                        }
                    },
                    onOpenShizuku = {
                        context.packageManager.getLaunchIntentForPackage(ShizukuReader.SHIZUKU_PACKAGE)
                            ?.let { runCatching { context.startActivity(it) } }
                    },
                    onGrant = grant,
                    readyDesc = R.string.la_ready_desc
                )
            }
            // Android 10 以下不用 Shizuku，不顯示設定說明
            if (!ShizukuReader.direct) BlockGroup {
                BlockItem(
                    modifier = Modifier.clickable { showHelp = true },
                    headlineContent = { Text(stringResource(R.string.shz_help_title)) },
                    trailingContent = { BlockArrow() }
                )
            }
            BlockGroup {
                BlockItem(
                    modifier = Modifier.clickable(enabled = enabled) { match = !match; LineAlbum.setMatchEnabled(context, match) },
                    headlineContent = { Text(stringResource(R.string.la_match)) },
                    supportingContent = { Text(stringResource(R.string.la_match_desc)) },
                    trailingContent = {
                        Switch(checked = match && enabled, enabled = enabled, onCheckedChange = { match = it; LineAlbum.setMatchEnabled(context, it) })
                    }
                )
                BlockItem(
                    modifier = Modifier.clickable { showMatchHelp = true },
                    headlineContent = { Text(stringResource(R.string.la_match_help_title)) },
                    trailingContent = { BlockArrow() }
                )
            }
            PrefetchSection(enabled = enabled, onChanged = { cacheTick++ })
            BlockGroup {
                BlockItem(
                    headlineContent = { Text(stringResource(R.string.la_cache)) },
                    supportingContent = { Text(stringResource(R.string.la_cache_size, Formatter.formatShortFileSize(context, cacheSize))) },
                    trailingContent = {
                        TextButton(onClick = {
                            LineAlbum.clearCache(context)
                            albumThumbCache.evictAll()
                            cacheTick++
                            Toast.makeText(context, context.getString(R.string.la_cache_cleared), Toast.LENGTH_SHORT).show()
                        }) { Text(stringResource(R.string.la_cache_clear)) }
                    }
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
    }

    // 1.4.6：說明改成整頁顯示
    SubPage(showHelp, stringResource(R.string.shz_help_title), { showHelp = false }) {
        BlockGroup(dividers = false) {
            Text(
                stringResource(R.string.shz_help_body),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
            )
        }
    }
    SubPage(showMatchHelp, stringResource(R.string.la_match_help_title), { showMatchHelp = false }) {
        HelpBlocks(stringResource(R.string.la_match_help))
    }
}

/**
 * A14：預存原圖的設定（相簿設定頁）：開關、保留天數、容量上限、目前佔用與清除。
 */
@Composable
private fun PrefetchSection(enabled: Boolean, onChanged: () -> Unit) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(LineAlbum.prefetchOn(context)) }
    var days by remember { mutableIntStateOf(LineAlbum.prefetchDays(context)) }
    var limit by remember { mutableIntStateOf(LineAlbum.prefetchLimitGb(context)) }
    var tick by remember { mutableIntStateOf(0) }
    val progress by LineAlbum.progress.collectAsStateWithLifecycle()
    // 預存進行中：每次進度變動就重新計算佔用
    val used by produceState(0L, tick, progress) { value = withContext(Dispatchers.IO) { LineAlbum.prefetchSize(context) } }
    var pickDays by remember { mutableStateOf(false) }
    var pickLimit by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    fun daysLabel(d: Int) = if (d <= 0) context.getString(R.string.la_pre_all) else context.getString(R.string.la_pre_days_n, d)
    fun limitLabel(g: Int) = if (g <= 0) context.getString(R.string.la_pre_unlimited) else "$g GB"

    BlockHeader(stringResource(R.string.la_pre_section))
    val active = on && enabled
    BlockGroup {
        BlockItem(
            modifier = Modifier.clickable(enabled = enabled) { on = !on; LineAlbum.setPrefetchOn(context, on) },
            headlineContent = { Text(stringResource(R.string.la_pre_on)) },
            supportingContent = { Text(stringResource(R.string.la_pre_on_desc)) },
            trailingContent = {
                Switch(checked = on && enabled, enabled = enabled, onCheckedChange = { on = it; LineAlbum.setPrefetchOn(context, it) })
            }
        )
        BlockItem(
            modifier = Modifier.clickable(enabled = active) { pickDays = true },
            headlineContent = { Text(stringResource(R.string.la_pre_days)) },
            supportingContent = { Text(daysLabel(days)) },
            trailingContent = { BlockArrow() }
        )
        BlockItem(
            modifier = Modifier.clickable(enabled = active) { pickLimit = true },
            headlineContent = { Text(stringResource(R.string.la_pre_limit)) },
            supportingContent = { Text(stringResource(R.string.la_pre_limit_desc, limitLabel(limit))) },
            trailingContent = { BlockArrow() }
        )
        BlockItem(
            headlineContent = { Text(stringResource(R.string.la_pre_used)) },
            supportingContent = {
                val p = progress
                Text(
                    Formatter.formatShortFileSize(context, used) +
                        if (p != null) "  ·  " + context.getString(R.string.la_pre_progress, p.done, p.total) else ""
                )
            },
            trailingContent = { TextButton(onClick = { confirmClear = true }, enabled = used > 0) { Text(stringResource(R.string.la_cache_clear)) } }
        )
    }

    if (pickDays) OptionDialog(
        title = stringResource(R.string.la_pre_days),
        options = LineAlbum.DAY_OPTIONS.map { it to daysLabel(it) },
        selected = days,
        onPick = { days = it; LineAlbum.setPrefetchDays(context, it); pickDays = false; tick++ },
        onDismiss = { pickDays = false }
    )
    if (pickLimit) OptionDialog(
        title = stringResource(R.string.la_pre_limit),
        options = LineAlbum.LIMIT_OPTIONS.map { it to limitLabel(it) },
        selected = limit,
        onPick = { limit = it; LineAlbum.setPrefetchLimitGb(context, it); pickLimit = false; tick++ },
        onDismiss = { pickLimit = false }
    )
    if (confirmClear) ConfirmDialog(
        title = stringResource(R.string.la_pre_clear_title),
        text = stringResource(R.string.la_pre_clear_msg),
        destructive = true,
        onConfirm = {
            confirmClear = false
            LineAlbum.clearPrefetch(context)
            tick++
            onChanged()
            Toast.makeText(context, context.getString(R.string.la_cache_cleared), Toast.LENGTH_SHORT).show()
        },
        onDismiss = { confirmClear = false }
    )
}

/** 單選清單的小視窗（天數、容量上限用） */
@Composable
private fun OptionDialog(title: String, options: List<Pair<Int, String>>, selected: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    // F14：改成整頁顯示（手機整頁、大螢幕右欄）
    SubPage(true, title, onDismiss) {
        OptionRows(options.map { it.second }, options.indexOfFirst { it.first == selected }) { i -> onPick(options[i].first) }
    }
}
