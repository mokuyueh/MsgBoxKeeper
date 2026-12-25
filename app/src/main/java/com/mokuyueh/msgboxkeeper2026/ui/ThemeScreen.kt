package com.mokuyueh.msgboxkeeper2026.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.UploadFile
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import androidx.compose.material3.Checkbox
import com.mokuyueh.msgboxkeeper2026.ui.theme.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.LineThemeStore
import com.mokuyueh.msgboxkeeper2026.ui.theme.LineThemeData
import com.mokuyueh.msgboxkeeper2026.ui.theme.ThemeImages
import com.mokuyueh.msgboxkeeper2026.ui.theme.themeHeader
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/** LINE 主題資料夾在「檔案」APP 裡的位置 */
private const val LINE_THEME_DOC_ID = "primary:Android/data/jp.naver.line.android/files/theme"

/** 「LINE 主題（實驗）」管理頁：匯入、切換、排序、改名、刪除 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ThemeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val active by LineThemeStore.active.collectAsStateWithLifecycle()
    val version by LineThemeStore.version.collectAsStateWithLifecycle()
    val themes = remember(version) { LineThemeStore.sortedList(context) }
    val sort = remember(version) { LineThemeStore.sort(context) }

    var showSteps by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var renameFor by remember { mutableStateOf<LineThemeStore.Meta?>(null) }
    var storeUrlFor by remember { mutableStateOf<LineThemeStore.Meta?>(null) }
    var deleteFor by remember { mutableStateOf<LineThemeStore.Meta?>(null) }
    // 選到的主題檔：一個走原本的流程，兩個以上走批次匯入
    var picked by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var grid by remember { mutableStateOf(LineThemeStore.grid(context)) }

    // 排序模式：order＝畫面上的順序（拖拉時即時調整），dragging＝正在拖的主題
    var reordering by remember { mutableStateOf(false) }
    val order = remember { mutableStateListOf<String>() }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableIntStateOf(1) }
    // 格狀顯示用：拖拉中的位移、一排幾格、每格大小
    var gridOffset by remember { mutableStateOf(Offset.Zero) }
    var gridColumns by remember { mutableIntStateOf(3) }
    var cellSize by remember { mutableStateOf(IntSize(1, 1)) }

    fun startReorder() {
        order.clear()
        order.addAll(themes.map { it.key })
        reordering = true
    }
    fun finishReorder() {
        LineThemeStore.setCustomOrder(context, order.toList())
        reordering = false
        dragging = null
        dragOffset = 0f
        gridOffset = Offset.Zero
    }
    fun dragBy(key: String, dy: Float) {
        dragOffset += dy
        val h = rowHeight.toFloat().coerceAtLeast(1f)
        var i = order.indexOf(key)
        while (dragOffset > h / 2 && i in 0 until order.lastIndex) {
            order.add(i + 1, order.removeAt(i)); i++; dragOffset -= h
        }
        while (dragOffset < -h / 2 && i > 0) {
            order.add(i - 1, order.removeAt(i)); i--; dragOffset += h
        }
    }
    // 格狀排序：往旁邊或上下拖過半格就換位置。第 0 格固定是「預設樣式」
    fun dragCover(key: String, move: Offset) {
        gridOffset += move
        val cw = cellSize.width.toFloat().coerceAtLeast(1f)
        val ch = cellSize.height.toFloat().coerceAtLeast(1f)
        val i = order.indexOf(key)
        if (i < 0) return
        val slot = i + 1
        val col = slot % gridColumns
        val row = slot / gridColumns
        val toCol = (col + gridOffset.x / cw).roundToInt().coerceIn(0, gridColumns - 1)
        val toRow = (row + gridOffset.y / ch).roundToInt().coerceAtLeast(0)
        val to = (toRow * gridColumns + toCol).coerceIn(1, order.size)
        if (to != slot) {
            order.add(to - 1, order.removeAt(i))
            // 換到新格子後，扣掉格子移動的距離，封面才會留在手指下面
            gridOffset -= Offset((to % gridColumns - col) * cw, (to / gridColumns - row) * ch)
        }
    }
    BackHandler(enabled = reordering) { finishReorder() }

    // 主題的選單（清單按 ⋮、格狀長按封面，內容一樣）
    @Composable
    fun ThemeMenu(meta: LineThemeStore.Meta, modifier: Modifier = Modifier) {
        DropdownMenu(
            expanded = menuFor == meta.key,
            onDismissRequest = { menuFor = null },
            modifier = modifier
        ) {
            DropdownMenuItem(text = { Text(stringResource(R.string.theme_rename)) }, onClick = {
                menuFor = null
                renameFor = meta
            })
            DropdownMenuItem(text = { Text(stringResource(R.string.theme_lookup)) }, onClick = {
                menuFor = null
                // 1.4.5.1：之前匯入時漏掉 ID、但名稱裡看得到的，直接補上再查
                val fromName = if (meta.themeId == null) meta.customName?.let { LineThemeStore.idFromText(it) } else null
                if (fromName != null) LineThemeStore.setThemeId(context, meta.key, fromName)
                if (meta.themeId == null && fromName == null) {
                    storeUrlFor = meta
                } else scope.launch {
                    val ok = LineThemeStore.lookupStore(context, meta.key, replaceCustomName = true)
                    if (ok) toast(context, R.string.theme_lookup_done)
                    else {
                        // 查不到：讓使用者修正網址或 ID
                        toast(context, R.string.theme_lookup_failed)
                        storeUrlFor = LineThemeStore.get(context, meta.key) ?: meta
                    }
                }
            })
            DropdownMenuItem(
                text = { Text(stringResource(R.string.theme_open_store)) },
                enabled = meta.themeId != null,
                onClick = {
                    menuFor = null
                    meta.themeId?.let { openStore(context, it) }
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.chat_action_delete), color = MaterialTheme.colorScheme.error) },
                onClick = {
                    menuFor = null
                    deleteFor = meta
                }
            )
        }
    }

    // 備案：從檔案選（先把主題檔複製到「下載」等資料夾）
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) picked = uris.distinct()
    }

    LargeTitleScaffold(
        title = stringResource(R.string.theme_title),
        topBar = { titleAlpha ->
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = themedTopBarColors(),
                title = { FadingTitle(stringResource(R.string.theme_title), titleAlpha) },
                navigationIcon = {
                    IconButton(onClick = { if (reordering) finishReorder() else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                },
                actions = {
                    if (reordering) {
                        TextButton(onClick = { finishReorder() }) { Text(stringResource(R.string.theme_sort_done)) }
                    } else {
                        IconButton(onClick = { showSteps = true }) {
                            Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = stringResource(R.string.theme_how_to))
                        }
                    }
                }
            )
        }
    ) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            if (!reordering) {
                Text(
                    stringResource(R.string.theme_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp)
                )
                BlockGroup {
                    OneTimeTip(Tips.THEME_IMPORT, stringResource(R.string.tip_theme_import)) {
                        BlockItem(
                            modifier = Modifier.clickable {
                                if (!openLineThemeFolder(context)) showSteps = true
                            },
                            leadingContent = { Icon(Icons.Filled.FolderOpen, contentDescription = null) },
                            headlineContent = { Text(stringResource(R.string.theme_open_folder)) },
                            supportingContent = { Text(stringResource(R.string.theme_open_folder_desc)) }
                        )
                    }
                    BlockItem(
                        modifier = Modifier.clickable { picker.launch(arrayOf("*/*")) },
                        leadingContent = { Icon(Icons.Filled.UploadFile, contentDescription = null) },
                        headlineContent = { Text(stringResource(R.string.theme_pick_file)) },
                        supportingContent = { Text(stringResource(R.string.theme_pick_file_desc)) }
                    )
                }
            }

            // 「主題管理」＋右側排序方式按鈕
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 28.dp, end = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.theme_manage),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                if (reordering) {
                    Text(
                        stringResource(if (grid) R.string.theme_sort_hint_grid else R.string.theme_sort_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 12.dp, top = 12.dp, bottom = 12.dp)
                    )
                } else Box {
                    TextButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.theme_sort_cd))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(sortLabel(sort)))
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        LineThemeStore.Sort.entries.forEach { s ->
                            DropdownMenuItem(
                                text = { Text(stringResource(sortLabel(s))) },
                                trailingIcon = { if (s == sort) Icon(Icons.Filled.Check, contentDescription = null) },
                                onClick = {
                                    showSortMenu = false
                                    LineThemeStore.setSort(context, s)
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.theme_sort_edit)) },
                            enabled = themes.size > 1,
                            onClick = {
                                showSortMenu = false
                                startReorder()
                            }
                        )
                    }
                }
                if (!reordering) IconButton(onClick = {
                    grid = !grid
                    LineThemeStore.setGrid(context, grid)
                }) {
                    Icon(
                        if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                        contentDescription = stringResource(if (grid) R.string.theme_view_list else R.string.theme_view_grid)
                    )
                }
            }

            val shown = if (reordering) order.mapNotNull { k -> themes.firstOrNull { it.key == k } } else themes
            if (grid) BlockGroup(dividers = false) {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(8.dp)) {
                    // 手機一排 3 個，空間夠寬時放更多
                    val columns = (maxWidth / 128.dp).toInt().coerceIn(3, 8)
                    SideEffect { gridColumns = columns }
                    CoverGrid(columns, onCell = { cellSize = it }) {
                        CoverCell(
                            cover = null,
                            title = stringResource(R.string.theme_default),
                            selected = active == null,
                            modifier = Modifier.clickable(enabled = !reordering) { LineThemeStore.setActive(context, null) }
                        )
                        shown.forEach { meta ->
                            key(meta.key) {
                                val cover = rememberThemeCover(meta.key, version)
                                val isDragging = dragging == meta.key
                                Box(
                                    Modifier
                                        .zIndex(if (isDragging) 1f else 0f)
                                        .offset { if (isDragging) IntOffset(gridOffset.x.roundToInt(), gridOffset.y.roundToInt()) else IntOffset.Zero }
                                ) {
                                    CoverCell(
                                        cover = cover,
                                        title = meta.displayName,
                                        selected = active == meta.key,
                                        lifted = isDragging,
                                        modifier = if (reordering) Modifier.pointerInput(meta.key) {
                                            // 按住一下再拖：快速滑動時頁面照樣可以捲動
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { dragging = meta.key; gridOffset = Offset.Zero },
                                                onDragEnd = { dragging = null; gridOffset = Offset.Zero },
                                                onDragCancel = { dragging = null; gridOffset = Offset.Zero },
                                                onDrag = { change, amount ->
                                                    change.consume()
                                                    dragCover(meta.key, amount)
                                                }
                                            )
                                        } else Modifier.combinedClickable(
                                            onLongClick = { menuFor = meta.key },
                                            onClick = {
                                                ThemeImages.clear()
                                                LineThemeStore.setActive(context, meta.key)
                                            }
                                        )
                                    )
                                    ThemeMenu(meta)
                                }
                            }
                        }
                    }
                }
            }
            else BlockGroup {
                // 預設樣式：固定在最上面，不參與排序
                ThemeRow(
                    cover = null,
                    title = stringResource(R.string.theme_default),
                    subtitle = stringResource(R.string.theme_default_desc),
                    selected = active == null,
                    onSelect = { if (!reordering) LineThemeStore.setActive(context, null) },
                    onMenu = null
                )
                shown.forEach { meta ->
                    key(meta.key) {
                        val cover = rememberThemeCover(meta.key, version)
                        val isDragging = dragging == meta.key
                        Box(
                            Modifier
                                .zIndex(if (isDragging) 1f else 0f)
                                .offset { IntOffset(0, if (isDragging) dragOffset.roundToInt() else 0) }
                                .onSizeChanged { rowHeight = it.height }
                                // 長按就進入排序並直接拖（themes 也當 key：主題清單變了要重新綁定，startReorder 才拿得到最新清單）
                                .pointerInput(meta.key, themes) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            if (!reordering) startReorder()
                                            dragging = meta.key
                                            dragOffset = 0f
                                        },
                                        onDragEnd = { dragging = null; dragOffset = 0f },
                                        onDragCancel = { dragging = null; dragOffset = 0f },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragBy(meta.key, amount.y)
                                        }
                                    )
                                }
                        ) {
                            Surface(
                                color = if (isDragging) MaterialTheme.colorScheme.surfaceContainerHigh else androidx.compose.ui.graphics.Color.Transparent,
                                shadowElevation = if (isDragging) 6.dp else 0.dp
                            ) {
                                ThemeRow(
                                    cover = cover,
                                    title = meta.displayName,
                                    subtitle = stringResource(R.string.theme_file_name, meta.manifestName),
                                    selected = active == meta.key,
                                    onSelect = {
                                        if (!reordering) {
                                            ThemeImages.clear()
                                            LineThemeStore.setActive(context, meta.key)
                                        }
                                    },
                                    onMenu = if (reordering) null else ({ menuFor = meta.key }),
                                    dragHandle = if (!reordering) null else ({
                                        Icon(
                                            Icons.Filled.DragHandle,
                                            contentDescription = stringResource(R.string.theme_drag_handle),
                                            modifier = Modifier
                                                .padding(12.dp)
                                                .pointerInput(meta.key) {
                                                    detectDragGestures(
                                                        onDragStart = { dragging = meta.key; dragOffset = 0f },
                                                        onDragEnd = { dragging = null; dragOffset = 0f },
                                                        onDragCancel = { dragging = null; dragOffset = 0f },
                                                        onDrag = { change, amount ->
                                                            change.consume()
                                                            dragBy(meta.key, amount.y)
                                                        }
                                                    )
                                                }
                                        )
                                    })
                                )
                            }
                            ThemeMenu(meta, Modifier.align(Alignment.TopEnd))
                        }
                    }
                }
            }
            if (themes.isEmpty()) {
                Text(
                    stringResource(R.string.theme_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp)
                )
            }
            // 外層不再幫忙留系統導覽列（手勢條）的空間：最底下自己留，最後一項才不會被擋住
            Spacer(Modifier.navigationBarsPadding().height(24.dp))
        }
    }
    }

    // F14：「如何取得主題」改成整頁顯示
    SubPage(showSteps, stringResource(R.string.theme_how_to), { showSteps = false }) {
        BlockGroup(dividers = false) {
            Text(
                stringResource(R.string.theme_steps),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
            )
        }
    }

    if (picked.size == 1) ThemeImportFlow(picked.first()) { picked = emptyList() }
    else if (picked.size > 1) ThemeBatchImport(picked) { picked = emptyList() }

    renameFor?.let { meta ->
        var name by remember(meta.key) { mutableStateOf(meta.displayName) }
        AlertDialog(
            onDismissRequest = { renameFor = null },
            title = { Text(stringResource(R.string.theme_rename)) },
            text = {
                DoubleTapSelect { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) }
            },
            confirmButton = {
                TextButton(onClick = {
                    // 清空＝改回自動取得的名稱
                    LineThemeStore.rename(context, meta.key, name.takeIf { it.isNotBlank() && it != (meta.storeName ?: meta.manifestName) })
                    renameFor = null
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = { TextButton(onClick = { renameFor = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    // 「到 LINE STORE 查名稱」：沒有主題 ID 或查不到時，輸入網址或 ID
    storeUrlFor?.let { meta ->
        var text by remember(meta.key) { mutableStateOf(meta.themeId?.let { LineThemeStore.storeUrl(it) } ?: "") }
        AlertDialog(
            onDismissRequest = { storeUrlFor = null },
            title = { Text(stringResource(R.string.theme_lookup)) },
            text = {
                Column {
                    Text(stringResource(R.string.theme_store_url_hint), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    DoubleTapSelect { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = LineThemeStore.idFromText(text)
                    if (id == null) {
                        toast(context, R.string.theme_store_url_invalid)
                    } else {
                        storeUrlFor = null
                        LineThemeStore.setThemeId(context, meta.key, id)
                        scope.launch {
                            val ok = LineThemeStore.lookupStore(context, meta.key, replaceCustomName = true)
                            toast(context, if (ok) R.string.theme_lookup_done else R.string.theme_lookup_failed)
                        }
                    }
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = { TextButton(onClick = { storeUrlFor = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    deleteFor?.let { meta ->
        ConfirmDialog(
            title = stringResource(R.string.chat_action_delete),
            text = stringResource(R.string.theme_delete_msg, meta.displayName),
            destructive = true,
            onConfirm = {
                deleteFor = null
                LineThemeStore.delete(context, meta.key)
            },
            onDismiss = { deleteFor = null }
        )
    }
}

/** 封面：商店封面優先，沒有就用聊天室背景（記住結果，不要每次重畫都重新解析 theme.json） */
@Composable
private fun rememberThemeCover(key: String, version: Int): File? {
    val context = LocalContext.current
    return remember(key, version) {
        LineThemeStore.coverFile(context, key)
            ?: LineThemeData.load(LineThemeStore.themeDir(context, key), key)?.chatPattern
    }
}

/** 封面格狀排列：每格一樣大，依順序由左到右、由上到下。拖拉換位置時格子不會重建，手勢才不會中斷 */
@Composable
private fun CoverGrid(columns: Int, onCell: (IntSize) -> Unit, content: @Composable () -> Unit) {
    Layout(content = content) { measurables, constraints ->
        val w = constraints.maxWidth / columns
        val cells = measurables.map { it.measure(Constraints(minWidth = w, maxWidth = w)) }
        val h = cells.maxOfOrNull { it.height } ?: 0
        onCell(IntSize(w, h))
        val rows = (cells.size + columns - 1) / columns
        layout(constraints.maxWidth, rows * h) {
            cells.forEachIndexed { i, c -> c.placeRelative((i % columns) * w, (i / columns) * h) }
        }
    }
}

/** 格狀顯示的一格：封面＋名稱，使用中的右上角有打勾 */
@Composable
private fun CoverCell(cover: File?, title: String, selected: Boolean, modifier: Modifier = Modifier, lifted: Boolean = false) {
    val bmp = remember(cover?.path) { cover?.let { ThemeImages.bitmap(it) } }
    val primary = MaterialTheme.colorScheme.primary
    Column(
        Modifier.padding(4.dp).clip(RoundedCornerShape(12.dp))
            .background(if (lifted) MaterialTheme.colorScheme.surfaceContainerHighest else androidx.compose.ui.graphics.Color.Transparent)
            .then(modifier).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .then(if (selected) Modifier.border(3.dp, primary, RoundedCornerShape(10.dp)) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) {
                Image(bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Filled.Palette, contentDescription = null)
            }
            if (selected) Icon(
                Icons.Filled.Check,
                contentDescription = stringResource(R.string.theme_in_use),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).clip(CircleShape).background(primary).padding(3.dp).size(18.dp)
            )
        }
        Text(
            title,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
        )
    }
}

private fun sortLabel(s: LineThemeStore.Sort): Int = when (s) {
    LineThemeStore.Sort.NAME -> R.string.theme_sort_name
    LineThemeStore.Sort.DATE -> R.string.theme_sort_date
    LineThemeStore.Sort.CUSTOM -> R.string.theme_sort_custom
}

@Composable
private fun ThemeRow(
    cover: File?,
    title: String,
    subtitle: String,
    selected: Boolean,
    onSelect: () -> Unit,
    onMenu: (() -> Unit)?,
    dragHandle: (@Composable () -> Unit)? = null
) {
    val bmp = remember(cover?.path) { cover?.let { ThemeImages.bitmap(it) } }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Box(
            Modifier
                .size(width = 48.dp, height = 68.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) {
                Image(bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Filled.Palette, contentDescription = null)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when {
            dragHandle != null -> dragHandle()
            onMenu != null -> IconButton(onClick = onMenu) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more))
            }
        }
    }
}

/**
 * 用 Android 內建的「檔案」APP 直接打開 LINE 的主題資料夾。
 * 由使用者自己打開「檔案」APP 時才看得到 Android/data，所以不能用本 APP 的選檔畫面。開不起來回傳 false。
 */
private fun openLineThemeFolder(context: Context): Boolean {
    val uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", LINE_THEME_DOC_ID)
    val types = listOf(DocumentsContract.Document.MIME_TYPE_DIR, "vnd.android.document/root")
    // 1.4.6：先指定系統內建的「檔案」APP；手機上沒有時才讓系統列出其他檔案管理員
    val apps = listOf("com.google.android.documentsui", "com.android.documentsui", null)
    for (app in apps) for (type in types) {
        // 不能加 FLAG_GRANT_READ_URI_PERMISSION：本 APP 自己沒有這個位置的權限，加了系統會直接拒絕（SecurityException）
        val ok = runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).setPackage(app).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.isSuccess
        if (ok) return true
    }
    return false
}

/** 用瀏覽器（或 LINE）打開主題的 LINE STORE 頁面 */
private fun openStore(context: Context, themeId: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(LineThemeStore.storeUrl(themeId))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

private fun toast(context: Context, res: Int) = Toast.makeText(context, context.getString(res), Toast.LENGTH_SHORT).show()

/** T8：匯入失敗改用錯誤視窗（套用 LINE 主題時顯示主題的錯誤圖） */
private fun showNotTheme(context: Context) =
    ThemeErrorBus.show(context.getString(R.string.theme_import_failed_title), context.getString(R.string.theme_not_theme))

/** 匯入主題檔，成功後在背景查 LINE STORE 的名稱與封面 */
private suspend fun importTheme(
    context: Context,
    uri: Uri,
    scope: CoroutineScope,
    nameMode: LineThemeStore.NameMode
): LineThemeStore.Meta? {
    val meta = runCatching { LineThemeStore.import(context, uri, nameMode) }.getOrNull()
    if (meta == null) {
        showNotTheme(context)
        return null
    }
    // 重新匯入同一個主題時，舊圖片可能還在快取裡
    ThemeImages.clear()
    toast(context, R.string.theme_imported)
    // NonCancellable：視窗關掉（scope 跟著取消）後也讓查詢跑完。直接匯入時只補封面，不換名字
    if (meta.themeId != null) scope.launch(NonCancellable) { LineThemeStore.lookupStore(context, meta.key) }
    return meta
}

/**
 * 匯入一個主題檔的完整流程（APP 內選檔、從「檔案」APP 分享都走這裡）：
 * - 檔名有意義（例如「小松先生.zip」）：跳出「匯入主題」視窗，選直接匯入或自動更名後匯入，可勾「匯入後立即套用」
 * - 檔名沒意義（themefile.24）：直接自動更名匯入，再問要不要立即套用
 */
@Composable
private fun ThemeImportFlow(uri: Uri, onFinished: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // null＝檢查中
    var peek by remember(uri) { mutableStateOf<LineThemeStore.Peek?>(null) }
    var fileName by remember(uri) { mutableStateOf<String?>(null) }
    var askName by remember(uri) { mutableStateOf(false) }
    var imported by remember(uri) { mutableStateOf<LineThemeStore.Meta?>(null) }
    var applyNow by remember(uri) { mutableStateOf(true) }

    fun apply(meta: LineThemeStore.Meta) {
        ThemeImages.clear()
        LineThemeStore.setActive(context, meta.key)
    }

    LaunchedEffect(uri) {
        val p = LineThemeStore.peek(context, uri)
        if (p == null) {
            showNotTheme(context)
            onFinished()
            return@LaunchedEffect
        }
        peek = p
        fileName = LineThemeStore.meaningfulFileName(context, uri)
        if (fileName != null) {
            askName = true
        } else {
            val meta = importTheme(context, uri, scope, LineThemeStore.NameMode.Keep)
            if (meta == null) onFinished() else imported = meta
        }
    }

    val p = peek
    val name = fileName
    if (askName && p != null && name != null) {
        fun doImport(mode: LineThemeStore.NameMode) {
            askName = false
            scope.launch {
                val meta = importTheme(context, uri, scope, mode)
                if (meta != null && applyNow) apply(meta)
                onFinished()
            }
        }
        val autoName = if (p.themeId != null) stringResource(R.string.theme_import_auto_store) else p.manifestName
        AlertDialog(
            onDismissRequest = onFinished,
            title = { Text(stringResource(R.string.theme_import_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.theme_import_direct_desc, name))
                    Text(stringResource(R.string.theme_import_auto_desc, autoName))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { applyNow = !applyNow },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = applyNow, onCheckedChange = { applyNow = it })
                        Text(stringResource(R.string.theme_import_apply))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { doImport(LineThemeStore.NameMode.File(name)) }) {
                    Text(stringResource(R.string.theme_import_direct))
                }
            },
            dismissButton = {
                TextButton(onClick = { doImport(LineThemeStore.NameMode.Auto) }) {
                    Text(stringResource(R.string.theme_import_auto))
                }
            }
        )
    }

    imported?.let { meta ->
        AlertDialog(
            onDismissRequest = onFinished,
            title = { Text(stringResource(R.string.theme_title)) },
            text = { Text(stringResource(R.string.theme_apply_now, meta.displayName)) },
            confirmButton = {
                TextButton(onClick = {
                    apply(meta)
                    onFinished()
                }) { Text(stringResource(R.string.theme_apply)) }
            },
            dismissButton = { TextButton(onClick = onFinished) { Text(stringResource(R.string.theme_later)) } }
        )
    }
}

/**
 * 1.4.6 批次匯入：一次選好幾個主題檔。名稱的取法只問一次、套用到全部；
 * 不問要不要立即套用（一次只能用一個主題）。最後告訴使用者匯入幾個、幾個不是主題檔。
 */
@Composable
private fun ThemeBatchImport(uris: List<Uri>, onFinished: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // -1＝還在問名稱；0 以上＝正在處理第幾個
    var step by remember(uris) { mutableIntStateOf(-1) }
    var result by remember(uris) { mutableStateOf<String?>(null) }

    fun start(direct: Boolean) {
        step = 0
        scope.launch {
            val done = ArrayList<LineThemeStore.Meta>()
            uris.forEachIndexed { i, uri ->
                step = i
                val mode = if (!direct) LineThemeStore.NameMode.Auto
                else LineThemeStore.meaningfulFileName(context, uri)?.let { LineThemeStore.NameMode.File(it) } ?: LineThemeStore.NameMode.Keep
                runCatching { LineThemeStore.import(context, uri, mode) }.getOrNull()?.let { done.add(it) }
            }
            ThemeImages.clear()
            // 名稱與封面在背景一個一個查，視窗關掉後也會查完
            launch(NonCancellable) {
                done.filter { it.themeId != null }.distinctBy { it.key }.forEach { LineThemeStore.lookupStore(context, it.key) }
            }
            val bad = uris.size - done.size
            result = if (bad == 0) context.getString(R.string.theme_batch_done, done.size)
            else context.getString(R.string.theme_batch_done_bad, done.size, bad)
        }
    }

    val message = result
    when {
        message != null -> AlertDialog(
            onDismissRequest = onFinished,
            title = { Text(stringResource(R.string.theme_import_title)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = onFinished) { Text(stringResource(R.string.confirm)) } }
        )
        step >= 0 -> AlertDialog(
            // 匯入中不能按外面關掉
            onDismissRequest = {},
            title = { Text(stringResource(R.string.theme_import_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.theme_batch_progress, step + 1, uris.size))
                    LinearProgressIndicator(progress = { (step + 1f) / uris.size }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {}
        )
        else -> AlertDialog(
            onDismissRequest = onFinished,
            title = { Text(stringResource(R.string.theme_batch_title, uris.size)) },
            text = { Text(stringResource(R.string.theme_batch_desc)) },
            confirmButton = { TextButton(onClick = { start(true) }) { Text(stringResource(R.string.theme_import_direct)) } },
            dismissButton = { TextButton(onClick = { start(false) }) { Text(stringResource(R.string.theme_import_auto)) } }
        )
    }
}

/**
 * 從其他 APP 分享進來的檔案：LINE 主題就走主題匯入流程；
 * 其他的當成聊天記錄匯入。onFinished：聊天記錄匯入完成回傳聊天室，其他情況回傳 null。
 */
@Composable
fun SharedFileHandler(shared: SharedImport, onFinished: (String?) -> Unit) {
    val context = LocalContext.current
    // null＝檢查中；"chat"＝當成聊天記錄；"theme"＝LINE 主題
    var mode by remember(shared) { mutableStateOf<String?>(null) }
    LaunchedEffect(shared) {
        val uri = shared.uri
        mode = when {
            uri != null && LineThemeStore.looksLikeTheme(context, uri) -> "theme"
            // 用「開啟」進來的只接受主題檔
            shared.themeOnly -> "notTheme"
            else -> "chat"
        }
    }
    when (mode) {
        "chat" -> LineImportFromShare(shared, onFinished)
        "theme" -> shared.uri?.let { uri -> ThemeImportFlow(uri) { onFinished(null) } }
        "notTheme" -> LaunchedEffect(shared) {
            showNotTheme(context)
            onFinished(null)
        }
    }
}
