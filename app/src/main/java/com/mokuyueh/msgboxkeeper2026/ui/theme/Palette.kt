package com.mokuyueh.msgboxkeeper2026.ui.theme

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.TonalPalette
import com.mokuyueh.msgboxkeeper2026.data.AppSettings

/**
 * 1.4.0 主題與配色：內建配色與「從顏色算出整套配色」。
 *
 * 每組配色有兩個顏色：
 * - 主色：按鈕、自己的訊息泡泡、選中的分頁、標題文字
 * - 輔色：未讀數字、開關（Material 的 tertiary 色）
 * 用 Android 內建 Material 元件附的配色工具（Material Color Utilities）算出深淺不同的色階。
 */
object Palettes {
    /** 基本色彩：紅、橘、黃、萊姆、綠、青、藍、靛、紫、粉、棕、灰（輔色自動搭配） */
    val BASIC: List<Int> = listOf(
        0xFFE53935, 0xFFF57C00, 0xFFF9C80E, 0xFF9CB82B, 0xFF43A047, 0xFF00ACC1,
        0xFF1E88E5, 0xFF3F51B5, 0xFF7E57C2, 0xFFEC407A, 0xFF8D6E63, 0xFF78909C
    ).map { it.toInt() }

    /** 基本色彩裡「紫」的位置：Android 11 以下第一次使用時的預設（最接近以前的預設外觀） */
    const val BASIC_DEFAULT = 8

    /** 「自訂」在基本色彩的第幾格 */
    val CUSTOM_INDEX get() = BASIC.size

    /** 精選配色：主色＋輔色 */
    val PICKS: List<Pair<Int, Int>> = listOf(
        0xFF06C755 to 0xFF29B6F6, // LINE 綠＋天空藍
        0xFFE1306C to 0xFFFF7043, // IG 桃紅＋珊瑚橘
        0xFF1E4E8C to 0xFFE0A800, // 深海藍＋芥末黃
        0xFF9575CD to 0xFFF48FB1, // 薰衣草＋櫻花粉
        0xFF7CB342 to 0xFF8D6E63, // 抹茶＋可可
        0xFF00A39A to 0xFFFF7F6B, // 品牌藍綠＋珊瑚
        0xFF546E7A to 0xFFC0CA33, // 石墨＋萊姆
        0xFF039BE5 to 0xFFD81B60  // 天空藍＋桃紅
    ).map { (a, b) -> a.toInt() to b.toInt() }

    /** 系統是否有「跟著桌布變色」（Android 12 以上） */
    val hasDynamic get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    /**
     * 桌布色彩：讀取桌布的主要顏色（最多三個），兩兩組成主色＋輔色。
     * 第 0 格「與系統相同」不在這個清單裡。
     */
    fun wallpaperPairs(context: Context): List<Pair<Int, Int>> {
        if (!hasDynamic) return emptyList()
        val colors = runCatching {
            WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        }.getOrNull() ?: return emptyList()
        val list = listOfNotNull(colors.primaryColor, colors.secondaryColor, colors.tertiaryColor)
            .map { it.toArgb() }
            .distinct()
        if (list.isEmpty()) return emptyList()
        if (list.size == 1) return listOf(list[0] to 0)
        val pairs = mutableListOf(list[0] to list[1])
        if (list.size >= 3) {
            pairs += list[1] to list[2]
            pairs += list[2] to list[0]
        } else {
            pairs += list[1] to list[0]
        }
        return pairs
    }
}

/** 目前要套用的配色 */
data class ColorSpec(
    /** false＝調色盤關閉，只用黑灰白 */
    val on: Boolean = true,
    /** true＝與系統相同（Android 12 以上的動態顏色） */
    val system: Boolean = false,
    val primary: Int = Palettes.BASIC[Palettes.BASIC_DEFAULT],
    /** 0＝自動搭配 */
    val accent: Int = 0,
    /** 黑色模式（深色＋全黑背景） */
    val black: Boolean = false
)

/** 從設定換算出要套用的配色 */
fun AppSettings.colorSpec(): ColorSpec {
    val black = themeMode == 3
    val useSystem = Palettes.hasDynamic && (paletteKind == -1 || (paletteKind == 0 && paletteIndex == 0))
    return when {
        useSystem -> ColorSpec(on = paletteOn, system = true, black = black)
        paletteKind == -1 || seedPrimary == 0 ->
            ColorSpec(on = paletteOn, primary = Palettes.BASIC[Palettes.BASIC_DEFAULT], black = black)
        else -> ColorSpec(on = paletteOn, primary = seedPrimary, accent = seedAccent, black = black)
    }
}

/** 由主色（與輔色）算出整套配色 */
@SuppressLint("RestrictedApi")
fun seedColorScheme(primary: Int, accent: Int, dark: Boolean): ColorScheme {
    val hct = Hct.fromInt(primary)
    val hue = hct.hue
    val chroma = hct.chroma
    // 灰色系保持低彩度；其他顏色保留原本的鮮豔程度（不會太淡也不會刺眼）
    val pc = if (chroma < 20.0) chroma else chroma.coerceIn(36.0, 60.0)
    val p = TonalPalette.fromHueAndChroma(hue, pc)
    val s = TonalPalette.fromHueAndChroma(hue, minOf(pc / 3.0, 16.0))
    val t = if (accent == 0) {
        TonalPalette.fromHueAndChroma((hue + 60.0) % 360.0, if (pc < 20.0) pc else 28.0)
    } else {
        val a = Hct.fromInt(accent)
        TonalPalette.fromHueAndChroma(a.hue, if (a.chroma < 20.0) a.chroma else a.chroma.coerceIn(32.0, 60.0))
    }
    val n = TonalPalette.fromHueAndChroma(hue, minOf(pc / 12.0, 6.0))
    val nv = TonalPalette.fromHueAndChroma(hue, minOf(pc / 6.0, 8.0))
    return tonesToScheme(p, s, t, n, nv, dark, mono = false)
}

/** 調色盤關閉：只有黑、灰、白 */
@SuppressLint("RestrictedApi")
fun monochromeColorScheme(dark: Boolean): ColorScheme {
    val g = TonalPalette.fromHueAndChroma(0.0, 0.0)
    return tonesToScheme(g, g, g, g, g, dark, mono = true)
}

@SuppressLint("RestrictedApi")
private fun tonesToScheme(
    p: TonalPalette, s: TonalPalette, t: TonalPalette, n: TonalPalette, nv: TonalPalette,
    dark: Boolean, mono: Boolean
): ColorScheme {
    fun TonalPalette.c(tone: Int) = Color(this.tone(tone))
    return if (!dark) {
        lightColorScheme(
            primary = p.c(if (mono) 20 else 40),
            onPrimary = p.c(100),
            primaryContainer = p.c(90),
            onPrimaryContainer = p.c(10),
            inversePrimary = p.c(80),
            secondary = s.c(40),
            onSecondary = s.c(100),
            secondaryContainer = s.c(90),
            onSecondaryContainer = s.c(10),
            tertiary = t.c(if (mono) 30 else 40),
            onTertiary = t.c(100),
            tertiaryContainer = t.c(90),
            onTertiaryContainer = t.c(10),
            background = n.c(98),
            onBackground = n.c(10),
            surface = n.c(98),
            onSurface = n.c(10),
            surfaceVariant = nv.c(90),
            onSurfaceVariant = nv.c(30),
            surfaceTint = p.c(40),
            inverseSurface = n.c(20),
            inverseOnSurface = n.c(95),
            outline = nv.c(50),
            outlineVariant = nv.c(80),
            scrim = Color.Black,
            surfaceBright = n.c(98),
            surfaceDim = n.c(87),
            surfaceContainerLowest = n.c(100),
            surfaceContainerLow = n.c(96),
            surfaceContainer = n.c(94),
            surfaceContainerHigh = n.c(92),
            surfaceContainerHighest = n.c(90)
        )
    } else {
        darkColorScheme(
            primary = p.c(if (mono) 90 else 80),
            onPrimary = p.c(if (mono) 10 else 20),
            primaryContainer = p.c(30),
            onPrimaryContainer = p.c(90),
            inversePrimary = p.c(40),
            secondary = s.c(80),
            onSecondary = s.c(20),
            secondaryContainer = s.c(30),
            onSecondaryContainer = s.c(90),
            tertiary = t.c(80),
            onTertiary = t.c(20),
            tertiaryContainer = t.c(30),
            onTertiaryContainer = t.c(90),
            background = n.c(6),
            onBackground = n.c(90),
            surface = n.c(6),
            onSurface = n.c(90),
            surfaceVariant = nv.c(30),
            onSurfaceVariant = nv.c(80),
            surfaceTint = p.c(80),
            inverseSurface = n.c(90),
            inverseOnSurface = n.c(20),
            outline = nv.c(60),
            outlineVariant = nv.c(30),
            scrim = Color.Black,
            surfaceBright = n.c(24),
            surfaceDim = n.c(6),
            surfaceContainerLowest = n.c(4),
            surfaceContainerLow = n.c(10),
            surfaceContainer = n.c(12),
            surfaceContainerHigh = n.c(17),
            surfaceContainerHighest = n.c(22)
        )
    }
}

/** 黑色模式：背景改成全黑，卡片、選單只比黑色亮一點點 */
fun ColorScheme.toBlack(): ColorScheme {
    fun dim(c: Color, f: Float) = lerp(Color.Black, c, f)
    return copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = dim(surfaceContainerLow, 0.45f),
        surfaceContainer = dim(surfaceContainer, 0.55f),
        surfaceContainerHigh = dim(surfaceContainerHigh, 0.65f),
        surfaceContainerHighest = dim(surfaceContainerHighest, 0.75f),
        surfaceVariant = dim(surfaceVariant, 0.8f)
    )
}
