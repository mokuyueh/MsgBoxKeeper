package com.mokuyueh.msgboxkeeper2026.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors

/**
 * F14：原本用對話方塊選擇的設定，改成「整頁」顯示。
 * - 手機：蓋在最上面的一整頁（跟其他設定子頁一樣，有下拉大標題）
 * - 大螢幕兩欄：顯示在右欄
 * 呼叫的地方只要在原本放對話方塊的位置放 SubPage(visible, title, onBack) { 內容 }，
 * 內容可以直接用原畫面的狀態；頁面自己會捲動，內容不要再包一層捲動。
 */
class SubPageEntry {
    /** 第幾層（1 起算），用來決定動畫方向 */
    var depth = 0
    var title by mutableStateOf("")
    var onBack by mutableStateOf({})
    var content by mutableStateOf<@Composable ColumnScope.() -> Unit>({})
}

object SubPageBus {
    /** 可以疊好幾層（例如滑動動作設定 → 選擇動作）；最上面那層是正在顯示的 */
    val stack = androidx.compose.runtime.mutableStateListOf<SubPageEntry>()
    val current: SubPageEntry? get() = stack.lastOrNull()
}

@Composable
fun SubPage(visible: Boolean, title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    if (!visible) return
    val entry = remember { SubPageEntry() }
    SideEffect {
        entry.title = title
        entry.onBack = onBack
        entry.content = content
    }
    DisposableEffect(entry) {
        entry.depth = SubPageBus.stack.size + 1
        SubPageBus.stack.add(entry)
        onDispose { SubPageBus.stack.remove(entry) }
    }
}

/**
 * K1：顯示設定頁，跟其他頁面一樣有滑入滑出動畫（打開時從右邊滑進來，返回時往右滑出）。
 * show＝false 時不顯示（例如大螢幕時改在右欄顯示）。
 */
@Composable
fun SubPageHost(show: Boolean = true) {
    val target = if (show) SubPageBus.current else null
    val slide = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(durationMillis = 300)
    androidx.compose.animation.AnimatedContent(
        targetState = target,
        // 固定占滿整個區域（沒有設定頁時裡面是空的，不會擋到下面的點擊）
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            val forward = (targetState?.depth ?: 0) > (initialState?.depth ?: 0)
            if (forward) {
                androidx.compose.animation.slideInHorizontally(slide) { it } togetherWith
                    androidx.compose.animation.slideOutHorizontally(slide) { -it / 4 }
            } else {
                androidx.compose.animation.slideInHorizontally(slide) { -it / 4 } togetherWith
                    androidx.compose.animation.slideOutHorizontally(slide) { it }
            }.apply { targetContentZIndex = if (forward) 1f else 0f } using androidx.compose.animation.SizeTransform(clip = false)
        },
        label = "subPage"
    ) { entry ->
        if (entry != null) {
            androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                SubPageView(entry)
            }
        } else {
            // 沒有設定頁時不占位置、不擋點擊
            Box(Modifier)
        }
    }
}

/** 顯示目前的設定頁（由 SubPageHost 放在最上層或右欄） */
@Composable
fun SubPageView(entry: SubPageEntry) {
    BackHandler { entry.onBack() }
    SettingsPage(entry.title, { entry.onBack() }) { entry.content(this) }
}

/** 設定子頁面共用的外框：返回鍵、下拉大標題、可捲動的內容（內容不要再包一層捲動） */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    LargeTitleScaffold(
        title = title,
        topBar = { titleAlpha ->
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = themedTopBarColors(),
                title = { FadingTitle(title, titleAlpha) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                }
            )
        }
    ) {
        Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0)) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
            ) {
                content()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** 單選清單（語言、深淺色、字體大小…）：點了立刻套用，頁面留著讓你看到結果 */
@Composable
fun OptionRows(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    // 1.4.5：選項放在同一個方塊裡
    BlockGroup {
        options.forEachIndexed { index, label ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(index) }
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = index == selected, onClick = null)
                Spacer(Modifier.width(16.dp))
                Text(label, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** 頁面上方的說明文字 */
@Composable
fun PageHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp)
    )
}

/** 說明頁：每段一個方塊，標題放在方塊上面。text 的格式是「標題\n內容」，段落之間空一行 */
@Composable
fun HelpBlocks(text: String) {
    text.trim().split("\n\n").forEach { part ->
        val title = part.substringBefore('\n')
        val body = part.substringAfter('\n', "")
        if (body.isNotEmpty()) BlockHeader(title)
        BlockGroup(dividers = false) {
            Text(
                if (body.isNotEmpty()) body else title,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
            )
        }
    }
}
