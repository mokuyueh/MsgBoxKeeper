package com.mokuyueh.msgboxkeeper2026.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 開關（Switch）：打開時用配色的「輔色」（1.4.0）。
 * 套用 LINE 主題時照原本的樣式（主題沒有輔色）。
 */
@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val c = MaterialTheme.colorScheme
    val colors = if (LocalLineTheme.current != null) SwitchDefaults.colors() else SwitchDefaults.colors(
        checkedThumbColor = c.onTertiary,
        checkedTrackColor = c.tertiary,
        checkedIconColor = c.onTertiaryContainer
    )
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = colors
    )
}
