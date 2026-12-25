package com.mokuyueh.msgboxkeeper2026.ui

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/*
 * 1.4.4 懸浮膠囊導覽列（Navigation bar 的懸浮樣式；沒套 LINE 主題時使用）：
 * 圖示一排，只有目前的分頁顯示文字；清單往下滑時收起，往上滑再出現。
 */

/** 膠囊的高度（含上下留白）；手機橫放時比較矮 */
val CapsuleHeight = 58.dp
val CapsuleHeightCompact = 52.dp

/** 膠囊與螢幕底部（手勢條上緣）、清單內容之間的距離 */
val CapsuleGap = 8.dp

/** 膠囊目前的狀態，讓各分頁知道底部要讓出多少空間 */
class NavCapsuleState {
    /** 清單往下滑時收起 */
    var hidden by mutableStateOf(false)
        private set

    /** 膠囊顯示時，清單底部要留的空間（含系統手勢條） */
    var space by mutableStateOf(0.dp)

    /** 系統手勢條的高度：膠囊收起時，浮動按鈕退到這裡 */
    var inset by mutableStateOf(0.dp)

    /** 鎖定時不收起（例如編輯模式、收藏的打字框就在膠囊上方） */
    var locked = false

    /** 開啟 TalkBack 等螢幕報讀時不收起，避免找不到分頁 */
    var alwaysShow = false

    private var travel = 0f

    fun reveal() {
        travel = 0f
        hidden = false
    }

    /**
     * 只看清單實際捲動的距離：拉大標題、左右滑動不會讓膠囊收起。
     * 已經在最上面還往下拉也算「往上滑」，所以清單太短、不能捲動時一樣拉得出來。
     */
    fun connection(hidePx: Float, showPx: Float) = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            val dy = if (consumed.y < 0f) consumed.y else maxOf(0f, consumed.y + available.y)
            if (dy == 0f) return Offset.Zero
            if ((dy < 0f) != (travel < 0f)) travel = 0f
            travel += dy
            if (travel > showPx) hidden = false
            else if (travel < -hidePx && !locked && !alwaysShow) hidden = true
            return Offset.Zero
        }
    }
}

/** 目前分頁的膠囊；沒有膠囊（套用 LINE 主題、左側直排、聊天室等頁面）時是 null */
val LocalNavCapsule = compositionLocalOf<NavCapsuleState?> { null }

/** 清單底部要多留的空間；沒有膠囊時是 0 */
@Composable
fun navSpace(): Dp = LocalNavCapsule.current?.space ?: 0.dp

/** 浮動按鈕、提示條要往上讓的距離：膠囊收起時跟著往下移 */
@Composable
fun navFloatSpace(): Dp {
    val state = LocalNavCapsule.current
    val target = if (state == null) 0.dp else if (state.hidden) state.inset else state.space
    val space by animateDpAsState(target, tween(250), label = "navFloat")
    return space
}

/** 這些值改變時（換分類、清單變空…）把收起的膠囊叫回來 */
@Composable
fun RevealNavOn(vararg keys: Any?) {
    val state = LocalNavCapsule.current ?: return
    LaunchedEffect(state, *keys) { state.reveal() }
}

/** on＝true 期間膠囊固定顯示 */
@Composable
fun LockNav(on: Boolean) {
    val state = LocalNavCapsule.current ?: return
    DisposableEffect(state, on) {
        state.locked = on
        if (on) state.reveal()
        onDispose { state.locked = false }
    }
}

fun isScreenReaderOn(context: Context): Boolean =
    (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)?.isTouchExplorationEnabled == true

class CapsuleItem(val route: String, val label: String, val icon: @Composable (Color) -> Unit)

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * 膠囊本體。from＝上一個分頁：剛切換過來時，選取底色從那裡滑到目前的分頁，文字同時展開。
 * compact（手機橫放）：比較矮，每個分頁都顯示文字，圖示與文字並排。
 */
@Composable
fun NavCapsule(
    items: List<CapsuleItem>,
    selected: String,
    from: String?,
    compact: Boolean,
    maxWidth: Dp,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MaterialTheme.colorScheme
    val sel = items.indexOfFirst { it.route == selected }.coerceAtLeast(0)
    val prev = items.indexOfFirst { it.route == from }
    val start = if (prev >= 0) prev else sel
    val progress = remember { Animatable(if (start != sel) 0f else 1f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }

    val edge = 5.dp
    val itemHeight = (if (compact) CapsuleHeightCompact else CapsuleHeight) - edge * 2
    val inner = maxWidth - edge * 2
    val others = (items.size - 1).coerceAtLeast(1)
    // 沒選取的分頁只有圖示；左欄較窄時跟著縮小，留給文字足夠的寬度
    val slot = ((inner - 130.dp) / others).coerceIn(42.dp, 54.dp)
    val side = if (compact) 16.dp else (slot - 24.dp) / 2
    val end = if (compact) 16.dp else 12.dp
    val labelMax = (
        if (compact) inner / items.size.coerceAtLeast(1) - 24.dp - 8.dp - side - end
        else inner - slot * (items.size - 1) - 24.dp - 8.dp - side - end
    ).coerceAtLeast(24.dp)

    Surface(
        shape = CircleShape,
        color = c.surfaceContainerHigh,
        shadowElevation = 6.dp,
        modifier = modifier.border(0.5.dp, c.outlineVariant, CircleShape)
    ) {
        Layout(
            modifier = Modifier.padding(edge).selectableGroup(),
            content = {
                Box(Modifier.clip(CircleShape).background(c.secondaryContainer))
                items.forEachIndexed { i, item ->
                    // 0＝只有圖示、1＝完整顯示文字
                    val open: () -> Float = {
                        when {
                            compact -> 1f
                            i == sel -> progress.value
                            i == start -> 1f - progress.value
                            else -> 0f
                        }
                    }
                    val on = when (i) {
                        sel -> progress.value
                        start -> 1f - progress.value
                        else -> 0f
                    }
                    val tint = lerp(c.onSurfaceVariant, c.onSecondaryContainer, on)
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .selectable(selected = i == sel, role = Role.Tab) { if (i != sel) onSelect(item.route) }
                            .semantics { contentDescription = item.label }
                            .layout { measurable, constraints ->
                                val h = constraints.maxHeight
                                val full = measurable.measure(Constraints(minHeight = h, maxHeight = h))
                                val w = mix(slot.toPx(), full.width.toFloat(), open()).roundToInt()
                                layout(w, h) { full.place(0, 0) }
                            }
                            .padding(start = side, end = end),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item.icon(tint)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            item.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .widthIn(max = labelMax)
                                .graphicsLayer { alpha = open() }
                                .clearAndSetSemantics { }
                        )
                    }
                }
            }
        ) { measurables, _ ->
            val h = itemHeight.roundToPx()
            val tabs = measurables.drop(1).map { it.measure(Constraints(minHeight = h, maxHeight = h)) }
            val xs = IntArray(tabs.size)
            var x = 0
            tabs.forEachIndexed { i, p -> xs[i] = x; x += p.width }
            val t = progress.value
            val left = mix(xs[start].toFloat(), xs[sel].toFloat(), t).roundToInt()
            val width = mix(tabs[start].width.toFloat(), tabs[sel].width.toFloat(), t).roundToInt()
            val indicator = measurables[0].measure(Constraints.fixed(width, h))
            layout(x, h) {
                indicator.place(left, 0)
                tabs.forEachIndexed { i, p -> p.place(xs[i], 0) }
            }
        }
    }
}
