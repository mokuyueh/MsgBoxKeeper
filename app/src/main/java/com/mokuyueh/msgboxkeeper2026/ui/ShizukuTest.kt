package com.mokuyueh.msgboxkeeper2026.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.ui.theme.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.ConversationRef
import com.mokuyueh.msgboxkeeper2026.data.ShizukuReader
import com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.ListResult
import com.mokuyueh.msgboxkeeper2026.data.ShizukuReader.State
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import com.mokuyueh.msgboxkeeper2026.ui.theme.themeHeader
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.text.DateFormat
import java.util.Date

/** 縮圖快取：同一個畫面來回捲動不用一直重讀 */
private val thumbCache = android.util.LruCache<String, ImageBitmap>(300)

/**
 * 開發者選項 →「Shizuku 讀圖測試」（S1～S5）：
 * 檢查 Shizuku 狀態 → 選聊天室 → 列出 LINE 資料夾裡的圖片 → 點開看大圖。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShizukuTestScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    val state = remember(refresh) { ShizukuReader.state(context) }
    val grant = rememberAlbumGrant { refresh++ }

    // Shizuku 啟動、停止、授權結果都會通知：收到就重新檢查狀態
    DisposableEffect(Unit) {
        val onBinder = Shizuku.OnBinderReceivedListener { refresh++ }
        val onDead = Shizuku.OnBinderDeadListener { refresh++ }
        val onPerm = Shizuku.OnRequestPermissionResultListener { _, _ -> refresh++ }
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(onBinder)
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

    val chats by produceState<List<ConversationRef>>(emptyList()) {
        value = withContext(Dispatchers.IO) {
            AppDatabase.get(context).messageDao().conversationRefs()
                .filter { ShizukuReader.chatIdOf(it.conversationKey) != null }
        }
    }
    var chosen by remember { mutableStateOf<ConversationRef?>(null) }
    var picking by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ListResult?>(null) }
    var viewing by remember { mutableStateOf<ShizukuReader.Item?>(null) }
    var showHelp by remember { mutableStateOf(false) }

    fun load(ref: ConversationRef) {
        val id = ShizukuReader.chatIdOf(ref.conversationKey) ?: return
        chosen = ref
        loading = true
        result = null
        scope.launch {
            result = ShizukuReader.list(context, id)
            loading = false
        }
    }
    val chatId = chosen?.let { ShizukuReader.chatIdOf(it.conversationKey) }

    LargeTitleScaffold(
        title = stringResource(R.string.shz_title),
        topBar = { titleAlpha ->
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = themedTopBarColors(),
                title = { FadingTitle(stringResource(R.string.shz_title), titleAlpha) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                },
                actions = {
                    IconButton(onClick = { showHelp = true }) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = stringResource(R.string.shz_help_title))
                    }
                }
            )
        }
    ) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        val items = (result as? ListResult.Ok)?.items.orEmpty().filter { it.hasThumb }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(100.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // S1：狀態
            item(span = { GridItemSpan(maxLineSpan) }) {
                StatusCard(
                    state = state,
                    onRefresh = { refresh++ },
                    onInstall = {
                        val i = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${ShizukuReader.SHIZUKU_PACKAGE}"))
                        runCatching { context.startActivity(i) }.onFailure {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW,
                                    Uri.parse("https://play.google.com/store/apps/details?id=${ShizukuReader.SHIZUKU_PACKAGE}")))
                            }
                        }
                    },
                    onOpenShizuku = {
                        context.packageManager.getLaunchIntentForPackage(ShizukuReader.SHIZUKU_PACKAGE)
                            ?.let { runCatching { context.startActivity(it) } }
                    },
                    onGrant = grant,
                    onHelp = { showHelp = true }
                )
            }
            // S2：選聊天室
            item(span = { GridItemSpan(maxLineSpan) }) {
                BlockGroup(side = 0.dp) {
                    BlockItem(
                        modifier = Modifier.clickable(enabled = state == State.READY) { picking = true },
                        headlineContent = { Text(stringResource(R.string.shz_pick_chat)) },
                        supportingContent = {
                            Text(
                                chosen?.conversationTitle
                                    ?: if (state == State.READY) stringResource(R.string.shz_pick_hint)
                                       else stringResource(if (ShizukuReader.direct) R.string.dfa_need else R.string.shz_err_not_ready)
                            )
                        }
                    )
                }
            }
            // S4：結果
            item(span = { GridItemSpan(maxLineSpan) }) {
                ResultLine(loading, result)
            }
            // S3：縮圖
            if (chatId != null) {
                items(items, key = { it.id }) { item ->
                    Thumb(item, chatId) { viewing = item }
                }
            }
        }
    }
    }

    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(stringResource(R.string.shz_pick_chat)) },
            text = {
                if (chats.isEmpty()) Text(stringResource(R.string.shz_no_chats))
                else LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(chats, key = { it.conversationKey }) { ref ->
                        ListItem(
                            modifier = Modifier.clickable { picking = false; load(ref) },
                            headlineContent = {
                                Text(ref.conversationTitle + if (ref.isGroup) "（" + stringResource(R.string.group_label) + "）" else "")
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text(stringResource(R.string.shz_help_title)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 480.dp)) {
                    item { Text(stringResource(R.string.shz_help_body)) }
                }
            },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text(stringResource(R.string.close)) } }
        )
    }

    val v = viewing
    if (v != null && chatId != null) FullImage(v, chatId) { viewing = null }
}

@Composable
internal fun StatusCard(
    state: State,
    onRefresh: () -> Unit,
    onInstall: () -> Unit,
    onOpenShizuku: () -> Unit,
    onGrant: () -> Unit,
    /** null＝不顯示「Shizuku 設定說明」按鈕（設定頁下面已經有一項了） */
    onHelp: (() -> Unit)? = null,
    /** F4：已就緒時的說明（設定頁用正式功能的說明，開發者測試頁維持原本的） */
    readyDesc: Int = R.string.shz_ready_desc
) {
    if (ShizukuReader.direct) { DirectStatusCard(state == State.READY, onRefresh, onGrant); return }
    val (label, desc) = when (state) {
        State.NOT_INSTALLED -> R.string.shz_not_installed to R.string.shz_not_installed_desc
        State.NOT_RUNNING -> R.string.shz_not_running to R.string.shz_not_running_desc
        State.TOO_OLD -> R.string.shz_too_old to R.string.shz_too_old_desc
        State.NOT_GRANTED -> R.string.shz_not_granted to R.string.shz_not_granted_desc
        State.READY -> R.string.shz_ready to readyDesc
    }
    val ok = state == State.READY
    Surface(Modifier.fillMaxWidth(), shape = BlockShape, color = blockColor()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline, null,
                    tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.shz_status) + "：" + stringResource(label), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, stringResource(R.string.shz_refresh)) }
            }
            Text(stringResource(desc), style = MaterialTheme.typography.bodyMedium)
            // A18：Shizuku 沒在執行、而且 USB 偵錯是關著的：說明關掉 USB 偵錯會讓 Shizuku 停止
            val context = LocalContext.current
            if (state == State.NOT_RUNNING && !usbDebugOn(context)) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.shz_usb_off),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            // A19：未安裝時提供下載位置：thedjchi 修改版（推薦，排前面）＋官方 Play 版（Android 17 以上不顯示）
            if (state == State.NOT_INSTALLED) {
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ShizukuReader.FORK_RELEASES_URL))) }
                }) { Text(stringResource(R.string.shz_install_fork)) }
                if (!ShizukuReader.officialUnsupported) {
                    OutlinedButton(onClick = onInstall) { Text(stringResource(R.string.shz_install)) }
                }
            }
            if (!ok) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (state) {
                        State.NOT_INSTALLED -> Unit
                        State.NOT_RUNNING, State.TOO_OLD -> FilledTonalButton(onClick = onOpenShizuku) { Text(stringResource(R.string.shz_open)) }
                        State.NOT_GRANTED -> FilledTonalButton(onClick = onGrant) { Text(stringResource(R.string.shz_grant)) }
                        State.READY -> Unit
                    }
                    if (onHelp != null) TextButton(onClick = onHelp) { Text(stringResource(R.string.shz_help_title)) }
                }
            }
        }
    }
}

/** 手機的「USB 偵錯」是否開著（關掉時 Shizuku 會停止） */
internal fun usbDebugOn(context: android.content.Context): Boolean = runCatching {
    android.provider.Settings.Global.getInt(context.contentResolver, android.provider.Settings.Global.ADB_ENABLED, 0) == 1
}.getOrDefault(true)

/** Android 10 以下：不用 Shizuku，顯示「存取檔案」權限的狀態 */
@Composable
private fun DirectStatusCard(ok: Boolean, onRefresh: () -> Unit, onGrant: () -> Unit) {
    val context = LocalContext.current
    Surface(Modifier.fillMaxWidth(), shape = BlockShape, color = blockColor()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline, null,
                    tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    stringResource(R.string.dfa_status) + "：" + stringResource(if (ok) R.string.dfa_granted else R.string.dfa_denied),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, stringResource(R.string.shz_refresh)) }
            }
            Text(stringResource(if (ok) R.string.dfa_granted_desc else R.string.dfa_denied_desc), style = MaterialTheme.typography.bodyMedium)
            if (!ok) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onGrant) { Text(stringResource(R.string.dfa_grant)) }
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
                            )
                        }
                    }) { Text(stringResource(R.string.dfa_open_settings)) }
                }
            }
        }
    }
}

@Composable
private fun ResultLine(loading: Boolean, result: ListResult?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        when {
            loading -> {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.shz_reading))
            }
            result is ListResult.Ok -> Text(
                stringResource(R.string.shz_result_ok, result.fileCount, result.items.count { it.hasThumb }),
                color = MaterialTheme.colorScheme.primary
            )
            result is ListResult.NotReady -> Text(stringResource(R.string.shz_err_not_ready), color = MaterialTheme.colorScheme.error)
            result is ListResult.FolderMissing -> Text(stringResource(R.string.shz_err_missing), color = MaterialTheme.colorScheme.error)
            result is ListResult.Blocked -> Text(stringResource(R.string.shz_err_blocked) + "\n" + result.detail, color = MaterialTheme.colorScheme.error)
            result is ListResult.Failed -> Text(stringResource(R.string.shz_err_other) + "\n" + result.detail, color = MaterialTheme.colorScheme.error)
            else -> Unit
        }
    }
}

@Composable
private fun Thumb(item: ShizukuReader.Item, chatId: String, onClick: () -> Unit) {
    val context = LocalContext.current
    val path = item.thumbPath(chatId)
    val bmp by produceState<ImageBitmap?>(thumbCache.get(path), path) {
        if (value == null) {
            value = ShizukuReader.read(context, path)?.let { bytes ->
                runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
            }?.also { thumbCache.put(path, it) }
        }
    }
    Box(
        Modifier.aspectRatio(1f).clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Filled.BrokenImage, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 點開看大圖：讀原始畫質（沒有就讀一般原圖），可以兩指縮放 */
@Composable
private fun FullImage(item: ShizukuReader.Item, chatId: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var loaded by remember { mutableStateOf(false) }
    val bmp by produceState<ImageBitmap?>(null, item.id) {
        val bytes = if (item.hasPlain || item.hasOriginal) ShizukuReader.read(context, item.fullPath(chatId)) else null
        value = bytes?.let { decodeSampled(it, 2048) }
        loaded = true
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val ts = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 6f)
        offset = if (scale == 1f) androidx.compose.ui.geometry.Offset.Zero else offset + pan
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
            val b = bmp
            when {
                b != null -> Image(
                    b, null,
                    Modifier.fillMaxSize().transformable(ts).graphicsLayer {
                        scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y
                    },
                    contentScale = ContentScale.Fit
                )
                !loaded -> CircularProgressIndicator()
                else -> Text(stringResource(R.string.shz_cannot_show), color = Color.White, modifier = Modifier.padding(24.dp))
            }
            Text(
                DateFormat.getDateTimeInstance().format(Date(item.time)) + if (item.hasOriginal) " · original" else "",
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp)
            )
        }
    }
}

/** 大圖先縮到最長邊約 maxSide，避免超大照片把記憶體用光 */
private fun decodeSampled(bytes: ByteArray, maxSide: Int): ImageBitmap? = runCatching {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
    if (o.outWidth <= 0) return null
    var sample = 1
    while (maxOf(o.outWidth, o.outHeight) / sample > maxSide) sample *= 2
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}.getOrNull()
