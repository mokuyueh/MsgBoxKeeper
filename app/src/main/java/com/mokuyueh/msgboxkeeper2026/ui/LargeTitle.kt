package com.mokuyueh.msgboxkeeper2026.ui

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.ui.theme.LocalLineTheme
import com.mokuyueh.msgboxkeeper2026.ui.theme.themeHeader
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import kotlin.math.roundToInt
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.Layout
import androidx.compose.runtime.derivedStateOf

/**
 * 1.3.1 Y1：One UI 風格「下拉顯示大標題」（三星稱為可展開的應用程式列；
 * Material 3 對應的是 Large top app bar 搭配收合捲動）。
 *
 * - 剛打開時是一般標題列（大標題收起）
 * - 在清單最上方往下拉：上方展開約畫面三分之一高的大標題區（標題置中放大，下方可放一行說明與按鈕），
 *   一般標題列上的標題跟著淡出，右邊的按鈕留在大標題下方
 * - 往上滑：大標題跟著縮回；放開手指時依展開程度自動展開或收起
 * - 手機橫放、平板與大螢幕（左側窄邊欄）時不展開
 * - 套用 LINE 主題時，整個標題區用主題的標題列圖樣與顏色（Y7）
 *
 * topBar 收到的參數是「一般標題列上的標題要顯示多少」（1＝完整顯示、0＝隱藏），
 * 標題列請把 windowInsets 設成 0，並且不要再加 themeHeader（狀態列與主題背景由這裡處理）。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LargeTitleScaffold(
    title: String,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
    topBar: @Composable (titleAlpha: () -> Float) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val config = LocalConfiguration.current
    val wide = LocalWideLayout.current
    val allowed = config.orientation != Configuration.ORIENTATION_LANDSCAPE && !wide.big
    val density = LocalDensity.current
    val theme = LocalLineTheme.current

    // 1.4.4.1：整頁都要有底色，否則滑入滑出時會透出後面的頁面、兩頁的內容疊在一起
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().background(MaterialTheme.colorScheme.background)) {
        // 展開時的高度：約畫面三分之一
        val maxPx = if (allowed) with(density) { (maxHeight * 0.32f).toPx() } else 0f
        val state = remember { LargeTitleState() }
        state.maxPx = maxPx
        if (state.heightPx > maxPx) state.heightPx = maxPx
        val connection = remember(state) { state.connection }
        // 只有「展開／收起」切換時才重新組畫面；拉動過程只重新擺位置（F11：不再每格重排整頁）
        val shown by remember(state) { derivedStateOf { state.heightPx > 0.5f } }
        val headerBg = if (theme == null) Modifier.background(MaterialTheme.colorScheme.surface) else Modifier
        val titleAlpha: () -> Float = remember(state) { { 1f - state.fraction } }

        Layout(
            modifier = Modifier.fillMaxSize().nestedScroll(connection),
            content = {
                Column(
                    Modifier.fillMaxWidth()
                        .themeHeader { state.heightPx }
                        .then(headerBg)
                        .statusBarsPadding()
                ) {
                    if (shown) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .layout { measurable, constraints ->
                                    val h = state.heightPx.roundToInt().coerceAtLeast(0)
                                    val p = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                                    layout(constraints.maxWidth, h) {
                                        p.place(0, (h - p.height) / 2)
                                    }
                                }
                                .clipToBounds()
                                .graphicsLayer { alpha = state.fraction },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                            ) {
                                Text(
                                    title,
                                    style = MaterialTheme.typography.displaySmall,
                                    color = if (theme != null) themedTopBarColors().titleContentColor else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                                if (!subtitle.isNullOrEmpty()) {
                                    Text(
                                        subtitle,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (theme != null) themedTopBarColors().titleContentColor.copy(alpha = 0.8f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                action?.invoke()
                            }
                        }
                    }
                    topBar(titleAlpha)
                }
                Column(Modifier.fillMaxWidth()) { content() }
            }
        ) { measurables, constraints ->
            val loose = constraints.copy(minHeight = 0)
            val header = measurables[0].measure(loose.copy(maxHeight = Constraints.Infinity))
            // 內容區的大小固定用「收起時」的高度量，拉動時只往下移、不重新排版
            val expanded = if (shown) state.heightPx.roundToInt().coerceAtLeast(0) else 0
            val collapsedHeader = (header.height - expanded).coerceAtLeast(0)
            val contentH = (constraints.maxHeight - collapsedHeader).coerceAtLeast(0)
            val body = measurables[1].measure(constraints.copy(minHeight = contentH, maxHeight = contentH))
            layout(constraints.maxWidth, constraints.maxHeight) {
                body.place(0, header.height)
                header.place(0, 0)
            }
        }
    }
}

/** 下拉大標題的狀態與捲動處理 */
private class LargeTitleState {
    var heightPx by mutableFloatStateOf(0f)
    var maxPx = 0f
    val fraction: Float get() = if (maxPx > 0f) (heightPx / maxPx).coerceIn(0f, 1f) else 0f
    private val anim = Animatable(0f)

    private suspend fun settle(target: Float) {
        anim.snapTo(heightPx)
        anim.animateTo(target, tween(220)) { heightPx = value }
    }

    val connection = object : NestedScrollConnection {
        // 往上滑（內容往上捲）：先收起大標題
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (available.y < 0 && heightPx > 0f) {
                val used = maxOf(available.y, -heightPx)
                heightPx += used
                return Offset(0f, used)
            }
            return Offset.Zero
        }

        // 清單已經在最上面還往下拉：展開大標題（只跟著手指拉，不被甩動帶開）
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (available.y > 0 && source == NestedScrollSource.UserInput && heightPx < maxPx) {
                val used = minOf(available.y, maxPx - heightPx)
                heightPx += used
                return Offset(0f, used)
            }
            return Offset.Zero
        }

        // 放開手指：拉超過四分之一、或在最上方往下甩，就展開到底；否則收起
        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (maxPx <= 0f) return Velocity.Zero
            if (heightPx > 0f && heightPx < maxPx) {
                val flingDown = available.y > 600f
                val target = if (heightPx > maxPx / 4f || flingDown) maxPx else 0f
                settle(target)
            }
            return Velocity.Zero
        }
    }
}

/** 一般標題列的標題：大標題展開時跟著淡出（只重畫、不重組） */
@Composable
fun FadingTitle(text: String, alpha: () -> Float) {
    Text(text, modifier = Modifier.graphicsLayer { this.alpha = alpha() }, maxLines = 1)
}
