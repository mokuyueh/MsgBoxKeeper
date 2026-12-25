package com.mokuyueh.msgboxkeeper2026.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.ui.theme.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.Attachment
import com.mokuyueh.msgboxkeeper2026.data.GalleryItem
import com.mokuyueh.msgboxkeeper2026.data.KeepStore
import com.mokuyueh.msgboxkeeper2026.data.MediaInfo
import com.mokuyueh.msgboxkeeper2026.data.MessageEntity
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import com.mokuyueh.msgboxkeeper2026.ui.theme.DropdownMenu

/** 一次最多選幾張 */
const val MAX_PICK = 10

// ── 媒體存取權（相片和影片） ──

enum class MediaAccess { FULL, PARTIAL, NONE }

fun mediaAccess(context: Context): MediaAccess {
    fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
    return when {
        Build.VERSION.SDK_INT >= 33 && granted(Manifest.permission.READ_MEDIA_IMAGES) -> MediaAccess.FULL
        Build.VERSION.SDK_INT >= 34 && granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> MediaAccess.PARTIAL
        Build.VERSION.SDK_INT < 33 && granted(Manifest.permission.READ_EXTERNAL_STORAGE) -> MediaAccess.FULL
        else -> MediaAccess.NONE
    }
}

fun mediaPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

/** 收藏資料夾「不再顯示已刪除照片」 */
object KeepPrefs {
    private fun p(context: Context) = context.getSharedPreferences("keep", Context.MODE_PRIVATE)
    fun hideMissing(context: Context) = p(context).getBoolean("hide_missing", false)
    fun setHideMissing(context: Context, value: Boolean) = p(context).edit().putBoolean("hide_missing", value).apply()
}

// ── 縮圖 ──

/** 照片或影片的縮圖（用手機系統做好的縮圖，不另存檔） */
@Composable
fun MediaThumb(uri: Uri?, kind: Attachment.Kind, modifier: Modifier = Modifier, sizeDp: Dp = 120.dp, durationMs: Long = 0) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { sizeDp.roundToPx() }.coerceIn(64, 720)
    val bmp by produceState(initialValue = uri?.let { MediaInfo.cached("$it@$px") }, uri, px) {
        // 換成別張（同一位置顯示不同照片）時先清掉舊圖，再讀新的縮圖
        value = uri?.let { MediaInfo.cached("$it@$px") }
        if (value == null && uri != null) value = MediaInfo.thumbnail(context, uri, kind, px)
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        bmp?.let {
            Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (kind == Attachment.Kind.VIDEO) {
            Row(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                if (durationMs > 0) Text(formatDuration(durationMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

fun formatDuration(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

/** 原始檔案遺失的格子：淺灰底＋圖片外框圖示（APP 自己畫的） */
@Composable
fun MissingMediaBox(modifier: Modifier = Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
        Icon(Icons.Outlined.Image, contentDescription = stringResource(R.string.media_missing_cd), tint = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.size(32.dp))
    }
}

/** 原檔是否還在（看不到原檔時顯示灰色格子） */
@Composable
fun rememberExists(a: Attachment): Boolean {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val exists by produceState(initialValue = true, a, tick) { value = KeepStore.exists(context, a) }
    return exists
}

// ── 原始檔案遺失的提示 ──

/** 點原始檔案遺失的格子：懸浮提示視窗（跟著深淺色與動態配色） */
@Composable
fun MissingFileDialog(kind: Attachment.Kind, showHideOption: Boolean, onDismiss: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    var hide by remember { mutableStateOf(KeepPrefs.hideMissing(context)) }
    AlertDialog(
        onDismissRequest = {
            if (showHideOption) KeepPrefs.setHideMissing(context, hide)
            onDismiss()
        },
        icon = { Icon(Icons.Outlined.ErrorOutline, contentDescription = null, modifier = Modifier.size(40.dp)) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(if (kind == Attachment.Kind.VIDEO) R.string.media_missing_video else R.string.media_missing_photo),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge
                )
                if (showHideOption) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { hide = !hide }
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = hide, onCheckedChange = { hide = it })
                        Text(stringResource(R.string.media_missing_hide), fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (showHideOption) KeepPrefs.setHideMissing(context, hide)
                    onDelete()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) { Text(stringResource(R.string.chat_action_delete)) }
        },
        dismissButton = {
            TextButton(onClick = {
                if (showHideOption) KeepPrefs.setHideMissing(context, hide)
                onDismiss()
            }) { Text(stringResource(R.string.close)) }
        }
    )
}

/** 影片與檔案：交給其他 APP 打開 */
fun openWithOtherApp(context: Context, a: Attachment) {
    val uri = KeepStore.uriOf(context, a) ?: return
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, a.mime ?: context.contentResolver.getType(uri) ?: "*/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.media_no_app), Toast.LENGTH_SHORT).show()
    }
}

/** 分享給其他 APP（資料夾長按「分享」） */
fun shareAttachment(context: Context, a: Attachment) {
    val uri = KeepStore.uriOf(context, a) ?: return
    val intent = Intent(Intent.ACTION_SEND)
        .setType(a.mime ?: "*/*")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

fun formatSize(context: Context, bytes: Long): String = if (bytes > 0) Formatter.formatShortFileSize(context, bytes) else ""

// ── 訊息裡的附件 ──

/**
 * 訊息泡泡裡的附件：照片影片排成格子（1 張大圖、2 張以上兩欄），檔案一列一個。
 * 點照片放大、點影片與檔案用其他 APP 打開；原檔遺失顯示灰色格子，點了跳出提示。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AttachmentBlock(
    attachments: List<Attachment>,
    /** 附件所屬的訊息：放大看圖時用來在同一個聊天室的照片間左右滑動 */
    message: MessageEntity?,
    onLongClick: () -> Unit,
    onDeleteMissing: (Attachment) -> Unit,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val context = LocalContext.current
    var viewing by remember { mutableStateOf<ViewerItem?>(null) }
    var missing by remember { mutableStateOf<Attachment?>(null) }
    val visual = attachments.filter { it.isVisual }
    val files = attachments.filterNot { it.isVisual }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (visual.isNotEmpty()) {
            val cols = if (visual.size == 1) 1 else 2
            val cell = if (cols == 1) 200.dp else 110.dp
            visual.chunked(cols).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    rowItems.forEach { a ->
                        val exists = rememberExists(a)
                        val m = Modifier
                            .size(cell)
                            .clip(RoundedCornerShape(10.dp))
                            .combinedClickable(
                                onClick = {
                                    when {
                                        !exists -> missing = a
                                        a.kind == Attachment.Kind.IMAGE && message != null -> viewing = ViewerItem(message, a)
                                        else -> openWithOtherApp(context, a)
                                    }
                                },
                                onLongClick = onLongClick
                            )
                        if (exists) MediaThumb(KeepStore.uriOf(context, a), a.kind, m, cell, a.durationMs) else MissingMediaBox(m)
                    }
                }
            }
        }
        files.forEach { a -> FileRow(a, contentColor, onClick = { openWithOtherApp(context, a) }, onLongClick = onLongClick) }
    }

    viewing?.let { ImageViewerDialog(it) { viewing = null } }
    missing?.let { a ->
        MissingFileDialog(a.kind, showHideOption = false, onDismiss = { missing = null }) {
            missing = null
            onDeleteMissing(a)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRow(a: Attachment, contentColor: Color, onClick: () -> Unit, onLongClick: () -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier
            .widthIn(max = 240.dp)
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FileBadge(a)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(a.name ?: "", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = contentColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(formatSize(context, a.size), style = MaterialTheme.typography.labelSmall, color = contentColor.copy(alpha = 0.7f))
        }
    }
}

/** 檔案類型的小方塊（PDF、DOC、ZIP…） */
@Composable
fun FileBadge(a: Attachment, size: Dp = 40.dp) {
    val ext = a.name?.substringAfterLast('.', "")?.uppercase()?.take(4).orEmpty()
    val color = when (ext) {
        "PDF" -> Color(0xFFE53935)
        "DOC", "DOCX" -> Color(0xFF2B579A)
        "XLS", "XLSX", "CSV" -> Color(0xFF217346)
        "PPT", "PPTX" -> Color(0xFFD24726)
        "ZIP", "RAR", "7Z" -> Color(0xFF7B5E57)
        else -> Color(0xFF607D8B)
    }
    Box(
        Modifier
            .size(width = size, height = size * 1.15f)
            .clip(RoundedCornerShape(6.dp))
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        if (ext.isNotEmpty()) Text(ext, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        else Icon(Icons.Filled.InsertDriveFile, contentDescription = null, tint = Color.White)
    }
}

// ── 選圖：打字框下方的照片格子 ──

/** 相簿資料：權限、所有照片、相簿清單（格子與全螢幕共用） */
private class GalleryState {
    var access by mutableStateOf(MediaAccess.NONE)
    var asked by mutableStateOf(false)
    var reload by mutableIntStateOf(0)
    var gallery by mutableStateOf(emptyList<GalleryItem>())
    var bucket by mutableStateOf<String?>(null)
    val buckets: List<Triple<String, String, Int>>
        get() = gallery.filter { it.bucketId != null }.groupBy { it.bucketId!! }
            .map { (id, list) -> Triple(id, list.first().bucketName.orEmpty(), list.size) }
    val shown: List<GalleryItem> get() = bucket?.let { b -> gallery.filter { it.bucketId == b } } ?: gallery
}

/**
 * 打字框下方展開的相簿格子（像 LINE）：最新的在前，上方可切換相簿；最多選 10 個，右上角顯示選取順序。
 * 頂端的把手往上拖放大到全螢幕（頂端可左右滑動切換相簿），往下拖收起。長按一張後滑動可一次選多張。
 * includeVideo＝收藏可以選影片；聊天室只選照片。
 */
@Composable
fun MediaPickerPanel(
    includeVideo: Boolean,
    selected: List<GalleryItem>,
    onChange: (List<GalleryItem>) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val state = remember { GalleryState().apply { access = mediaAccess(context) } }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        state.asked = true
        state.access = mediaAccess(context)
        state.reload++
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val now = mediaAccess(context)
        if (now != state.access) { state.access = now; state.reload++ }
    }
    // 第一次打開就詢問權限
    LaunchedEffect(Unit) { if (state.access == MediaAccess.NONE) launcher.launch(mediaPermissions()) }
    LaunchedEffect(includeVideo, state.reload, state.access) {
        if (state.access != MediaAccess.NONE) state.gallery = MediaInfo.gallery(context, includeVideo)
    }
    var fullScreen by remember { mutableStateOf(false) }
    // 點縮圖打開的預覽：打開當下的相簿內容與第幾張
    var preview by remember { mutableStateOf<Pair<List<GalleryItem>, Int>?>(null) }
    val onPreview: (Int) -> Unit = { index -> preview = state.shown to index }
    // 拖曳把手時格子跟著手指變高／變矮
    var dragPx by remember { mutableFloatStateOf(0f) }
    val baseHeight = 300.dp
    val panelHeight = (baseHeight - with(density) { dragPx.toDp() }).coerceIn(160.dp, 640.dp)

    Column(modifier.fillMaxWidth().height(panelHeight).background(MaterialTheme.colorScheme.surface)) {
        DragHandle(
            onDrag = { dragPx += it },
            onDragEnd = {
                val dp = with(density) { dragPx.toDp() }
                dragPx = 0f
                when {
                    dp < (-80).dp -> fullScreen = true
                    dp > 80.dp -> onClose()
                }
            }
        )
        if (state.access == MediaAccess.NONE) {
            PermissionAsk(state.asked) { if (state.asked) openAppDetails(context) else launcher.launch(mediaPermissions()) }
        } else {
            var bucketMenu by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    TextButton(onClick = { bucketMenu = true }) {
                        Text(
                            (state.buckets.firstOrNull { it.first == state.bucket }?.second ?: stringResource(R.string.media_recent)) + " ▾",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DropdownMenu(expanded = bucketMenu, onDismissRequest = { bucketMenu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.media_recent)) }, onClick = { state.bucket = null; bucketMenu = false })
                        state.buckets.forEach { (id, name, _) ->
                            DropdownMenuItem(text = { Text(name) }, onClick = { state.bucket = id; bucketMenu = false })
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (state.access == MediaAccess.PARTIAL) {
                    TextButton(onClick = { launcher.launch(mediaPermissions()) }) { Text(stringResource(R.string.media_pick_more)) }
                }
                Text(
                    stringResource(R.string.media_selected_count, selected.size, MAX_PICK),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            GalleryGrid(state.shown, selected, onChange, onOpen = onPreview, modifier = Modifier.fillMaxSize())
        }
    }

    if (fullScreen) {
        MediaPickerFullScreen(
            state = state,
            selected = selected,
            onChange = onChange,
            onPickMore = { launcher.launch(mediaPermissions()) },
            onPreview = onPreview,
            onCollapse = { fullScreen = false }
        )
    }
    preview?.let { (list, index) ->
        GalleryPreview(list, index, selected, onChange) { preview = null }
    }
}

/** 格子頂端的拖曳把手 */
@Composable
private fun DragHandle(onDrag: (Float) -> Unit, onDragEnd: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd
                ) { change, amount ->
                    change.consume()
                    onDrag(amount)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(width = 36.dp, height = 4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
    }
}

@Composable
private fun PermissionAsk(asked: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(stringResource(R.string.media_perm_needed), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))
        // 被拒絕過、系統不再跳詢問：直接開本 APP 的應用程式資訊
        Button(onClick = onClick) { Text(stringResource(if (asked) R.string.media_perm_settings else R.string.media_perm_allow)) }
    }
}

/** 全螢幕選圖：頂端可左右滑動切換相簿，把手往下拖或按「完成」回到打字框 */
@Composable
private fun MediaPickerFullScreen(
    state: GalleryState,
    selected: List<GalleryItem>,
    onChange: (List<GalleryItem>) -> Unit,
    onPickMore: () -> Unit,
    onPreview: (Int) -> Unit,
    onCollapse: () -> Unit
) {
    val density = LocalDensity.current
    var dragPx by remember { mutableFloatStateOf(0f) }
    Dialog(
        onDismissRequest = onCollapse,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .offset { IntOffset(0, dragPx.coerceAtLeast(0f).roundToInt()) }
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            DragHandle(
                onDrag = { dragPx += it },
                onDragEnd = {
                    val dp = with(density) { dragPx.toDp() }
                    dragPx = 0f
                    if (dp > 80.dp) onCollapse()
                }
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCollapse) { Icon(Icons.Filled.ExpandMore, contentDescription = stringResource(R.string.cd_collapse)) }
                Text(
                    stringResource(R.string.media_selected_count, selected.size, MAX_PICK),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                if (state.access == MediaAccess.PARTIAL) {
                    TextButton(onClick = onPickMore) { Text(stringResource(R.string.media_pick_more)) }
                }
                TextButton(onClick = onCollapse) { Text(stringResource(R.string.media_done), fontWeight = FontWeight.Bold) }
            }
            // 相簿列：左右滑動，點一下切換
            val albums = remember(state.gallery) {
                listOf(Triple<String?, String?, Int>(null, null, state.gallery.size)) +
                    state.buckets.map { Triple<String?, String?, Int>(it.first, it.second, it.third) }
            }
            LazyRow(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(albums, key = { it.first ?: "_recent" }) { (id, name, count) ->
                    val cover = if (id == null) state.gallery.firstOrNull() else state.gallery.firstOrNull { it.bucketId == id }
                    val chosen = state.bucket == id
                    Column(
                        Modifier
                            .width(76.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { state.bucket = id }
                            .padding(2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    if (chosen) 3.dp else 0.dp,
                                    if (chosen) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    RoundedCornerShape(10.dp)
                                )
                        ) {
                            if (cover != null) MediaThumb(cover.uri, cover.kind, Modifier.fillMaxSize(), 80.dp)
                        }
                        Text(
                            name ?: stringResource(R.string.media_recent),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                            color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(count.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            GalleryGrid(state.shown, selected, onChange, onOpen = onPreview, modifier = Modifier.fillMaxWidth().weight(1f))
        }
    }
}

/**
 * 照片格子：點一下選取／取消；長按一張後不放手滑動，滑過的都會一起選取（從已選的開始滑則一起取消），
 * 滑到上下邊緣會自動捲動。
 */
@Composable
private fun GalleryGrid(
    shown: List<GalleryItem>,
    selected: List<GalleryItem>,
    onChange: (List<GalleryItem>) -> Unit,
    /** 點縮圖打開預覽（還沒選任何照片時） */
    onOpen: (Int) -> Unit,
    modifier: Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val latestShown by rememberUpdatedState(shown)
    val latestSelected by rememberUpdatedState(selected)
    val latestOnChange by rememberUpdatedState(onChange)
    fun tooMany() = Toast.makeText(context, context.getString(R.string.media_max, MAX_PICK), Toast.LENGTH_SHORT).show()
    fun indexAt(pos: Offset): Int? = gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
        pos.x >= info.offset.x && pos.x < info.offset.x + info.size.width &&
            pos.y >= info.offset.y && pos.y < info.offset.y + info.size.height
    }?.index

    LazyVerticalGrid(
        columns = ResponsiveCells(4),
        state = gridState,
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val long = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                val startIndex = indexAt(long.position) ?: return@awaitEachGesture
                val list = latestShown
                if (startIndex !in list.indices) return@awaitEachGesture
                val base = latestSelected.toList()
                val selecting = base.none { it.uri == list[startIndex].uri }
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                var lastEnd = -1
                var warned = false
                fun applyTo(end: Int) {
                    if (end == lastEnd || end !in list.indices) return
                    lastEnd = end
                    val range = if (end >= startIndex) (startIndex..end) else (startIndex downTo end)
                    val touched = range.map { list[it] }
                    val result = if (selecting) {
                        val out = base.toMutableList()
                        for (item in touched) {
                            if (out.any { it.uri == item.uri }) continue
                            if (out.size >= MAX_PICK) { if (!warned) { tooMany(); warned = true }; break }
                            out.add(item)
                        }
                        out
                    } else base.filterNot { b -> touched.any { it.uri == b.uri } }
                    latestOnChange(result)
                }
                applyTo(startIndex)
                var pointer = long.position
                val edge = 56.dp.toPx()
                // 手指停在上下邊緣：自動捲動並繼續選取
                val autoScroll = scope.launch {
                    while (isActive) {
                        val h = size.height
                        val delta = when {
                            pointer.y < edge -> -(edge - pointer.y)
                            pointer.y > h - edge -> pointer.y - (h - edge)
                            else -> 0f
                        }
                        if (delta != 0f) {
                            gridState.scrollBy(delta / 3f)
                            indexAt(pointer)?.let { applyTo(it) }
                        }
                        delay(16)
                    }
                }
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == long.id } ?: break
                        // 長按之後的移動與放開都由這裡處理：格子不捲動、照片也不會被當成點一下
                        change.consume()
                        if (!change.pressed) break
                        pointer = change.position
                        indexAt(pointer)?.let { applyTo(it) }
                    }
                } finally {
                    autoScroll.cancel()
                }
            }
        },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        itemsIndexed(shown, key = { _, it -> it.uri.toString() }) { index, item ->
            val order = selected.indexOfFirst { it.uri == item.uri }
            fun toggle() = togglePick(context, selected, item, onChange)
            Box(
                Modifier
                    .aspectRatio(1f)
                    .clickable {
                        // 選擇模式（已經選了照片）：點一下＝選取／取消；還沒選：點一下＝打開預覽
                        if (selected.isNotEmpty()) toggle() else onOpen(index)
                    }
            ) {
                MediaThumb(item.uri, item.kind, Modifier.fillMaxSize(), 100.dp, item.durationMs)
                // 右上角的選取圓圈：點這裡直接選取（點擊範圍比圓圈大一點，比較好按）
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(40.dp)
                        .clickable { toggle() },
                    contentAlignment = Alignment.Center
                ) {
                    PickCircle(order, 22.dp)
                }
                // 選取中的照片蓋一層淡色，滑動多選時容易看出選到哪裡
                if (order >= 0) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.18f)))
            }
        }
    }
}

/** 選取／取消一張（最多 MAX_PICK 張） */
private fun togglePick(context: Context, selected: List<GalleryItem>, item: GalleryItem, onChange: (List<GalleryItem>) -> Unit) {
    when {
        selected.any { it.uri == item.uri } -> onChange(selected.filterNot { it.uri == item.uri })
        selected.size >= MAX_PICK -> Toast.makeText(context, context.getString(R.string.media_max, MAX_PICK), Toast.LENGTH_SHORT).show()
        else -> onChange(selected + item)
    }
}

/** 選取圓圈：選了是綠底白字的順序號碼，沒選是半透明白框 */
@Composable
private fun PickCircle(order: Int, diameter: Dp) {
    Box(
        Modifier
            .size(diameter)
            .clip(CircleShape)
            .background(if (order >= 0) Color(0xFF06C755) else Color.Black.copy(alpha = 0.18f))
            .border(2.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (order >= 0) Text((order + 1).toString(), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}

/**
 * 點縮圖打開的預覽：可以左右滑看同一個相簿、兩指縮放；右上角圓圈選取，下方「完成」回到選圖。
 * 影片顯示封面，點播放鍵用其他 APP 播放。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryPreview(
    list: List<GalleryItem>,
    startIndex: Int,
    selected: List<GalleryItem>,
    onChange: (List<GalleryItem>) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0))) { list.size }
    var zoomed by remember { mutableStateOf(false) }
    LaunchedEffect(pager.currentPage) { zoomed = false }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(
                state = pager,
                key = { list[it].uri.toString() },
                beyondViewportPageCount = 1,
                userScrollEnabled = !zoomed,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val item = list[page]
                ZoomableImage(
                    uri = item.uri,
                    kind = item.kind,
                    isCurrent = page == pager.currentPage,
                    onTap = {},
                    onZoomChange = { if (page == pager.currentPage) zoomed = it },
                    onPlay = { openWithOtherApp(context, item.toAttachment()) }
                )
            }
            val current = list.getOrNull(pager.currentPage)
            Row(
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = Color.White) }
                Spacer(Modifier.weight(1f))
                if (current != null) {
                    val order = selected.indexOfFirst { it.uri == current.uri }
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { togglePick(context, selected, current, onChange) },
                        contentAlignment = Alignment.Center
                    ) { PickCircle(order, 30.dp) }
                }
            }
            Button(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) { Text(stringResource(R.string.media_done_n, selected.size)) }
        }
    }
}

/** 打字框上方：已選的照片縮圖，每張可以按 ✕ 拿掉 */
@Composable
fun SelectedStrip(items: List<GalleryItem>, onRemove: (GalleryItem) -> Unit) {
    if (items.isEmpty()) return
    LazyRow(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items, key = { it.uri.toString() }) { item ->
            Box(Modifier.size(58.dp)) {
                MediaThumb(item.uri, item.kind, Modifier.size(54.dp).align(Alignment.BottomStart).clip(RoundedCornerShape(8.dp)), 60.dp, item.durationMs)
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.inverseSurface)
                        .clickable { onRemove(item) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel), tint = MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}
