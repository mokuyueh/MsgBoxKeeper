package com.mokuyueh.msgboxkeeper2026.ui.theme

import android.os.Build
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/**
 * 跳出的視窗與選單（對話框 Dialog、下拉選單 Dropdown menu）：套用 LINE 主題時一律改用「預設樣式」的
 * Material Design 淺色配色，不跟著主題變色，避免像「淺底白字」這種看不清楚的組合。
 * 沒有套用主題時不做任何事。
 */
@Composable
fun PopupColors(content: @Composable () -> Unit) {
    if (LocalLineTheme.current == null) {
        content()
        return
    }
    val context = LocalContext.current
    val scheme = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamicLightColorScheme(context) else lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme) {
        // 視窗裡用不到主題的圖片與顏色
        CompositionLocalProvider(LocalLineTheme provides null) { content() }
    }
}

/** 與 Material3 的 AlertDialog 相同，只是套用主題時改用預設配色 */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    properties: DialogProperties = DialogProperties()
) {
    // 1.4.1：對話框是另外的視窗，把 App 的字體大小與縮放帶進去
    val d = appWindowDensity()
    fun scaled(c: (@Composable () -> Unit)?): (@Composable () -> Unit)? =
        c?.let { slot -> @Composable { CompositionLocalProvider(LocalDensity provides d, content = slot) } }
    PopupColors { AppTypography {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = { CompositionLocalProvider(LocalDensity provides d, content = confirmButton) },
            modifier = modifier,
            dismissButton = scaled(dismissButton),
            icon = scaled(icon),
            title = scaled(title),
            text = scaled(text),
            properties = properties
        )
    } }
}

/** 與 Material3 的 DropdownMenu 相同，只是套用主題時改用預設配色 */
@Composable
fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val d = appWindowDensity()
    PopupColors { AppTypography {
        androidx.compose.material3.DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            offset = offset
        ) {
            CompositionLocalProvider(LocalDensity provides d) { content() }
        }
    } }
}
