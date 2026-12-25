package com.mokuyueh.msgboxkeeper2026.ui.theme

import android.os.Build
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Material Design 3 外觀。
 * 配色照「主題與配色」頁的選擇（spec）：與系統相同（Android 12 以上的動態顏色）、選的主色／輔色，
 * 或調色盤關閉時的黑灰白；黑色模式再把背景換成全黑。text 是「字體大小與螢幕縮放」頁的設定。
 */
@Composable
fun MsgBoxTheme(
    darkTheme: Boolean,
    text: TextSpec = TextSpec(),
    /** 套用中的 LINE 主題（實驗功能）；有的話配色改用主題的顏色，並固定為淺色 */
    lineTheme: LineThemeData? = null,
    spec: ColorSpec = ColorSpec(system = true),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colors = if (lineTheme != null) lineThemeColors(lineTheme) else remember(spec, darkTheme, context) {
        val base = when {
            !spec.on -> monochromeColorScheme(darkTheme)
            spec.system && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            else -> runCatching { seedColorScheme(spec.primary, spec.accent, darkTheme) }
                .getOrElse { if (darkTheme) darkColorScheme() else lightColorScheme() }
        }
        if (darkTheme && spec.black) base.toBlack() else base
    }

    val base = LocalDensity.current
    CompositionLocalProvider(
        LocalSystemDensity provides Density(base.density, base.fontScale),
        LocalTextSpec provides text,
        LocalDensity provides Density(base.density * text.zoom, base.fontScale * text.appScale),
        LocalLineTheme provides lineTheme
    ) {
        MaterialTheme(colorScheme = colors, typography = typographyFor(text.appBold, text.appFamily)) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                content()
            }
        }
    }
}

/** 從 LINE 主題換算出整個 APP 的配色（按鈕、背景、文字…） */
private fun lineThemeColors(t: LineThemeData): ColorScheme {
    val base = lightColorScheme()
    val bg = t.listBackground ?: base.background
    val onBg = t.listNameColor ?: base.onBackground
    val primary = t.positiveButton ?: t.floatingButton ?: base.primary
    fun mix(a: Color, b: Color, f: Float) = lerp(a, b, f)
    return base.copy(
        primary = primary,
        onPrimary = t.positiveButtonText ?: Color.White,
        primaryContainer = t.floatingButton ?: mix(bg, Color.White, 0.45f),
        onPrimaryContainer = t.floatingButtonIcon ?: onBg,
        secondaryContainer = t.newBackground ?: mix(bg, Color.White, 0.35f),
        onSecondaryContainer = onBg,
        tertiaryContainer = mix(bg, Color.White, 0.6f),
        onTertiaryContainer = onBg,
        background = bg,
        onBackground = onBg,
        surface = bg,
        onSurface = onBg,
        surfaceVariant = mix(bg, Color.White, 0.25f),
        onSurfaceVariant = t.listDescriptionColor ?: base.onSurfaceVariant,
        surfaceContainerLowest = mix(bg, Color.White, 0.5f),
        surfaceContainerLow = mix(bg, Color.White, 0.2f),
        surfaceContainer = mix(bg, Color.White, 0.3f),
        surfaceContainerHigh = mix(bg, Color.White, 0.4f),
        surfaceContainerHighest = mix(bg, Color.White, 0.5f),
        outline = t.dividerColor ?: base.outline,
        outlineVariant = t.dividerColor ?: base.outlineVariant
    )
}
