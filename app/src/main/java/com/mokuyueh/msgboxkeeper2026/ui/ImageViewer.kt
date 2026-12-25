package com.mokuyueh.msgboxkeeper2026.ui

import android.Manifest
import android.app.Activity
import androidx.activity.result.IntentSenderRequest
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.mokuyueh.msgboxkeeper2026.data.OriginalFiles
import kotlinx.coroutines.launch
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.ui.theme.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.Attachment
import com.mokuyueh.msgboxkeeper2026.data.Attachments
import com.mokuyueh.msgboxkeeper2026.data.KeepStore
import com.mokuyueh.msgboxkeeper2026.data.MediaInfo
import com.mokuyueh.msgboxkeeper2026.data.MessageEntity
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import java.util.Date

/** 看圖畫面裡的一張圖：屬於哪一則訊息、哪一個附件 */
data class ViewerItem(val message: MessageEntity, val attachment: Attachment) {
    val key get() = "${message.id}|${attachment.uri}"
}

/**
 * 看圖時的範圍：同一個聊天室（或整個收藏）的照片與影片，由舊到新。
 * 左右滑動只看照片；右上角「全部圖片」的格子照片影片都列。
 * allowDeleteOriginal＝收藏：刪除時可以選「刪除原始檔案」；onDelete＝刪除記錄。
 * 由聊天室、收藏、資料夾畫面提供；沒有提供時只看點開的那一張。
 */
class ViewerSource(
    val items: List<ViewerItem>,
    val allowDeleteOriginal: Boolean = false,
    val onDelete: (ViewerItem) -> Unit
)

val LocalViewerSource = staticCompositionLocalOf<ViewerSource?> { null }

/** 一串訊息裡的所有照片與影片，由舊到新 */
fun viewerItems(messages: List<MessageEntity>): List<ViewerItem> =
    messages
        // 1.3.3.1 M2：IG 好友分享的縮圖只是預覽，不列入「全部圖片」
        .filterNot { it.isIgPreview() }
        .flatMap { m -> Attachments.decode(m.attachments).filter { it.isVisual }.map { ViewerItem(m, it) } }

/** IG 好友傳來、附了分享縮圖的訊息（縮圖只當預覽用） */
fun MessageEntity.isIgPreview(): Boolean =
    !fromMe && attachments != null && com.mokuyueh.msgboxkeeper2026.data.Instagram.isKey(conversationKey)

/**
 * 放大看圖（像三星圖庫）：兩指或點兩下縮放；左右滑動看同一個聊天室的其他照片；點一下圖片隱藏／顯示按鈕。
 * 右上角圓形按鈕：瀏覽這個聊天室的全部照片與影片。
 * 下方五個按鈕：圖片資訊、編輯（交給手機裡的編輯器）、外部開啟、分享、刪除。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ImageViewerDialog(start: ViewerItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val source = LocalViewerSource.current
    val all = source?.items?.takeIf { list -> list.any { it.key == start.key } } ?: listOf(start)
    val items = all.filter { it.attachment.kind == Attachment.Kind.IMAGE }.ifEmpty { listOf(start) }
    val startIndex = items.indexOfFirst { it.key == start.key }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = startIndex) { items.size }
    var barsVisible by remember { mutableStateOf(true) }
    var infoFor by remember { mutableStateOf<ViewerItem?>(null) }
    var deleteFor by remember { mutableStateOf<ViewerItem?>(null) }
    var showAll by remember { mutableStateOf(false) }
    // 目前這張放大中：暫停左右滑動，先拖動看細節
    var zoomed by remember { mutableStateOf(false) }
    LaunchedEffect(pager.currentPage) { zoomed = false }

    fun afterDelete(item: ViewerItem) {
        if (items.size <= 1) onDismiss()
        source?.onDelete(item)
    }
    val deleteOriginal = rememberOriginalDeleter { afterDelete(it) }

    // 刪光了就關掉
    LaunchedEffect(items.size) { if (items.isEmpty()) onDismiss() }
    val current = items.getOrNull(pager.currentPage.coerceAtMost(items.lastIndex)) ?: return

    Dialog(
        onDismissRequest = { if (showAll) showAll = false else onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(
                state = pager,
                key = { items[it].key },
                beyondViewportPageCount = 1,
                userScrollEnabled = !zoomed,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val item = items[page]
                val uri = remember(item.key) { KeepStore.uriOf(context, item.attachment) }
                ZoomableImage(
                    uri = uri,
                    kind = item.attachment.kind,
                    isCurrent = page == pager.currentPage,
                    onTap = { barsVisible = !barsVisible },
                    onZoomChange = { if (page == pager.currentPage) zoomed = it }
                )
            }

            // 上方：關閉、第幾張
            AnimatedVisibility(barsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.35f))
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = Color.White)
                    }
                    // A24：這張圖的日期時間（收藏、聊天室圖片、LINE 相簿都顯示）
                    Text(
                        viewerDateTime(current.message.timestamp),
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1
                    )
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

            // 右上角懸浮按鈕：瀏覽聊天室全部圖片（像 LINE）
            if (source != null) {
                AnimatedVisibility(barsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopEnd)) {
                    Box(
                        Modifier
                            .statusBarsPadding()
                            .padding(top = 64.dp, end = 16.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF262626).copy(alpha = 0.85f))
                            .clickable { showAll = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Apps, contentDescription = stringResource(R.string.viewer_all_images), tint = Color.White)
                    }
                }
            }

            // 下方：五個功能按鈕（深色圓角長條）
            AnimatedVisibility(barsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
                Row(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0xFF262626).copy(alpha = 0.92f))
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    val a = current.attachment
                    ViewerButton(Icons.Outlined.Info, stringResource(R.string.viewer_info)) { infoFor = current }
                    ViewerButton(Icons.Outlined.Edit, stringResource(R.string.viewer_edit)) { editWithOtherApp(context, a) }
                    ViewerButton(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.viewer_open)) { openWithOtherApp(context, a) }
                    ViewerButton(Icons.Outlined.Share, stringResource(R.string.keep_share)) { shareAttachment(context, a) }
                    if (source != null) {
                        ViewerButton(Icons.Outlined.Delete, stringResource(R.string.chat_action_delete)) { deleteFor = current }
                    }
                }
            }

            // 全部照片與影片的格子（蓋在看圖畫面上）
            if (showAll) {
                AllMediaGrid(
                    all = all,
                    onBack = { showAll = false },
                    onOpen = { item ->
                        showAll = false
                        val index = items.indexOfFirst { it.key == item.key }
                        if (index >= 0) scope.launch { pager.scrollToPage(index) }
                    }
                )
            }
        }

        infoFor?.let { ImageInfoDialog(it.attachment) { infoFor = null } }
        deleteFor?.let { item ->
            if (source?.allowDeleteOriginal == true) {
                // 收藏：取消／刪除記錄／刪除原始檔案
                AlertDialog(
                    onDismissRequest = { deleteFor = null },
                    title = { Text(stringResource(R.string.viewer_delete_title)) },
                    text = { Text(stringResource(R.string.viewer_delete_keep_msg)) },
                    dismissButton = { TextButton(onClick = { deleteFor = null }) { Text(stringResource(R.string.cancel)) } },
                    confirmButton = {
                        Row {
                            TextButton(onClick = { deleteFor = null; afterDelete(item) }) {
                                Text(stringResource(R.string.viewer_delete_record))
                            }
                            TextButton(onClick = { deleteFor = null; deleteOriginal(item) }) {
                                Text(stringResource(R.string.viewer_delete_original), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                )
            } else {
                ConfirmDialog(
                    title = stringResource(R.string.chat_action_delete),
                    text = stringResource(R.string.viewer_delete_msg),
                    destructive = true,
                    onConfirm = { deleteFor = null; afterDelete(item) },
                    onDismiss = { deleteFor = null }
                )
            }
        }
    }
}

/**
 * 「刪除原始檔案」：手機裡的照片移到垃圾桶，成功後呼叫 onDeleted（再刪記錄）。
 * 別的 APP 拍的照片會先跳出系統確認視窗。
 */
@Composable
private fun rememberOriginalDeleter(onDeleted: (ViewerItem) -> Unit): (ViewerItem) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(onDeleted)
    var pending by remember { mutableStateOf<ViewerItem?>(null) }
    fun failed() = Toast.makeText(context, context.getString(R.string.viewer_delete_failed), Toast.LENGTH_SHORT).show()
    val confirm = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val item = pending
        pending = null
        if (item != null && result.resultCode == Activity.RESULT_OK) {
            scope.launch {
                if (OriginalFiles.deleteAfterConfirm(context, item.attachment)) latest(item) else failed()
            }
        }
    }
    return remember {
        { item: ViewerItem ->
            scope.launch {
                when (val r = OriginalFiles.trash(context, item.attachment)) {
                    is OriginalFiles.Result.Done -> latest(item)
                    is OriginalFiles.Result.NeedsConfirm -> {
                        pending = item
                        runCatching { confirm.launch(IntentSenderRequest.Builder(r.sender).build()) }.onFailure { pending = null; failed() }
                    }
                    is OriginalFiles.Result.Failed -> failed()
                }
            }
            Unit
        }
    }
}

/**
 * 可以縮放的圖：兩指放大縮小（1～5 倍）、點兩下放大或還原；放大時單指拖動看細節。
 * 沒放大時單指的左右滑交給外層切換上一張／下一張。影片顯示封面與播放鍵（onPlay）。
 */
@Composable
fun ZoomableImage(
    uri: Uri?,
    kind: Attachment.Kind,
    isCurrent: Boolean,
    onTap: () -> Unit,
    onZoomChange: (Boolean) -> Unit,
    onPlay: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val state by produceState<Pair<Boolean, android.graphics.Bitmap?>>(initialValue = false to null, uri) {
        val bmp = uri?.let {
            if (kind == Attachment.Kind.VIDEO) MediaInfo.thumbnail(context, it, kind, 1024)
            else MediaInfo.decodeScaled(context, it, 2048)
        }
        value = true to bmp
    }
    var scale by remember(uri) { mutableFloatStateOf(1f) }
    var offset by remember(uri) { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val latestZoom by rememberUpdatedState(onZoomChange)
    val latestTap by rememberUpdatedState(onTap)

    fun setZoom(s: Float, o: Offset) {
        scale = s
        offset = if (s <= 1.01f) Offset.Zero else {
            val mx = box.width * (s - 1f) / 2f
            val my = box.height * (s - 1f) / 2f
            Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
        }
        latestZoom(s > 1.01f)
    }
    // 滑到別張時，這張還原
    LaunchedEffect(isCurrent) { if (!isCurrent && scale != 1f) setZoom(1f, Offset.Zero) }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { box = it }
            .pointerInput(uri) {
                detectTapGestures(
                    onTap = { latestTap() },
                    onDoubleTap = { p ->
                        if (kind != Attachment.Kind.VIDEO) {
                            if (scale > 1.01f) setZoom(1f, Offset.Zero)
                            else {
                                val target = 2.5f
                                val center = Offset(box.width / 2f, box.height / 2f)
                                setZoom(target, (center - p) * (target - 1f))
                            }
                        }
                    }
                )
            }
            .pointerInput(uri) {
                if (kind == Attachment.Kind.VIDEO) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        // 兩指：縮放；已放大時單指：拖動。沒放大時單指不處理（交給外層左右滑）
                        if (fingers >= 2 || (fingers == 1 && scale > 1.01f)) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                            val f = newScale / scale
                            val rel = centroid - Offset(box.width / 2f, box.height / 2f)
                            // 讓兩指中間那一點保持在原位
                            setZoom(newScale, (offset - rel) * f + rel + pan)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val (loaded, bmp) = state
        when {
            bmp != null -> Image(
                bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
            loaded -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.Image, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.media_missing_cd), color = Color.Gray, textAlign = TextAlign.Center)
            }
        }
        if (kind == Attachment.Kind.VIDEO && onPlay != null) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
            }
        }
    }
}

/** 全部照片與影片：依日期分組（新的在上），點照片跳回看圖的那一張，點影片用其他 APP 播放 */
@Composable
private fun AllMediaGrid(all: List<ViewerItem>, onBack: () -> Unit, onOpen: (ViewerItem) -> Unit) {
    val context = LocalContext.current
    val groups = remember(all) {
        all.sortedByDescending { it.message.timestamp }.groupBy { formatDay(it.message.timestamp) }.toList()
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back), tint = Color.White)
            }
            Text(
                stringResource(R.string.viewer_all_title) + "  " + all.size,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )
        }
        LazyVerticalGrid(
            columns = ResponsiveCells(4),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            groups.forEach { (day, list) ->
                item(key = "day-$day", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        day,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 12.dp, top = 14.dp, bottom = 6.dp)
                    )
                }
                items(list, key = { it.key }) { vi ->
                    val uri = remember(vi.key) { KeepStore.uriOf(context, vi.attachment) }
                    MediaThumb(
                        uri,
                        vi.attachment.kind,
                        Modifier
                            .aspectRatio(1f)
                            .clickable {
                                if (vi.attachment.kind == Attachment.Kind.IMAGE) onOpen(vi)
                                else openWithOtherApp(context, vi.attachment)
                            },
                        100.dp,
                        vi.attachment.durationMs
                    )
                }
            }
        }
    }
}

/** 看圖畫面下方膠囊裡的一個按鈕；enabled＝false 時變灰、不能按（LINE 相簿的「刪除快取」用） */
@Composable
internal fun ViewerButton(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val tint = if (enabled) Color.White else Color.White.copy(alpha = 0.35f)
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = tint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

/** 圖片資訊：名稱、路徑、大小、解析度、最後修改、拍照日期、相機、拍攝參數、GPS（沒有的項目不顯示） */
@Composable
private fun ImageInfoDialog(a: Attachment, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val uri = remember(a) { KeepStore.uriOf(context, a) }
    // 讀照片的拍攝地點（GPS）需要「存取相片位置」權限：第一次看資訊時詢問一次
    var reload by remember { mutableIntStateOf(0) }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { reload++ }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 29 && uri?.authority == MediaStore.AUTHORITY &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_MEDIA_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            !ViewerPrefs.askedLocation(context)
        ) {
            ViewerPrefs.setAskedLocation(context)
            askLocation.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
        }
    }
    val details by produceState<MediaInfo.Details?>(initialValue = null, uri, reload) {
        value = uri?.let { MediaInfo.details(context, it, a.name, a.size) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.viewer_info)) },
        text = {
            val d = details
            Column(
                Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (d == null) {
                    Text("…")
                } else {
                    val fmt = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, displayLocale())
                    InfoRow(stringResource(R.string.info_name), d.name)
                    InfoRow(
                        stringResource(R.string.info_path),
                        d.path ?: if (a.copied) stringResource(R.string.info_in_app) else null
                    )
                    InfoRow(stringResource(R.string.info_size), formatSize(context, d.size).ifEmpty { null })
                    InfoRow(stringResource(R.string.info_resolution), if (d.width > 0 && d.height > 0) "${d.width} × ${d.height}" else null)
                    InfoRow(stringResource(R.string.info_modified), d.modified?.let { fmt.format(Date(it)) })
                    InfoRow(stringResource(R.string.info_taken), d.taken?.let { fmt.format(Date(it)) })
                    InfoRow(stringResource(R.string.info_camera), d.camera)
                    InfoRow(stringResource(R.string.info_settings), d.settings)
                    if (d.lat != null && d.lng != null) {
                        val text = String.format(java.util.Locale.US, "%.6f, %.6f", d.lat, d.lng)
                        InfoRow(stringResource(R.string.info_gps), "$text  🗺") {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("geo:${d.lat},${d.lng}?q=${d.lat},${d.lng}"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } }
    )
}

@Composable
internal fun InfoRow(label: String, value: String?, onClick: (() -> Unit)? = null) {
    if (value.isNullOrBlank()) return
    Column(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

private object ViewerPrefs {
    private fun p(context: Context) = context.getSharedPreferences("keep", Context.MODE_PRIVATE)
    fun askedLocation(context: Context) = p(context).getBoolean("asked_media_location", false)
    fun setAskedLocation(context: Context) = p(context).edit().putBoolean("asked_media_location", true).apply()
}

/** 編輯：跳出手機的「選擇編輯工具」，交給已安裝的相片編輯器 */
fun editWithOtherApp(context: Context, a: Attachment) {
    val uri = KeepStore.uriOf(context, a) ?: return
    fun chooser(flags: Int) = Intent.createChooser(
        Intent(Intent.ACTION_EDIT).setDataAndType(uri, a.mime ?: "image/*").addFlags(flags),
        context.getString(R.string.viewer_edit_with)
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        try {
            context.startActivity(chooser(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
        } catch (_: SecurityException) {
            // 別的 APP 拍的照片本 APP 沒有修改權，只給讀取（編輯器會另存新檔）
            context.startActivity(chooser(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.media_no_app), Toast.LENGTH_SHORT).show()
    } catch (_: SecurityException) {
        Toast.makeText(context, context.getString(R.string.media_no_app), Toast.LENGTH_SHORT).show()
    }
}
