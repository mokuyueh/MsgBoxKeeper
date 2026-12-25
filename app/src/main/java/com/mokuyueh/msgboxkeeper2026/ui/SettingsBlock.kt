package com.mokuyueh.msgboxkeeper2026.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.ui.theme.LocalLineTheme

/*
 * 1.4.5 設定子頁面共用的「方塊分組」樣式（像 One UI 的設定頁）：
 * 同一組的項目放在同一個圓角方塊裡，項目之間用細線隔開。
 */

private val BlockCorner = 20.dp

/** 方塊的形狀：預覽等單獨的方塊也用同一個圓角 */
val BlockShape = RoundedCornerShape(BlockCorner)

/** 方塊的底色。淺色的 LINE 主題底色本來就接近白色，改用加深一點的顏色，方塊才看得出來 */
@Composable
fun blockColor(): Color {
    val c = MaterialTheme.colorScheme
    return if (LocalLineTheme.current != null && c.background.luminance() > 0.6f) lerp(c.background, c.onBackground, 0.06f)
    else c.surfaceContainer
}

/**
 * 一組項目：直接把每一項依序放進去，細線會自動畫在項目之間（沒有顯示的項目不會多畫）。
 * dividers＝false：裡面是一整塊內容（例如說明文字、預覽），不畫線。
 */
@Composable
fun BlockGroup(
    modifier: Modifier = Modifier,
    dividers: Boolean = true,
    side: Dp = 16.dp,
    content: @Composable () -> Unit
) {
    val line = MaterialTheme.colorScheme.outlineVariant
    var tops by remember { mutableStateOf(emptyList<Int>()) }
    Surface(
        modifier = modifier.padding(horizontal = side, vertical = 6.dp).fillMaxWidth(),
        shape = BlockShape,
        color = blockColor(),
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Layout(
            content = content,
            modifier = Modifier.drawWithContent {
                drawContent()
                if (dividers) tops.forEach { y -> blockLine(line, y.toFloat()) }
            }
        ) { measurables, constraints ->
            val loose = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
            val rows = measurables.map { it.measure(loose) }
            val starts = ArrayList<Int>()
            var y = 0
            rows.forEach { r ->
                if (r.height > 0 && y > 0) starts.add(y)
                y += r.height
            }
            tops = starts
            layout(constraints.maxWidth, y) {
                var top = 0
                rows.forEach { r ->
                    r.placeRelative(0, top)
                    top += r.height
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.blockLine(color: Color, y: Float) {
    val inset = 20.dp.toPx()
    drawLine(color, Offset(inset, y), Offset(size.width - inset, y), strokeWidth = 1.dp.toPx())
}

/**
 * 很長的清單（聊天室通知、管理 APP）用：清單維持一項一項載入，
 * 每一項自己畫方塊的一段，第一項與最後一項有圓角，合起來就是一整塊。
 */
@Composable
fun Modifier.blockItem(index: Int, count: Int): Modifier {
    val top = if (index == 0) BlockCorner else 0.dp
    val bottom = if (index == count - 1) BlockCorner else 0.dp
    val line = MaterialTheme.colorScheme.outlineVariant
    return this
        .padding(horizontal = 16.dp)
        .fillMaxWidth()
        .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
        .background(blockColor())
        .drawWithContent {
            drawContent()
            if (index > 0) blockLine(line, 0f)
        }
}

/** 方塊裡的一項（Material 的 ListItem，底色透明，露出方塊的顏色） */
@Composable
fun BlockItem(
    headlineContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    supportingContent: (@Composable () -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    ListItem(
        headlineContent = headlineContent,
        modifier = modifier,
        supportingContent = supportingContent,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}

/** 點進去是另一頁的項目，右側的箭頭 */
@Composable
fun BlockArrow() {
    Icon(
        Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** 方塊上方的分類標題 */
@Composable
fun BlockHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 28.dp, end = 28.dp, top = 14.dp, bottom = 4.dp)
    )
}
