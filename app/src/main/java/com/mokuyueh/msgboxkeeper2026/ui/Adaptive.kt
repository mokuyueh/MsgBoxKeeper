package com.mokuyueh.msgboxkeeper2026.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/**
 * 1.3.0 大螢幕版面：依「視窗大小類別」（Window size class）決定版面。
 * - rail：視窗寬度 600dp 以上、而且明顯是橫的 → 底部導覽列改成左側窄邊欄（Navigation rail）；
 *   1.4.4 C5：直的或接近正方形（例如折疊機打開）時，導覽列留在底部，兩欄時只在左欄下方
 * - twoPane：視窗寬度 720dp 以上 → 「清單－詳細內容」左右兩欄（List-detail layout）
 * 大折疊手機打開、平板、三星桌面模式拉寬視窗時會自動切換。
 * - compactBar（1.4.0.1 N8、N9）：寬度夠、但高度不到 480dp（手機橫放、很矮的視窗）
 *   → 不分割畫面、不用側邊欄；導覽列留在底部，圖示與文字左右並排，省下高度
 */
data class WideLayout(val rail: Boolean, val twoPane: Boolean, val compactBar: Boolean = false, val big: Boolean = false)

/** 寬度門檻（dp）：之後實測覺得太早或太晚切換，改這兩個數字即可 */
const val RAIL_MIN_WIDTH = 600
const val TWO_PANE_MIN_WIDTH = 720

/** N8：高度門檻（dp），Android「視窗大小類別」的高度分界；低於這個高度（手機橫放）一律單欄 */
const val WIDE_MIN_HEIGHT = 480

/** C5：寬度至少是高度的幾倍才算「橫的」、改用左側窄邊欄 */
const val RAIL_MIN_RATIO = 1.25f

/** 左側清單欄的寬度 */
val ListPaneWidth = 360.dp

/** F15：兩欄模式左欄最少的寬度 */
val ListPaneMinWidth = 320.dp

/** X13：寬螢幕時訊息泡泡與打字框的最大寬度（手機上不會碰到） */
val BubbleMaxWidth = 520.dp
val InputMaxWidth = 720.dp

@Composable
fun rememberWideLayout(): WideLayout {
    val config = LocalConfiguration.current
    val w = config.screenWidthDp
    val tall = config.screenHeightDp >= WIDE_MIN_HEIGHT
    return WideLayout(
        rail = tall && w >= RAIL_MIN_WIDTH && w >= config.screenHeightDp * RAIL_MIN_RATIO,
        twoPane = tall && w >= TWO_PANE_MIN_WIDTH,
        compactBar = !tall && w >= RAIL_MIN_WIDTH,
        big = tall && w >= RAIL_MIN_WIDTH
    )
}

/** 目前的版面（給各頁面判斷要不要用大螢幕的排法） */
val LocalWideLayout = compositionLocalOf { WideLayout(rail = false, twoPane = false) }

/** 兩欄模式下右邊正在顯示的聊天室（左邊清單用來標示選取） */
val LocalPaneSelection = compositionLocalOf<String?> { null }

/**
 * X12：圖片格子依寬度自動加欄。手機（寬度 600dp 以下）維持原本的欄數，
 * 更寬時大約每 120dp 一欄，最多 8 欄。
 */
class ResponsiveCells(private val base: Int) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val widthDp = availableSize.toDp().value
        val count = if (widthDp < 600f) base else (widthDp / 120f).toInt().coerceIn(base, 8)
        val totalSpacing = spacing * (count - 1)
        val cell = ((availableSize - totalSpacing) / count).coerceAtLeast(0)
        val extra = (availableSize - totalSpacing) - cell * count
        return List(count) { i -> cell + if (i < extra) 1 else 0 }
    }

    override fun equals(other: Any?) = other is ResponsiveCells && other.base == base
    override fun hashCode() = base
}

/** 右欄還沒選東西時的空白提示（像三星訊息） */
@Composable
fun PanePlaceholder(icon: ImageVector, text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(56.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
