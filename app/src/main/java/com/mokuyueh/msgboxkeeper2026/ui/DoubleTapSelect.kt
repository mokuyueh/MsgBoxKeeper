package com.mokuyueh.msgboxkeeper2026.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.dp

/**
 * 1.4.2 N23：點兩下選取文字。
 *
 * 目前用的 Compose 1.7，觸控只有長按會選取文字（新版才內建點兩下）。長按要等多久是讀
 * ViewConfiguration.longPressTimeoutMillis；所以偵測到「第二下」時把它縮到幾乎為 0，
 * 元件就會立刻用原本的方式選取那個詞，拖曳調整範圍、複製選單都跟長按一樣。
 *
 * 只包在輸入框與可選取文字的外面，不影響其他地方的長按。
 */
@Composable
fun DoubleTapSelect(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val base = LocalViewConfiguration.current
    val config = remember(base) { DoubleTapConfiguration(base) }
    Box(
        modifier.pointerInput(config) {
            val near = 40.dp.toPx()
            awaitPointerEventScope {
                while (true) {
                    // Initial：比裡面的文字元件更早收到，才來得及改等待時間；只看不攔截
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.singleOrNull()
                    if (change == null) {
                        config.reset()
                    } else if (change.changedToDownIgnoreConsumed()) {
                        config.onDown(change.uptimeMillis, change.position, near)
                    } else if (change.changedToUpIgnoreConsumed()) {
                        config.onUp(change.uptimeMillis, change.position)
                    }
                }
            }
        },
        propagateMinConstraints = true
    ) {
        CompositionLocalProvider(LocalViewConfiguration provides config, content = content)
    }
}

private class DoubleTapConfiguration(private val base: ViewConfiguration) : ViewConfiguration by base {
    private var secondTap = false
    private var downTime = 0L
    private var downPosition = Offset.Zero
    private var lastTapTime = 0L
    private var lastTapPosition = Offset.Zero

    override val longPressTimeoutMillis: Long
        get() = if (secondTap) 1L else base.longPressTimeoutMillis

    fun reset() {
        secondTap = false
        lastTapTime = 0L
    }

    fun onDown(time: Long, position: Offset, near: Float) {
        secondTap = lastTapTime > 0L &&
            time - lastTapTime <= base.doubleTapTimeoutMillis &&
            (position - lastTapPosition).getDistance() <= near
        downTime = time
        downPosition = position
        lastTapTime = 0L
    }

    fun onUp(time: Long, position: Offset) {
        // 短按、手指沒有移動，才算「第一下」
        val isTap = !secondTap &&
            time - downTime < base.longPressTimeoutMillis &&
            (position - downPosition).getDistance() <= base.touchSlop
        lastTapTime = if (isTap) time else 0L
        lastTapPosition = position
    }
}
