package com.mokuyueh.msgboxkeeper2026.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * 醒目顯示設定項（1.5.0.1，比照 Android「設定」的 highlighted preference）：
 * 從使用說明的「帶我去看」跳過來時，自動捲到要找的那一項並閃三下。
 */
object SettingHighlight {
    /** 等著要醒目顯示的項目；那一項開始顯示後就清掉 */
    val pending = MutableStateFlow<String?>(null)
}

/** 掛在設定項目上。key 對應 GuideTarget 裡 # 後面的名稱 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.settingHighlight(key: String): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val glow = remember { Animatable(0f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val color = MaterialTheme.colorScheme.primary
    // 上下多留一段空間，才不會貼在邊緣或被懸浮導覽列蓋住
    val margin = with(LocalDensity.current) { 120.dp.toPx() }
    LaunchedEffect(key) {
        SettingHighlight.pending.collect { wanted ->
            if (wanted != key) return@collect
            SettingHighlight.pending.value = null
            // 等換頁動畫結束再捲動
            delay(400)
            val s = size.toSize()
            requester.bringIntoView(Rect(0f, -margin, s.width, s.height + margin))
            repeat(3) {
                glow.animateTo(0.3f, tween(350))
                glow.animateTo(0f, tween(450))
            }
        }
    }
    return this
        .bringIntoViewRequester(requester)
        .onSizeChanged { size = it }
        .drawWithContent {
            drawContent()
            if (glow.value > 0f) drawRect(color, alpha = glow.value)
        }
}
