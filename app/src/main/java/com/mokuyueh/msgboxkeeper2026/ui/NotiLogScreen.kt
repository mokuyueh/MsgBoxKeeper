package com.mokuyueh.msgboxkeeper2026.ui

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Notifications
import com.mokuyueh.msgboxkeeper2026.data.SwipeAction
import com.mokuyueh.msgboxkeeper2026.data.SwipeSettings
import com.mokuyueh.msgboxkeeper2026.data.SwipeSensitivity
import com.mokuyueh.msgboxkeeper2026.data.NotiSwipePrefs
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Checkbox
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.PushPin
import com.mokuyueh.msgboxkeeper2026.data.BackupManager
import com.mokuyueh.msgboxkeeper2026.ui.theme.LocalLineTheme
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import com.mokuyueh.msgboxkeeper2026.ui.theme.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.ui.unit.DpOffset
import androidx.compose.runtime.mutableStateListOf
import com.mokuyueh.msgboxkeeper2026.ui.theme.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.DelaySender
import com.mokuyueh.msgboxkeeper2026.NotificationLogger
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.AppSettings
import com.mokuyueh.msgboxkeeper2026.data.NotiLogEntity
import com.mokuyueh.msgboxkeeper2026.data.ScheduledMessage
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import com.mokuyueh.msgboxkeeper2026.ui.theme.DropdownMenu
import com.mokuyueh.msgboxkeeper2026.ui.theme.themeHeader
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** 保留天數可選的值 */
private val NOTI_LOG_DAYS = listOf(7, 14, 30, 90, 0)

/** 日期篩選：全部、今天、昨天、近 7 天、自訂範圍 */
private enum class DateFilter { ALL, TODAY, YESTERDAY, WEEK, CUSTOM }

/** APP 圖示（同一個 APP 只讀一次） */
private val appIconCache = HashMap<String, ImageBitmap?>()

internal fun appIcon(context: Context, pkg: String): ImageBitmap? = synchronized(appIconCache) {
    appIconCache.getOrPut(pkg) {
        runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(64, 64).asImageBitmap() }.getOrNull()
    }
}

private fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText("notification", text))
    Toast.makeText(context, context.getString(R.string.notilog_copied), Toast.LENGTH_SHORT).show()
}

private fun openApp(context: Context, pkg: String) {
    val intent = context.packageManager.getLaunchIntentForPackage(pkg)
    if (intent == null) {
        Toast.makeText(context, context.getString(R.string.notilog_open_failed), Toast.LENGTH_SHORT).show()
    } else {
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/** 日期分組的標題：今天／昨天／日期 */
@Composable
private fun dayLabel(time: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = time }
    fun same(a: Calendar, b: Calendar) =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        same(now, then) -> stringResource(R.string.home_today)
        same(yesterday, then) -> stringResource(R.string.home_yesterday)
        else -> formatDay(time)
    }
}

/** 當地日期（年×10000＋月×100＋日），用來分組與比較日期 */
private fun dayKey(time: Long, zone: TimeZone = TimeZone.getDefault()): Int {
    val c = Calendar.getInstance(zone).apply { timeInMillis = time }
    return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
}

/** 日期選擇器給的是世界標準時間（UTC）當天 0 點 */
private fun pickerDayKey(utcMillis: Long) = dayKey(utcMillis, TimeZone.getTimeZone("UTC"))

private fun dayKeyText(key: Int) = "%d/%02d/%02d".format(key / 10000, key / 100 % 100, key % 100)

/** 通知記錄的日期標頭：可點擊展開／摺疊，右側單日清除鈕（比照首頁） */
@Composable
private fun NotiDayHeader(label: String, expanded: Boolean, onToggle: () -> Unit, onClear: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onClear) {
            Icon(
                Icons.Filled.DeleteSweep,
                contentDescription = stringResource(R.string.notilog_clear_day),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun dayOffsetKey(days: Int): Int =
    dayKey(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -days) }.timeInMillis)

private fun matchesDate(time: Long, filter: DateFilter, from: Int, to: Int): Boolean {
    val k = dayKey(time)
    return when (filter) {
        DateFilter.ALL -> true
        DateFilter.TODAY -> k == dayOffsetKey(0)
        DateFilter.YESTERDAY -> k == dayOffsetKey(1)
        DateFilter.WEEK -> k >= dayOffsetKey(6)
        DateFilter.CUSTOM -> from == 0 || (k in from..to)
    }
}

/**
 * 「通知」分頁：像通知欄一樣列出所有 APP 的通知。
 * 搜尋列往下滑時收起；漏斗依日期篩選；APP 分類按鈕；點一下打開那則通知；右滑刪除、左滑選單。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotiLogScreen(
    onOpenDebug: (Long) -> Unit,
    onOpenApps: () -> Unit,
    /** K4：手機上「完整顯示」一則通知 */
    onOpenFull: (Long) -> Unit = {},
    /** X11 大螢幕兩欄：右欄正在顯示的通知 */
    selectedId: Long? = null,
    /** X11：兩欄模式時，點通知改成在右欄顯示（null＝手機版，維持原本的打開方式） */
    onSelect: ((Long) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AppDatabase.get(context).notiLogDao() }
    val repo = remember { SettingsRepository(context) }
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    // K7：還沒讀到資料時是 null（顯示載入圈圈）
    val loadedAll by remember { dao.observeAll() }.collectAsStateWithLifecycle(initialValue = null)
    val all = loadedAll ?: emptyList()
    var query by rememberSaveable { mutableStateOf("") }
    var appFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var dateFilter by rememberSaveable { mutableStateOf(DateFilter.ALL) }
    var customFrom by rememberSaveable { mutableIntStateOf(0) }
    var customTo by rememberSaveable { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmClearApp by remember { mutableStateOf<String?>(null) }
    var showDateSheet by remember { mutableStateOf(false) }
    var searchVisible by remember { mutableStateOf(true) }
    // F6：每個 APP 分類（含「全部」）各自記住捲動位置，互不影響
    val listStates = remember { mutableMapOf<String, LazyListState>() }
    val listState = listStates.getOrPut(appFilter ?: "") { LazyListState() }
    val snackbarHostState = remember { SnackbarHostState() }
    val pendingDelete = remember { mutableStateListOf<Long>() }
    // F7、F8：滑動動作與靈敏度
    val swipe by remember { NotiSwipePrefs.flow(context) }.collectAsStateWithLifecycle()
    var showSwipeSettings by remember { mutableStateOf(false) }
    // F9：跳轉至此 App 分類後要捲到的那則通知
    var jumpTarget by remember { mutableStateOf<NotiLogEntity?>(null) }

    val hidden = settings.notiLogHidden
    LaunchedEffect(hidden, appFilter) { if (appFilter != null && appFilter in hidden) appFilter = null }
    val visible = remember(all, hidden) { all.filter { it.pkg !in hidden } }
    // APP 分類按鈕：照最近收到通知的順序
    val apps = remember(visible) { visible.distinctBy { it.pkg }.map { it.pkg to it.appLabel } }
    val shown = remember(visible, query, appFilter, dateFilter, customFrom, customTo) {
        val q = query.trim()
        visible.filter { n ->
            (appFilter == null || n.pkg == appFilter) &&
                matchesDate(n.postTime, dateFilter, customFrom, customTo) &&
                (q.isEmpty() || n.title.contains(q, true) || n.text.contains(q, true) || n.appLabel.contains(q, true))
        }
    }
    val pendingSnapshot = pendingDelete.toHashSet()
    val groups = remember(shown, pendingSnapshot) {
        shown.filter { it.id !in pendingSnapshot }.groupBy { dayKey(it.postTime) }.toList()
    }
    // 依日分組：可展開／摺疊，預設今天展開、其餘摺疊
    val todayKey = dayKey(System.currentTimeMillis())
    // N22：每個 App 分類各自記住（key＝分類|日期），全部展開／收合只影響目前的分類
    val dayExpanded = remember { mutableStateMapOf<String, Boolean>() }
    fun isDayExpanded(day: Int) = dayExpanded["${appFilter.orEmpty()}|$day"] ?: (day == todayKey)
    fun setDayExpanded(day: Int, open: Boolean, app: String? = appFilter) { dayExpanded["${app.orEmpty()}|$day"] = open }
    var dayToClear by remember { mutableStateOf<Pair<Int, List<NotiLogEntity>>?>(null) }
    val scrolled by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex > 0 } }

    // 1.4.4 C2：浮動按鈕與「復原」提示在膠囊上方；膠囊收起時跟著往下移
    val navCapsule = LocalNavCapsule.current
    val floatSpace = navFloatSpace()
    RevealNavOn(appFilter, dateFilter, groups.isEmpty())

    // 往下滑收起搜尋列、往上滑再出現（像 LINE 的通知頁）
    val collapse = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -6f) searchVisible = false
                else if (available.y > 6f) searchVisible = true
                return Offset.Zero
            }
        }
    }

    /**
     * F10：單日清除、全部清除、清除此 App：先從畫面拿掉，下方提示條可「復原」；
     * 提示條消失後才真的刪除（跟滑動刪除一樣）
     */
    fun requestBatchDelete(items: List<NotiLogEntity>) {
        val fresh = items.filter { it.id !in pendingDelete }
        if (fresh.isEmpty()) return
        val ids = fresh.map { it.id }
        pendingDelete.addAll(ids)
        scope.launch {
            val res = snackbarHostState.showSnackbar(
                message = context.getString(R.string.notilog_cleared_n, fresh.size),
                actionLabel = context.getString(R.string.undo),
                duration = SnackbarDuration.Short
            )
            val idSet = ids.toHashSet()
            pendingDelete.removeAll { it in idSet }
            if (res != SnackbarResult.ActionPerformed) {
                fresh.forEach { NotificationLogger.delete(context, it) }
            }
        }
    }

    fun requestDelete(n: NotiLogEntity) {
        if (n.id in pendingDelete) return
        pendingDelete.add(n.id)
        scope.launch {
            val res = snackbarHostState.showSnackbar(
                message = context.getString(R.string.notilog_deleted_one),
                actionLabel = context.getString(R.string.undo),
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                pendingDelete.remove(n.id)
            } else {
                if (pendingDelete.remove(n.id)) NotificationLogger.delete(context, n)
            }
        }
    }

    // Y5：下拉大標題「通知記錄」，下方顯示「今天 N 則通知」
    val todayCount = remember(visible) { val t = dayKey(System.currentTimeMillis()); visible.count { dayKey(it.postTime) == t } }
    LargeTitleScaffold(
        title = stringResource(R.string.notilog_title),
        subtitle = stringResource(R.string.large_noti_sub, todayCount),
        topBar = { titleAlpha ->
            TopAppBar(
                colors = themedTopBarColors(),
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = { FadingTitle(stringResource(R.string.notilog_title), titleAlpha) },
                actions = {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_more))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            // N22：展開／收合目前分類與篩選範圍的每一天
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.notilog_expand_all)) },
                                enabled = groups.any { (day, _) -> !isDayExpanded(day) },
                                onClick = {
                                    menuOpen = false
                                    groups.forEach { (day, _) -> setDayExpanded(day, true) }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.notilog_collapse_all)) },
                                enabled = groups.any { (day, _) -> isDayExpanded(day) },
                                onClick = {
                                    menuOpen = false
                                    groups.forEach { (day, _) -> setDayExpanded(day, false) }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.notilog_manage_apps)) },
                                onClick = {
                                    menuOpen = false
                                    onOpenApps()
                                }
                            )
                            // F7：滑動動作設定
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.swipe_title)) },
                                onClick = {
                                    menuOpen = false
                                    showSwipeSettings = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.notilog_clear_all)) },
                                onClick = {
                                    menuOpen = false
                                    if (settings.confirmClearBatch) confirmClear = true
                                    else requestBatchDelete(all)
                                }
                            )
                        }
                    }
                }
            )
        }
    ) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState, Modifier.padding(bottom = navFloatSpace())) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.fillMaxSize().nestedScroll(collapse)) {
                AnimatedVisibility(
                    visible = searchVisible || query.isNotEmpty(),
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Row(
                        Modifier.padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DoubleTapSelect(Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                trailingIcon = if (query.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { query = "" }) {
                                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel))
                                        }
                                    }
                                } else null,
                                placeholder = { Text(stringResource(R.string.notilog_search_hint)) },
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        // 漏斗：日期篩選（篩選中變色）
                        val active = dateFilter != DateFilter.ALL
                        Surface(
                            shape = CircleShape,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(52.dp).clip(CircleShape).clickable { showDateSheet = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.FilterAlt, contentDescription = stringResource(R.string.notilog_filter_date))
                            }
                        }
                    }
                }
                // 分類按鈕：「全部」固定在左、後面的 APP 分類可左右滑動
                if (apps.isNotEmpty()) {
                    val pinnedSet = settings.notiLogPinned
                    val orderedApps = remember(apps, pinnedSet) { apps.sortedByDescending { it.first in pinnedSet } }
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(Modifier.width(16.dp))
                        FilterPill(stringResource(R.string.notilog_all), appFilter == null) { appFilter = null }
                        Box(
                            Modifier
                                .padding(horizontal = 8.dp)
                                .width(1.dp)
                                .height(22.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(end = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(orderedApps, key = { it.first }) { (pkg, label) ->
                                FilterPill(
                                    label,
                                    selected = appFilter == pkg,
                                    pinned = pkg in pinnedSet,
                                    onLongClick = {
                                        when {
                                            pkg in pinnedSet -> scope.launch { repo.setNotiLogPinned(pkg, false) }
                                            pinnedSet.size >= 5 -> Toast.makeText(context, context.getString(R.string.notilog_pin_limit, 5), Toast.LENGTH_SHORT).show()
                                            else -> scope.launch { repo.setNotiLogPinned(pkg, true) }
                                        }
                                    }
                                ) {
                                    if (appFilter != pkg) {
                                        appFilter = pkg
                                    } else {
                                        // 已在此分類：再按一次 → 展開／折疊這個 App 的所有日期（循環）
                                        val anyCollapsed = groups.any { (day, _) -> !isDayExpanded(day) }
                                        groups.forEach { (day, _) -> setDayExpanded(day, anyCollapsed) }
                                    }
                                }
                            }
                        }
                    }
                }
                if (dateFilter != DateFilter.ALL) {
                    Text(
                        stringResource(R.string.notilog_filtering, dateFilterLabel(dateFilter, customFrom, customTo)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 20.dp, bottom = 4.dp)
                    )
                }
                if (loadedAll == null) {
                    LoadingState()
                } else if (groups.isEmpty()) {
                    EmptyState(stringResource(if (all.isEmpty()) R.string.notilog_empty else R.string.notilog_no_match), withArt = true)
                } else {
                    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 88.dp + navSpace())) {
                        groups.forEach { (day, list) ->
                            val isExpanded = isDayExpanded(day)
                            item(key = "day_$day") {
                                NotiDayHeader(
                                    label = stringResource(R.string.notilog_day_count, dayLabel(list.first().postTime), list.size),
                                    expanded = isExpanded,
                                    onToggle = { setDayExpanded(day, !isExpanded) },
                                    onClear = {
                                        if (settings.confirmClearDay) dayToClear = day to list
                                        else requestBatchDelete(list)
                                    }
                                )
                            }
                            if (isExpanded) items(list, key = { it.id }) { n ->
                                NotiCard(
                                    n,
                                    query = query,
                                    modifier = Modifier.animateItem(placementSpec = tween(150)),
                                    showDebug = settings.showDebug,
                                    selected = n.id == selectedId,
                                    onOpen = {
                                        if (onSelect != null) onSelect(n.id)
                                        else if (!NotificationLogger.openNotification(n.sbnKey)) openApp(context, n.pkg)
                                    },
                                    onCopy = { copyText(context, listOf(n.title, n.text).filter { it.isNotEmpty() }.joinToString("\n")) },
                                    onShare = {
                                        val send = Intent(Intent.ACTION_SEND)
                                            .setType("text/plain")
                                            .putExtra(Intent.EXTRA_TEXT, listOf(n.title, n.text).filter { it.isNotEmpty() }.joinToString("\n"))
                                        context.startActivity(Intent.createChooser(send, null))
                                    },
                                    onDebug = { onOpenDebug(n.id) },
                                    onOpenApp = { openApp(context, n.pkg) },
                                    onDelete = { requestDelete(n) },
                                    swipe = swipe,
                                    // K4：完整顯示（大螢幕在右欄、手機開一整頁）
                                    onShowFull = { if (onSelect != null) onSelect(n.id) else onOpenFull(n.id) },
                                    onJumpApp = if (appFilter == null) ({
                                        // F9：切到這個 App 的分類，展開那一天並捲到這則
                                        setDayExpanded(dayKey(n.postTime), true, n.pkg)
                                        appFilter = n.pkg
                                        jumpTarget = n
                                    }) else null,
                                    onExclude = {
                                        scope.launch {
                                            repo.setNotiLogExcluded(n.pkg, true)
                                            Toast.makeText(
                                                context, context.getString(R.string.notilog_excluded_toast, n.appLabel), Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            // 左下角：回到最新的通知
            if (scrolled) {
                Surface(
                    shape = CircleShape,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = floatSpace)
                        .padding(16.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            scope.launch { listState.animateScrollToItem(0) }
                            searchVisible = true
                            navCapsule?.reveal()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = stringResource(R.string.notilog_to_top), tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
            // 右下角：清除這個 APP 的全部通知（選了 APP 分類時才出現）
            val pkg = appFilter
            if (pkg != null && shown.isNotEmpty() && pendingDelete.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = floatSpace)
                        .padding(16.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable {
                            if (settings.confirmClearBatch) confirmClearApp = pkg
                            else requestBatchDelete(shown)
                        }
                ) {
                    Text(
                        stringResource(R.string.notilog_clear_app),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 13.dp)
                    )
                }
            }
        }
    }
    }

    // F9：切到 App 分類後，捲到剛剛那則通知
    LaunchedEffect(jumpTarget, groups) {
        val t = jumpTarget ?: return@LaunchedEffect
        if (appFilter != t.pkg) return@LaunchedEffect
        var index = 0
        for ((day, list) in groups) {
            val isExpanded = isDayExpanded(day)
            val pos = list.indexOfFirst { it.id == t.id }
            if (pos >= 0) {
                listState.scrollToItem(index + 1 + pos)
                break
            }
            index += 1 + if (isExpanded) list.size else 0
        }
        jumpTarget = null
    }

    run {
        SwipeSettingsPages(showSwipeSettings, swipe, showDebug = settings.showDebug, onChange = { NotiSwipePrefs.update(context, it) }) {
            showSwipeSettings = false
        }
    }

    if (showDateSheet) {
        DateFilterSheet(
            current = dateFilter,
            from = customFrom,
            to = customTo,
            onApply = { f, a, b ->
                dateFilter = f
                customFrom = a
                customTo = b
                showDateSheet = false
            },
            onDismiss = { showDateSheet = false }
        )
    }

    if (confirmClear) {
        ClearConfirmDialog(
            title = stringResource(R.string.notilog_clear_all),
            message = stringResource(R.string.notilog_clear_confirm),
            onConfirm = { dontAsk ->
                confirmClear = false
                scope.launch {
                    if (dontAsk) repo.setConfirmClearBatch(false)
                    requestBatchDelete(all)
                }
            },
            onDismiss = { confirmClear = false }
        )
    }
    confirmClearApp?.let { pkg ->
        ClearConfirmDialog(
            title = stringResource(R.string.notilog_clear_app),
            message = stringResource(R.string.notilog_clear_app_msg, NotificationLogger.appLabel(context, pkg)),
            onConfirm = { dontAsk ->
                confirmClearApp = null
                scope.launch {
                    if (dontAsk) repo.setConfirmClearBatch(false)
                    requestBatchDelete(visible.filter { it.pkg == pkg })
                }
            },
            onDismiss = { confirmClearApp = null }
        )
    }

    dayToClear?.let { (_, list) ->
        ClearConfirmDialog(
            title = stringResource(R.string.notilog_clear_day),
            message = stringResource(R.string.notilog_clear_day_msg, dayLabel(list.first().postTime), list.size),
            onConfirm = { dontAsk ->
                dayToClear = null
                scope.launch {
                    if (dontAsk) repo.setConfirmClearDay(false)
                    requestBatchDelete(list)
                }
            },
            onDismiss = { dayToClear = null }
        )
    }
}

@Composable
private fun dateFilterLabel(f: DateFilter, from: Int, to: Int): String = when (f) {
    DateFilter.ALL -> stringResource(R.string.notilog_all)
    DateFilter.TODAY -> stringResource(R.string.home_today)
    DateFilter.YESTERDAY -> stringResource(R.string.home_yesterday)
    DateFilter.WEEK -> stringResource(R.string.notilog_last7)
    DateFilter.CUSTOM -> if (from == 0) stringResource(R.string.notilog_custom_range) else dayKeyText(from) + " – " + dayKeyText(to)
}

/** 日期篩選：從下方拉出的選單 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateFilterSheet(
    current: DateFilter,
    from: Int,
    to: Int,
    onApply: (DateFilter, Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var pick by remember { mutableStateOf(current) }
    var a by remember { mutableIntStateOf(from) }
    var b by remember { mutableIntStateOf(to) }
    var showPicker by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.notilog_filter_date),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )
            DateFilter.entries.forEach { f ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            pick = f
                            if (f == DateFilter.CUSTOM) showPicker = true
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = pick == f, onClick = null, modifier = Modifier.padding(12.dp))
                    Text(dateFilterLabel(f, 0, 0), style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (pick == DateFilter.CUSTOM) {
                OutlinedButton(
                    onClick = { showPicker = true },
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp).fillMaxWidth()
                ) {
                    Text(if (a == 0) stringResource(R.string.notilog_pick_range) else dayKeyText(a) + " – " + dayKeyText(b))
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
            ) {
                TextButton(onClick = { onApply(DateFilter.ALL, 0, 0) }) { Text(stringResource(R.string.notilog_clear_filter)) }
                Button(
                    enabled = pick != DateFilter.CUSTOM || a != 0,
                    onClick = { onApply(pick, a, b) }
                ) { Text(stringResource(R.string.notilog_apply)) }
            }
        }
    }
    if (showPicker) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedStartDateMillis != null,
                    onClick = {
                        val s = state.selectedStartDateMillis
                        if (s != null) {
                            a = pickerDayKey(s)
                            b = pickerDayKey(state.selectedEndDateMillis ?: s)
                        }
                        showPicker = false
                    }
                ) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.cancel)) } }
        ) {
            DateRangePicker(state = state, modifier = Modifier.weight(1f))
        }
    }
}

/** 分類按鈕：選到的是深色；長按可釘選，釘選的名稱前面加圖釘 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilterPill(label: String, selected: Boolean, pinned: Boolean = false, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.inverseSurface else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.inverseOnSurface else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(shape)
            .then(if (selected) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            if (pinned) {
                Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/**
 * 一則通知：像通知欄的卡片——APP 圖示與名稱、時間、粗體標題、內容，右邊是頭貼與展開按鈕。
 * 點一下打開這則通知；往右滑刪除；往左滑或長按跳出選單。
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun NotiCard(
    n: NotiLogEntity,
    query: String,
    modifier: Modifier = Modifier,
    showDebug: Boolean,
    selected: Boolean = false,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDebug: () -> Unit,
    onOpenApp: () -> Unit,
    onDelete: () -> Unit,
    onExclude: () -> Unit,
    /** F7、F8：左右滑動的動作與靈敏度 */
    swipe: SwipeSettings = SwipeSettings(),
    /** F9：跳轉至此 App 分類（已在該分類時是 null，不顯示） */
    onJumpApp: (() -> Unit)? = null,
    onShowFull: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    // 「偵錯訊息」只在開發者選項開啟時有效，否則改回預設；「跳轉」在已經是該分類時不做事
    fun effective(a: SwipeAction, def: SwipeAction) = when {
        a == SwipeAction.DEBUG && !showDebug -> def
        a == SwipeAction.JUMP_APP && onJumpApp == null -> SwipeAction.NONE
        a == SwipeAction.SHOW_FULL && onShowFull == null -> SwipeAction.NONE
        else -> a
    }
    val rightAction = effective(swipe.right, SwipeAction.DELETE)
    val leftAction = effective(swipe.left, SwipeAction.MENU)
    fun doSwipe(a: SwipeAction) {
        when (a) {
            SwipeAction.DELETE -> onDelete()
            SwipeAction.MENU -> menu = true
            SwipeAction.SHOW_FULL -> onShowFull?.invoke()
            SwipeAction.OPEN_NOTI -> onOpen()
            SwipeAction.OPEN_APP -> onOpenApp()
            SwipeAction.COPY -> onCopy()
            SwipeAction.SHARE -> onShare()
            SwipeAction.EXCLUDE -> onExclude()
            SwipeAction.JUMP_APP -> onJumpApp?.invoke()
            SwipeAction.DEBUG -> onDebug()
            SwipeAction.NONE -> Unit
        }
    }
    var expanded by remember { mutableStateOf(false) }
    var canExpand by remember { mutableStateOf(false) }
    val icon = remember(n.pkg) { appIcon(context, n.pkg) }
    val large by produceState<ImageBitmap?>(null, n.iconFile) {
        value = n.iconFile?.let { name ->
            withContext(Dispatchers.IO) {
                runCatching {
                    BitmapFactory.decodeFile(File(NotificationLogger.iconDir(context), name).path)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    // 大圖只在展開時才解碼，收合時釋放，避免列表一次載入多張大圖
    val bigPic by produceState<ImageBitmap?>(null, n.bigPictureFile, expanded) {
        value = if (expanded) n.bigPictureFile?.let { name ->
            withContext(Dispatchers.IO) {
                runCatching {
                    BitmapFactory.decodeFile(File(NotificationLogger.iconDir(context), name).path)?.asImageBitmap()
                }.getOrNull()
            }
        } else null
    }
    val shape = RoundedCornerShape(20.dp)
    val scope = rememberCoroutineScope()
    // 自訂左右滑動：滑出與回彈速度完全由這裡的時間（毫秒）控制
    val offsetX = remember { Animatable(0f) }
    var cardW by remember { mutableIntStateOf(1) }
    val rightLook = swipeLook(rightAction)
    val leftLook = swipeLook(leftAction)
    Box(modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
        // 底層：右滑露出紅底垃圾桶，左滑露出選單圖示（跟著位移淡入）
        Box(
            Modifier
                .matchParentSize()
                .clip(shape)
                .drawBehind {
                    val v = offsetX.value
                    if (v > 0f) drawRect(rightLook.bg) else if (v < 0f) drawRect(leftLook.bg)
                }
        ) {
            rightLook.icon?.let {
                Icon(
                    it, contentDescription = null,
                    tint = rightLook.fg,
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 22.dp)
                        .graphicsLayer { alpha = if (offsetX.value > 0f) 1f else 0f }
                )
            }
            leftLook.icon?.let {
                Icon(
                    it, contentDescription = null,
                    tint = leftLook.fg,
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 22.dp)
                        .graphicsLayer { alpha = if (offsetX.value < 0f) 1f else 0f }
                )
            }
        }
            Surface(
                shape = shape,
                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { cardW = it.width.coerceAtLeast(1) }
                    .offset { IntOffset(offsetX.value.toInt(), 0) }
                    .clip(shape)
                    .pointerInput(rightAction, leftAction, swipe.sensitivity) {
                        val tracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                        val flickPx = 700.dp.toPx()
                        detectHorizontalDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onDragEnd = {
                                val w = cardW.toFloat()
                                // F8：要滑多遠才執行（慢＝原本的距離）
                                val need = w * swipe.sensitivity.fraction
                                // F13：中、快時，快速甩一下（且方向一致、至少滑了一點）也算數
                                val vx = runCatching { tracker.calculateVelocity().x }.getOrDefault(0f)
                                val flicked = swipe.sensitivity.flick && kotlin.math.abs(vx) > flickPx &&
                                    kotlin.math.abs(offsetX.value) > 12.dp.toPx() && (vx > 0) == (offsetX.value > 0)
                                val action = when {
                                    offsetX.value > need || (flicked && offsetX.value > 0) -> rightAction
                                    offsetX.value < -need || (flicked && offsetX.value < 0) -> leftAction
                                    else -> SwipeAction.NONE
                                }
                                when {
                                    // 刪除：卡片滑出去再刪
                                    action == SwipeAction.DELETE && offsetX.value > 0f ->
                                        scope.launch { offsetX.animateTo(w, tween(140)); onDelete() }
                                    action == SwipeAction.DELETE ->
                                        scope.launch { offsetX.animateTo(-w, tween(140)); onDelete() }
                                    else -> {
                                        scope.launch { offsetX.animateTo(0f, tween(130)) }
                                        doSwipe(action)
                                    }
                                }
                            },
                            onDragCancel = { scope.launch { offsetX.animateTo(0f, tween(130)) } }
                        ) { change, dragAmount ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val target = (offsetX.value + dragAmount).coerceIn(-cardW.toFloat(), cardW.toFloat())
                            scope.launch { offsetX.snapTo(target) }
                        }
                    }
                    .combinedClickable(onClick = onOpen, onLongClick = { menu = true })
            ) {
                Column(Modifier.animateContentSize()) {
                val showBigPic = expanded && bigPic != null
                Row(Modifier.padding(start = 14.dp, top = 14.dp, bottom = if (showBigPic) 8.dp else 14.dp, end = 8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (icon != null) {
                                Image(icon, contentDescription = null, modifier = Modifier.size(18.dp).clip(CircleShape))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                n.appLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text(
                                " · " + formatClock(n.postTime),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (n.title.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                highlightQuery(n.title, query),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = if (expanded) Int.MAX_VALUE else 1,
                                overflow = TextOverflow.Ellipsis,
                                onTextLayout = { if (!expanded && it.hasVisualOverflow) canExpand = true }
                            )
                        }
                        if (n.text.isNotEmpty()) {
                            Text(
                                highlightQuery(n.text, query),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (expanded) Int.MAX_VALUE else 2,
                                overflow = TextOverflow.Ellipsis,
                                onTextLayout = { if (!expanded && it.hasVisualOverflow) canExpand = true }
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        large?.let {
                            Image(
                                it,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.padding(start = 8.dp).size(44.dp).clip(CircleShape)
                            )
                        }
                        // 倒三角：內容被截斷或有大圖（可展開）時才顯示
                        if (canExpand || n.bigPictureFile != null) {
                            IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = stringResource(if (expanded) R.string.notilog_collapse else R.string.notilog_expand),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (showBigPic) {
                    // F17：依畫面大小縮放、整張都看得到（橫放或大螢幕也不會被撐到超出畫面）；點一下放大看
                    var zoom by remember { mutableStateOf(false) }
                    val screenH = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp /
                        com.mokuyueh.msgboxkeeper2026.ui.theme.LocalTextSpec.current.zoom
                    Image(
                        bigPic!!,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = screenH * 0.6f)
                            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { zoom = true }
                    )
                    val f = n.bigPictureFile?.let { File(NotificationLogger.iconDir(context), it) }
                    if (zoom && f != null) NotiPictureViewer(f) { zoom = false }
                }
                }
            }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, offset = DpOffset(x = 160.dp, y = (-12).dp)) {
            buildList {
                onShowFull?.let { add(R.string.notilog_menu_full to it) }
                // F9：跳轉至此 App 分類（已在該分類時不顯示）
                onJumpApp?.let { add(R.string.notilog_menu_jump_app to it) }
                add(R.string.notilog_menu_copy to onCopy)
                add(R.string.notilog_menu_share to onShare)
                if (showDebug) add(R.string.notilog_menu_debug to onDebug)
                add(R.string.notilog_menu_open_app to onOpenApp)
                add(R.string.notilog_menu_app_settings to ({ openAppSettings(context, n.pkg) }))
                add(R.string.notilog_menu_exclude to onExclude)
            }.forEach { (label, action) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        menu = false
                        action()
                    }
                )
            }
        }
    }
}

/**
 * X11：大螢幕兩欄時，右欄顯示一則通知的完整內容，原本長按選單的功能改成按鈕；
 * 偵錯資訊只在開發者選項開啟「顯示偵錯資訊」時出現。
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun NotiLogDetailPane(id: Long, onClose: () -> Unit, onOpenDebug: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { SettingsRepository(context) }
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val item by produceState<NotiLogEntity?>(null, id) {
        value = AppDatabase.get(context).notiLogDao().getById(id)
    }
    val n = item
    // N3：這裡的圖示比較大，另外讀一張解析度夠的
    val icon = remember(n?.pkg) {
        n?.let { runCatching { context.packageManager.getApplicationIcon(it.pkg).toBitmap(192, 192).asImageBitmap() }.getOrNull() }
    }
    val bigPic by produceState<ImageBitmap?>(null, n?.bigPictureFile) {
        value = n?.bigPictureFile?.let { name ->
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(File(NotificationLogger.iconDir(context), name).path)?.asImageBitmap() }.getOrNull()
            }
        }
    }
    var zoomPic by remember(id) { mutableStateOf(false) }
    val large by produceState<ImageBitmap?>(null, n?.iconFile) {
        value = n?.iconFile?.let { name ->
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(File(NotificationLogger.iconDir(context), name).path)?.asImageBitmap() }.getOrNull()
            }
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                colors = themedTopBarColors(),
                modifier = Modifier.themeHeader(),
                title = { Text(n?.appLabel.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        if (n == null) {
            Box(Modifier.fillMaxSize().padding(padding))
            return@Scaffold
        }
        // F16：閱讀卡片：內容最寬約 640dp、左右置中、從上往下排，不再被拉成一長條
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
        val paneHeight = maxHeight
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                // N4：內容短時至少撐滿一個畫面，按鈕貼在最下面；內容長時照常接在內容後面一起捲動
                .heightIn(min = paneHeight)
                .navigationBarsPadding()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
        androidx.compose.material3.Card(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Image(icon, contentDescription = null, modifier = Modifier.size(56.dp).clip(CircleShape))
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(n.appLabel, style = MaterialTheme.typography.titleMedium)
                Text(
                    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT, displayLocale()).format(Date(n.postTime)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                }
                large?.let {
                    Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp).clip(CircleShape))
                }
            }
            DoubleTapSelect {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (n.title.isNotEmpty()) Text(n.title, style = MaterialTheme.typography.titleLarge)
                        if (n.text.isNotEmpty()) Text(n.text, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            // F17：圖片依可用的寬高縮放，整張都看得到；點一下放大看
            bigPic?.let {
                Image(
                    it, contentDescription = null, contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = paneHeight * 0.6f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { zoomPic = true }
                )
            }
        }
        }
            Spacer(Modifier.height(16.dp))
            // 原本長按選單的功能
            FlowRow(
                Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(onClick = { if (!NotificationLogger.openNotification(n.sbnKey)) openApp(context, n.pkg) }) {
                    Text(stringResource(R.string.notilog_open_noti))
                }
                OutlinedButton(onClick = { copyText(context, listOf(n.title, n.text).filter { it.isNotEmpty() }.joinToString("\n")) }) {
                    Text(stringResource(R.string.notilog_menu_copy))
                }
                OutlinedButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, listOf(n.title, n.text).filter { it.isNotEmpty() }.joinToString("\n"))
                    context.startActivity(Intent.createChooser(send, null))
                }) { Text(stringResource(R.string.notilog_menu_share)) }
                OutlinedButton(onClick = { openApp(context, n.pkg) }) { Text(stringResource(R.string.notilog_menu_open_app)) }
                OutlinedButton(onClick = { openAppSettings(context, n.pkg) }) { Text(stringResource(R.string.notilog_menu_app_settings)) }
                OutlinedButton(onClick = {
                    scope.launch {
                        repo.setNotiLogExcluded(n.pkg, true)
                        Toast.makeText(context, context.getString(R.string.notilog_excluded_toast, n.appLabel), Toast.LENGTH_LONG).show()
                    }
                }) { Text(stringResource(R.string.notilog_menu_exclude)) }
                OutlinedButton(onClick = {
                    scope.launch {
                        NotificationLogger.delete(context, n)
                        Toast.makeText(context, context.getString(R.string.notilog_deleted_one), Toast.LENGTH_SHORT).show()
                        onClose()
                    }
                }) { Text(stringResource(R.string.notilog_menu_delete)) }
                if (settings.showDebug) {
                    OutlinedButton(onClick = { onOpenDebug(n.id) }) { Text(stringResource(R.string.notilog_menu_debug)) }
                }
            }
        }
        }
    }
    val picFile = n?.bigPictureFile?.let { File(NotificationLogger.iconDir(context), it) }
    if (zoomPic && picFile != null) NotiPictureViewer(picFile) { zoomPic = false }
}

/** F17：通知大圖放大看（兩指或點兩下縮放，點一下關閉） */
@Composable
internal fun NotiPictureViewer(file: File, onDismiss: () -> Unit) {
    com.mokuyueh.msgboxkeeper2026.ui.theme.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            ZoomableImage(
                uri = android.net.Uri.fromFile(file),
                kind = com.mokuyueh.msgboxkeeper2026.data.Attachment.Kind.IMAGE,
                isCurrent = true,
                onTap = onDismiss,
                onZoomChange = {}
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)
            ) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = Color.White)
            }
        }
    }
}

/** 滑動時底下露出的顏色與圖示 */
internal data class SwipeLook(val bg: Color, val fg: Color, val icon: androidx.compose.ui.graphics.vector.ImageVector?)

@Composable
internal fun swipeLook(a: SwipeAction): SwipeLook {
    val c = MaterialTheme.colorScheme
    return when (a) {
        SwipeAction.DELETE -> SwipeLook(c.error, c.onError, Icons.Filled.Delete)
        SwipeAction.MENU -> SwipeLook(c.secondaryContainer, c.onSecondaryContainer, Icons.Filled.MoreHoriz)
        SwipeAction.SHOW_FULL -> SwipeLook(c.primaryContainer, c.onPrimaryContainer, Icons.Filled.Fullscreen)
        SwipeAction.OPEN_NOTI -> SwipeLook(c.primary, c.onPrimary, Icons.Filled.Notifications)
        SwipeAction.OPEN_APP -> SwipeLook(c.primary, c.onPrimary, Icons.AutoMirrored.Filled.OpenInNew)
        SwipeAction.COPY -> SwipeLook(c.tertiaryContainer, c.onTertiaryContainer, Icons.Filled.ContentCopy)
        SwipeAction.SHARE -> SwipeLook(c.tertiaryContainer, c.onTertiaryContainer, Icons.Filled.Share)
        SwipeAction.EXCLUDE -> SwipeLook(c.errorContainer, c.onErrorContainer, Icons.Filled.Block)
        SwipeAction.JUMP_APP -> SwipeLook(c.secondaryContainer, c.onSecondaryContainer, Icons.Filled.FilterList)
        SwipeAction.DEBUG -> SwipeLook(c.surfaceVariant, c.onSurfaceVariant, Icons.Filled.BugReport)
        SwipeAction.NONE -> SwipeLook(c.surfaceVariant, c.onSurfaceVariant, null)
    }
}

/** 開啟系統「應用程式資訊」設定頁 */
private fun openAppSettings(context: android.content.Context, pkg: String) {
    val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(i) }
}

/** 搜尋關鍵字黃底標記 */
private fun highlightQuery(text: String, q: String): AnnotatedString {
    val query = q.trim()
    if (query.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        val lower = text.lowercase()
        val lq = query.lowercase()
        var i = 0
        while (i <= text.length) {
            val idx = lower.indexOf(lq, i)
            if (idx < 0) { append(text.substring(i)); break }
            append(text.substring(i, idx))
            withStyle(SpanStyle(background = Color(0xFFFFE082), color = Color(0xFF000000))) {
                append(text.substring(idx, idx + query.length))
            }
            i = idx + query.length
        }
    }
}

/** 清除確認對話框：附「不再顯示」勾選框（之後可在通知記錄設定重新開啟） */
@Composable
private fun ClearConfirmDialog(title: String, message: String, onConfirm: (Boolean) -> Unit, onDismiss: () -> Unit) {
    var dontAsk by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(message)
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { dontAsk = !dontAsk },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = dontAsk, onCheckedChange = { dontAsk = it })
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.notilog_dont_ask_again))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(dontAsk) }) {
                Text(stringResource(R.string.confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

/** 通知記錄 → ⋮ → 管理 APP：每個 APP 可分別設定「顯示」與「收錄」 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotiLogAppsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { SettingsRepository(context) }
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val apps by remember { AppDatabase.get(context).notiLogDao().observeApps() }.collectAsStateWithLifecycle(initialValue = emptyList())
    // 不收錄但已經沒有記錄的 APP 也列出來，方便恢復
    val extra = remember(apps, settings.notiLogExcluded) {
        val have = apps.map { it.pkg }.toSet()
        settings.notiLogExcluded.filter { it !in have }.map { com.mokuyueh.msgboxkeeper2026.data.NotiLogApp(it, NotificationLogger.appLabel(context, it), 0, 0) }
    }
    var editMode by remember { mutableStateOf(false) }
    var sortByName by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var appToRemove by remember { mutableStateOf<com.mokuyueh.msgboxkeeper2026.data.NotiLogApp?>(null) }
    val list = remember(apps, extra, sortByName) {
        val combined = apps + extra
        if (sortByName) combined.sortedBy { it.appLabel.lowercase() } else combined.sortedByDescending { it.lastTime }
    }
    LargeTitleScaffold(
        title = stringResource(R.string.notilog_manage_apps),
        topBar = { titleAlpha ->
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = themedTopBarColors(),
                title = { FadingTitle(stringResource(R.string.notilog_manage_apps), titleAlpha) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                },
                actions = {
                    IconButton(onClick = { editMode = !editMode }) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.notilog_apps_edit),
                            tint = if (editMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(Icons.Filled.SwapVert, contentDescription = stringResource(R.string.notilog_apps_sort))
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.notilog_sort_time)) },
                                onClick = { sortByName = false; sortMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.notilog_sort_name)) },
                                onClick = { sortByName = true; sortMenu = false }
                            )
                        }
                    }
                }
            )
        }
    ) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).navigationBarsPadding(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                Text(
                    stringResource(R.string.notilog_manage_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp)
                )
                Row(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 6.dp)) {
                    Text("APP", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.notilog_col_show), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(64.dp))
                    Text(stringResource(R.string.notilog_col_log), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(56.dp))
                }
            }
            itemsIndexed(list, key = { _, it -> it.pkg }) { i, a ->
                val show = a.pkg !in settings.notiLogHidden
                val log = a.pkg !in settings.notiLogExcluded
                Row(
                    Modifier.blockItem(i, list.size).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val icon = remember(a.pkg) { appIcon(context, a.pkg) }
                    if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(36.dp).clip(CircleShape))
                    else Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.appLabel, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val status = buildList {
                            add(stringResource(R.string.notilog_count, a.count))
                            if (!show) add(stringResource(R.string.notilog_status_hidden))
                            if (!log) add(stringResource(R.string.notilog_status_not_logged))
                        }.joinToString(" · ")
                        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (editMode) {
                        IconButton(onClick = { appToRemove = a }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.notilog_apps_remove), tint = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        Switch(checked = show, onCheckedChange = { scope.launch { repo.setNotiLogHidden(a.pkg, !it) } })
                        Spacer(Modifier.width(10.dp))
                        Switch(checked = log, onCheckedChange = { scope.launch { repo.setNotiLogExcluded(a.pkg, !it) } })
                    }
                }
            }
        }
    }
    }

    appToRemove?.let { a ->
        ConfirmDialog(
            title = stringResource(R.string.notilog_apps_remove_title),
            text = stringResource(R.string.notilog_apps_remove_msg, a.appLabel, a.count),
            destructive = true,
            onConfirm = {
                appToRemove = null
                scope.launch {
                    NotificationLogger.clearApp(context, a.pkg)
                    repo.setNotiLogExcluded(a.pkg, false)
                    repo.setNotiLogHidden(a.pkg, false)
                }
            },
            onDismiss = { appToRemove = null }
        )
    }
}

/** 偵錯資訊：這則通知的完整原始資料，可複製或存成文字檔 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotiLogDebugScreen(id: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val item by produceState<NotiLogEntity?>(null, id) {
        value = AppDatabase.get(context).notiLogDao().getById(id)
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val text = item?.dump ?: return@rememberLauncherForActivityResult
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } != null
                }.getOrDefault(false)
            }
            Toast.makeText(
                context, context.getString(if (ok) R.string.notilog_exported else R.string.notilog_export_failed), Toast.LENGTH_SHORT
            ).show()
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                colors = themedTopBarColors(),
                modifier = Modifier.themeHeader(),
                title = { Text(stringResource(R.string.notilog_menu_debug)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                ) {
                    OutlinedButton(
                        enabled = item != null,
                        onClick = { item?.let { copyText(context, it.dump) } }
                    ) { Text(stringResource(R.string.notilog_copy_all)) }
                    Button(
                        enabled = item != null,
                        onClick = {
                            item?.let { n ->
                                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(n.postTime))
                                export.launch("notification-${n.pkg}-$stamp.txt")
                            }
                        },
                        colors = ButtonDefaults.buttonColors()
                    ) { Text(stringResource(R.string.notilog_export)) }
                }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        val n = item
        if (n == null) {
            Box(Modifier.fillMaxSize().padding(padding))
        } else {
            DoubleTapSelect {
                SelectionContainer(Modifier.fillMaxSize().padding(padding)) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        Text(n.dump, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
    }
}



/** 設定 → 通知記錄 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotiLogSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { SettingsRepository(context) }
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    var dialog by remember { mutableIntStateOf(0) } // 1 天數、2 不收錄
    LargeTitleScaffold(
        title = stringResource(R.string.notilog_title),
        topBar = { titleAlpha ->
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = themedTopBarColors(),
                title = { FadingTitle(stringResource(R.string.notilog_title), titleAlpha) },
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
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            BlockGroup {
                BlockItem(
                    modifier = Modifier.settingHighlight("notilog").clickable { scope.launch { repo.setNotiLogEnabled(!settings.notiLogEnabled) } },
                    headlineContent = { Text(stringResource(R.string.notilog_enable)) },
                    supportingContent = { Text(stringResource(R.string.notilog_enable_desc)) },
                    trailingContent = {
                        Switch(
                            checked = settings.notiLogEnabled,
                            onCheckedChange = { checked -> scope.launch { repo.setNotiLogEnabled(checked) } }
                        )
                    }
                )
            }
            BlockGroup {
                BlockItem(
                    modifier = Modifier.clickable { dialog = 1 },
                    headlineContent = { Text(stringResource(R.string.notilog_days)) },
                    supportingContent = { Text(if (settings.notiLogDays <= 0) stringResource(R.string.notilog_days_never) else stringResource(R.string.notilog_days_value, settings.notiLogDays)) },
                    trailingContent = { BlockArrow() }
                )
                BlockItem(
                    modifier = Modifier.clickable { scope.launch { repo.setNotiLogOngoing(!settings.notiLogOngoing) } },
                    headlineContent = { Text(stringResource(R.string.notilog_ongoing)) },
                    supportingContent = { Text(stringResource(R.string.notilog_ongoing_desc)) },
                    trailingContent = {
                        Switch(
                            checked = settings.notiLogOngoing,
                            onCheckedChange = { checked -> scope.launch { repo.setNotiLogOngoing(checked) } }
                        )
                    }
                )
                BlockItem(
                    modifier = Modifier.clickable { dialog = 2 },
                    headlineContent = { Text(stringResource(R.string.notilog_excluded)) },
                    supportingContent = { Text(stringResource(R.string.notilog_excluded_count, settings.notiLogExcluded.size)) },
                    trailingContent = { BlockArrow() }
                )
            }
            BlockGroup {
                BlockItem(
                    modifier = Modifier.clickable { scope.launch { repo.setConfirmClearDay(!settings.confirmClearDay) } },
                    headlineContent = { Text(stringResource(R.string.notilog_confirm_day)) },
                    supportingContent = { Text(stringResource(R.string.notilog_confirm_day_desc)) },
                    trailingContent = {
                        Switch(checked = settings.confirmClearDay, onCheckedChange = { c -> scope.launch { repo.setConfirmClearDay(c) } })
                    }
                )
                BlockItem(
                    modifier = Modifier.clickable { scope.launch { repo.setConfirmClearBatch(!settings.confirmClearBatch) } },
                    headlineContent = { Text(stringResource(R.string.notilog_confirm_batch)) },
                    supportingContent = { Text(stringResource(R.string.notilog_confirm_batch_desc)) },
                    trailingContent = {
                        Switch(checked = settings.confirmClearBatch, onCheckedChange = { c -> scope.launch { repo.setConfirmClearBatch(c) } })
                    }
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
    }

    // F14：保存天數、不記錄的 APP 改成整頁顯示
    SubPage(dialog == 1, stringResource(R.string.notilog_days), { dialog = 0 }) {
        OptionRows(
            NOTI_LOG_DAYS.map { d -> if (d <= 0) stringResource(R.string.notilog_days_never) else stringResource(R.string.notilog_days_value, d) },
            NOTI_LOG_DAYS.indexOf(settings.notiLogDays)
        ) { i ->
            val d = NOTI_LOG_DAYS[i]
            scope.launch {
                repo.setNotiLogDays(d)
                NotificationLogger.cleanup(context, d, force = true)
            }
        }
    }
    SubPage(dialog == 2, stringResource(R.string.notilog_excluded), { dialog = 0 }) {
        val list = settings.notiLogExcluded.map { it to NotificationLogger.appLabel(context, it) }.sortedBy { it.second }
        if (list.isEmpty()) {
            PageHint(stringResource(R.string.notilog_excluded_none))
        } else {
            PageHint(stringResource(R.string.notilog_excluded_hint))
            BlockGroup {
                list.forEach { (pkg, label) ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val icon = remember(pkg) { appIcon(context, pkg) }
                        if (icon != null) {
                            Image(icon, contentDescription = null, modifier = Modifier.size(32.dp))
                            Spacer(Modifier.width(14.dp))
                        }
                        Text(label, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { scope.launch { repo.setNotiLogExcluded(pkg, false) } }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.notilog_excluded_remove))
                        }
                    }
                }
            }
        }
    }
}

/** 設定 → 開發者選項：偵錯資訊、定時發送測試記錄、Reel 網頁預覽圖、Shizuku 測試、關閉開發者模式 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DevOptionsScreen(onBack: () -> Unit, onOpenDelayLog: () -> Unit, onOpenShizukuTest: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { SettingsRepository(context) }
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val log by remember { AppDatabase.get(context).scheduledDao().observeAll() }.collectAsStateWithLifecycle(initialValue = emptyList())
    var confirmClose by remember { mutableStateOf(false) }

    LargeTitleScaffold(
        title = stringResource(R.string.settings_developer),
        topBar = { titleAlpha ->
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = themedTopBarColors(),
                title = { FadingTitle(stringResource(R.string.settings_developer), titleAlpha) },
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
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            BlockHeader(stringResource(R.string.notilog_title))
            BlockGroup {
                BlockItem(
                    modifier = Modifier.clickable { scope.launch { repo.setNotiLogDebug(!settings.notiLogDebug) } },
                    headlineContent = { Text(stringResource(R.string.dev_debug)) },
                    supportingContent = { Text(stringResource(R.string.dev_debug_desc)) },
                    trailingContent = {
                        Switch(checked = settings.notiLogDebug, onCheckedChange = { scope.launch { repo.setNotiLogDebug(it) } })
                    }
                )
            }
            BlockHeader(stringResource(R.string.delay_title))
            BlockGroup {
                val done = log.filter { it.status == ScheduledMessage.SENT || it.status == ScheduledMessage.FAILED }
                BlockItem(
                    modifier = Modifier.clickable { onOpenDelayLog() },
                    headlineContent = { Text(stringResource(R.string.delay_log)) },
                    trailingContent = { BlockArrow() },
                    supportingContent = {
                        Text(
                            stringResource(
                                R.string.delay_log_summary,
                                done.size,
                                done.count { it.status == ScheduledMessage.SENT },
                                done.count { it.status == ScheduledMessage.FAILED }
                            )
                        )
                    }
                )
            }
            // 1.4.6：Instagram 私訊的開關在「實驗室」；這裡只留還在測試的項目
            val igOn by remember { com.mokuyueh.msgboxkeeper2026.data.Instagram.enabledFlow(context) }.collectAsStateWithLifecycle()
            if (igOn) {
                BlockHeader("Instagram")
                BlockGroup {
                    // N2：通知沒附圖時從網頁抓 Reel 預覽圖
                    var webThumb by remember { mutableStateOf(com.mokuyueh.msgboxkeeper2026.data.Instagram.webThumb(context)) }
                    val setWeb: (Boolean) -> Unit = {
                        webThumb = it
                        com.mokuyueh.msgboxkeeper2026.data.Instagram.setWebThumb(context, it)
                    }
                    val webResult = remember { com.mokuyueh.msgboxkeeper2026.data.Instagram.webResult(context) }
                    BlockItem(
                        modifier = Modifier.clickable { setWeb(!webThumb) },
                        headlineContent = { Text(stringResource(R.string.ig_web_title)) },
                        supportingContent = {
                            Column {
                                Text(stringResource(R.string.ig_web_desc))
                                webResult?.let { (code, at) ->
                                    val label = stringResource(
                                        when (code) {
                                            com.mokuyueh.msgboxkeeper2026.data.Instagram.WEB_OK -> R.string.ig_web_ok
                                            com.mokuyueh.msgboxkeeper2026.data.Instagram.WEB_NO_IMAGE -> R.string.ig_web_no_image
                                            com.mokuyueh.msgboxkeeper2026.data.Instagram.WEB_NO_NETWORK -> R.string.ig_web_no_network
                                            else -> R.string.ig_web_had_image
                                        }
                                    )
                                    Text(stringResource(R.string.ig_web_last, SimpleDateFormat("MM/dd HH:mm", Locale.US).format(Date(at)), label))
                                }
                            }
                        },
                        trailingContent = { Switch(checked = webThumb, onCheckedChange = setWeb) }
                    )
                }
            }
            // N17：捲動截圖的偵測紀錄（最近 8 次，只存在記憶體）
            if (AutoScrollDetector.history.isNotEmpty()) {
                BlockHeader("捲動截圖偵測")
                BlockGroup(dividers = false) {
                    Text(
                        AutoScrollDetector.history.joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                }
            }
            BlockHeader(stringResource(R.string.shz_section))
            BlockGroup {
                BlockItem(
                    modifier = Modifier.clickable { onOpenShizukuTest() },
                    headlineContent = { Text(stringResource(R.string.shz_title)) },
                    supportingContent = { Text(stringResource(R.string.shz_entry_desc)) },
                    trailingContent = { BlockArrow() }
                )
            }
            BlockGroup {
                BlockItem(
                    modifier = Modifier.clickable { confirmClose = true },
                    headlineContent = { Text(stringResource(R.string.dev_close), color = MaterialTheme.colorScheme.error) },
                    supportingContent = { Text(stringResource(R.string.dev_close_desc)) }
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
    }

    if (confirmClose) {
        AlertDialog(
            onDismissRequest = { confirmClose = false },
            title = { Text(stringResource(R.string.dev_close)) },
            text = { Text(stringResource(R.string.dev_close_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClose = false
                    scope.launch {
                        repo.setDevMode(false)
                        Toast.makeText(context, context.getString(R.string.dev_closed), Toast.LENGTH_SHORT).show()
                        onBack()
                    }
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClose = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

private fun formatDelay(context: Context, ms: Long): String {
    val min = (ms + 30_000) / 60_000
    return if (min < 60) context.getString(R.string.delay_minutes, min.toInt())
    else if (min % 60 == 0L) context.getString(R.string.delay_hours, (min / 60).toInt())
    else context.getString(R.string.delay_hours_minutes, (min / 60).toInt(), (min % 60).toInt())
}

/** 延遲發送測試記錄：每次的延遲長度、預定時間、實際送出時間與結果 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DelayLogScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { AppDatabase.get(context).scheduledDao() }
    val log by remember { dao.observeAll() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val fmt = remember { SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()) }
    LargeTitleScaffold(
        title = stringResource(R.string.delay_log),
        topBar = { titleAlpha ->
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = themedTopBarColors(),
                title = { FadingTitle(stringResource(R.string.delay_log), titleAlpha) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                },
                actions = {
                    TextButton(onClick = { scope.launch { dao.clearLog() } }) { Text(stringResource(R.string.delay_log_clear)) }
                }
            )
        }
    ) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        if (log.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding)) { EmptyState(stringResource(R.string.delay_log_empty)) }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(log, key = { it.id }) { m ->
                    Surface(shape = BlockShape, color = blockColor()) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
                            Text(
                                m.conversationTitle + " · " + stringResource(R.string.delay_log_delay, formatDelay(context, m.delayMs)),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(m.text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            val result = when (m.status) {
                                ScheduledMessage.SENT -> stringResource(R.string.delay_result_sent)
                                ScheduledMessage.FAILED -> stringResource(R.string.delay_result_failed)
                                ScheduledMessage.CANCELLED -> stringResource(R.string.delay_result_cancelled)
                                else -> stringResource(R.string.delay_result_pending)
                            }
                            val color = when (m.status) {
                                ScheduledMessage.SENT -> MaterialTheme.colorScheme.primary
                                ScheduledMessage.FAILED -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Text(
                                stringResource(R.string.delay_log_times, fmt.format(Date(m.sendAt)), m.doneAt?.let { fmt.format(Date(it)) } ?: "—"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(result, style = MaterialTheme.typography.labelLarge, color = color)
                            m.reason?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        }
    }
    }
}

/** 備份／還原的結果 */
internal data class BackupResult(val ok: Boolean, val message: String, val detail: String? = null, val restore: Boolean = false, val title: String? = null)

internal data class BackupProgress(val restore: Boolean, val fraction: Float?)

/** T8：其他功能的錯誤提示（目前是 LINE 主題匯入失敗），樣式與備份結果相同，套用主題時顯示主題的錯誤圖 */
internal object ThemeErrorBus {
    val error = kotlinx.coroutines.flow.MutableStateFlow<BackupResult?>(null)
    fun show(title: String, message: String) { error.value = BackupResult(false, message, title = title) }
}

@Composable
internal fun ThemeErrorHost() {
    val e by ThemeErrorBus.error.collectAsStateWithLifecycle()
    e?.let { BackupResultDialog(it) { ThemeErrorBus.error.value = null } }
}

/** 讓這個畫面在開著時可以顯示備份結果與進度 */
@Composable
internal fun BackupStatusHost() {
    androidx.compose.runtime.DisposableEffect(Unit) {
        BackupResultBus.visibleScreens++
        onDispose { BackupResultBus.visibleScreens-- }
    }
    val result by BackupResultBus.result.collectAsStateWithLifecycle()
    val progress by BackupResultBus.progress.collectAsStateWithLifecycle()
    val hidden by BackupResultBus.progressHidden.collectAsStateWithLifecycle()
    val p = progress
    if (p != null && !hidden) BackupProgressDialog(p) { BackupResultBus.progressHidden.value = true }
    result?.let { BackupResultDialog(it) { BackupResultBus.result.value = null } }
}

/** 備份／還原中的進度視窗（樣式同結果視窗）；可先收起，在背景繼續 */
@Composable
private fun BackupProgressDialog(p: BackupProgress, onHide: () -> Unit) {
    com.mokuyueh.msgboxkeeper2026.ui.theme.Dialog(
        onDismissRequest = onHide,
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false)
    ) {
        androidx.compose.material3.Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(Modifier.padding(24.dp).widthIn(min = 260.dp)) {
                Text(
                    stringResource(if (p.restore) R.string.restore_progress_title else R.string.backup_progress_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.backup_progress_hint), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(20.dp))
                val f = p.fraction
                if (f != null) {
                    androidx.compose.material3.LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text("${(f * 100).toInt()}%", style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.CenterHorizontally))
                } else {
                    androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onHide, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.backup_progress_hide))
                }
            }
        }
    }
}

/**
 * 備份／還原的工作與結果放在畫面之外：
 * 從系統選檔畫面回來時，設定頁有可能被重新建立，放在畫面裡的結果會跟著不見（提示框就不會跳出來）。
 */
internal object BackupResultBus {
    val result = kotlinx.coroutines.flow.MutableStateFlow<BackupResult?>(null)
    /** 進行中的工作：null＝沒有；fraction 為 null 表示不知道進度（只顯示跑動的進度條） */
    val progress = kotlinx.coroutines.flow.MutableStateFlow<BackupProgress?>(null)
    /** 使用者按了「在背景繼續」：進度視窗先收起來 */
    val progressHidden = kotlinx.coroutines.flow.MutableStateFlow(false)
    /** 目前有幾個能顯示結果的畫面開著；完成時都沒開的話，改用小提示告知 */
    var visibleScreens = 0

    fun start(restore: Boolean, fraction: Float? = null) {
        progressHidden.value = false
        progress.value = BackupProgress(restore, fraction)
    }

    fun finish(context: android.content.Context, r: BackupResult) {
        progress.value = null
        result.value = r
        if (visibleScreens == 0) {
            android.widget.Toast.makeText(context.applicationContext, r.message, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    val pendingRestore = kotlinx.coroutines.flow.MutableStateFlow<BackupManager.Content?>(null)
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)
}

/** 錯誤原因的簡短文字：錯誤種類＋說明＋本 APP 程式內前幾行位置 */
internal fun errorDetail(e: Throwable): String {
    val frames = e.stackTrace.filter { it.className.startsWith("com.mokuyueh") }.take(3)
        .joinToString("\n") { "at ${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
    val cause = e.cause?.let { "\ncause: ${it.javaClass.simpleName}: ${it.message}" } ?: ""
    return "${e.javaClass.simpleName}: ${e.message}$cause" + if (frames.isNotEmpty()) "\n$frames" else ""
}

/**
 * 備份／還原結果提示框：樣式和好友名片一樣跟著主題配色；
 * 有套 LINE 主題時，成功／失敗各顯示主題的 zero 圖示。標題依備份或還原分開。
 */
@Composable
internal fun BackupResultDialog(result: BackupResult, onDismiss: () -> Unit) {
    val ok = result.ok
    val theme = LocalLineTheme.current
    val imgFile = if (ok) theme?.zeroEmpty else theme?.zeroError
    val titleRes = when {
        result.restore && ok -> R.string.result_restore_ok
        result.restore -> R.string.result_restore_fail
        ok -> R.string.result_backup_ok
        else -> R.string.result_backup_fail
    }
    com.mokuyueh.msgboxkeeper2026.ui.theme.Dialog(onDismissRequest = onDismiss) {
        androidx.compose.material3.Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(Modifier.padding(24.dp).widthIn(min = 260.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    result.title ?: stringResource(titleRes),
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(Modifier.height(16.dp))
                Text(result.message, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                // 失敗的偵錯訊息：1.4.6 起只在開發者模式顯示，可以複製
                val context = LocalContext.current
                val settings by remember { SettingsRepository(context).settings }.collectAsStateWithLifecycle(initialValue = AppSettings())
                if (result.detail != null && settings.devMode) {
                    Spacer(Modifier.height(8.dp))
                    DoubleTapSelect {
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            Text(result.detail, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    TextButton(onClick = { copyText(context, result.message + "\n" + result.detail) }) {
                        Text(stringResource(R.string.data_copy_debug))
                    }
                }
                if (imgFile != null) {
                    val bmp = remember(imgFile.path) { runCatching { BitmapFactory.decodeFile(imgFile.path)?.asImageBitmap() }.getOrNull() }
                    if (bmp != null) {
                        Spacer(Modifier.height(12.dp))
                        Image(bmp, contentDescription = null, modifier = Modifier.fillMaxWidth().height(200.dp), contentScale = ContentScale.Fit)
                    }
                }
                Spacer(Modifier.height(20.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.delay_intro_ok))
                }
            }
        }
    }
}

/** 滑動動作的名稱 */
@Composable
private fun swipeLabel(a: SwipeAction): String = stringResource(
    when (a) {
        SwipeAction.DELETE -> R.string.swipe_act_delete
        SwipeAction.MENU -> R.string.swipe_act_menu
        SwipeAction.SHOW_FULL -> R.string.notilog_menu_full
        SwipeAction.OPEN_NOTI -> R.string.notilog_open_noti
        SwipeAction.OPEN_APP -> R.string.notilog_menu_open_app
        SwipeAction.COPY -> R.string.notilog_menu_copy
        SwipeAction.SHARE -> R.string.notilog_menu_share
        SwipeAction.EXCLUDE -> R.string.notilog_menu_exclude
        SwipeAction.JUMP_APP -> R.string.notilog_menu_jump_app
        SwipeAction.DEBUG -> R.string.notilog_menu_debug
        SwipeAction.NONE -> R.string.swipe_act_none
    }
)

/**
 * F7、F8：「滑動動作」設定（比照 Gmail）：向右／向左各自可「變更」，下方示意圖顯示該動作的顏色與圖示；
 * 最下面是滑動靈敏度（要滑多遠才執行）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeSettingsPages(visible: Boolean, current: SwipeSettings, showDebug: Boolean, onChange: (SwipeSettings) -> Unit, onDismiss: () -> Unit) {
    var picking by remember { mutableStateOf<Boolean?>(null) } // true＝向右、false＝向左
    LaunchedEffect(visible) { if (!visible) picking = null }
    if (!visible) return
    // F14：整頁顯示（手機整頁、大螢幕右欄）
    SubPage(true, stringResource(R.string.swipe_title), onDismiss) {
        listOf(true, false).forEach { right ->
            val action = if (right) current.right else current.left
            BlockGroup(dividers = false) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(if (right) R.string.swipe_right else R.string.swipe_left),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(swipeLabel(action), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { picking = right }) { Text(stringResource(R.string.swipe_change)) }
                }
                SwipePreview(action, right)
                Spacer(Modifier.height(8.dp))
            }
        }
        BlockHeader(stringResource(R.string.swipe_sensitivity))
        PageHint(stringResource(R.string.swipe_sensitivity_desc))
        val speeds = listOf(
            SwipeSensitivity.SLOW to R.string.swipe_slow,
            SwipeSensitivity.NORMAL to R.string.swipe_normal,
            SwipeSensitivity.FAST to R.string.swipe_fast
        )
        OptionRows(speeds.map { stringResource(it.second) }, speeds.indexOfFirst { it.first == current.sensitivity }) { i ->
            onChange(current.copy(sensitivity = speeds[i].first))
        }
    }
    val right = picking
    if (right != null) {
        val options = SwipeAction.entries.filter { it != SwipeAction.DEBUG || showDebug }
        val selected = if (right) current.right else current.left
        SubPage(true, stringResource(if (right) R.string.swipe_right else R.string.swipe_left), { picking = null }) {
            OptionRows(options.map { swipeLabel(it) }, options.indexOf(selected)) { i ->
                val a = options[i]
                onChange(if (right) current.copy(right = a) else current.copy(left = a))
                picking = null
            }
        }
    }
}

/** 示意圖：一張假的通知卡片被滑開，露出該動作的顏色與圖示（跟 Gmail 的設定頁一樣） */
@Composable
private fun SwipePreview(action: SwipeAction, right: Boolean) {
    val look = swipeLook(action)
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .fillMaxWidth()
            .height(72.dp)
            .clip(shape)
    ) {
        if (right) { PreviewReveal(look); PreviewCard(Modifier.weight(1f)) } else { PreviewCard(Modifier.weight(1f)); PreviewReveal(look) }
    }
}

@Composable
private fun PreviewReveal(look: SwipeLook) {
    Box(Modifier.fillMaxHeight().width(96.dp).background(look.bg), contentAlignment = Alignment.Center) {
        look.icon?.let { Icon(it, contentDescription = null, tint = look.fg) }
    }
}

@Composable
private fun PreviewCard(m: Modifier) {
    Row(
        m.fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant))
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.width(120.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.outlineVariant))
            Box(Modifier.width(180.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.outlineVariant))
        }
    }
}
