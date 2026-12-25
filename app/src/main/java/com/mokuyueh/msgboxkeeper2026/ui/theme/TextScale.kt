package com.mokuyueh.msgboxkeeper2026.ui.theme

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Typography
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.window.DialogProperties
import com.mokuyueh.msgboxkeeper2026.data.AppSettings
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository

/**
 * 1.4.1 字體大小與螢幕縮放（U1～U5）。
 * - appScale／chatScale：應用程式與聊天室各自的字體倍率（再乘上手機系統的字體大小）
 * - appBold／chatBold：應用程式與聊天室各自的粗體開關
 * - zoom：整個 App 的螢幕縮放，文字、圖示、間距一起放大縮小
 * - appFamily／chatFamily：選的字型（1.4.3；null＝系統預設）
 */
data class TextSpec(
    val appScale: Float = 1f,
    val chatScale: Float = 1f,
    val appBold: Boolean = false,
    val chatBold: Boolean = false,
    val zoom: Float = 1f,
    val appFamily: FontFamily? = null,
    val chatFamily: FontFamily? = null
)

fun AppSettings.textSpec(family: FontFamily?) = TextSpec(
    appScale = SettingsRepository.fontScale(fontApp),
    chatScale = SettingsRepository.fontScale(fontChat),
    appBold = boldApp,
    chatBold = boldChat,
    zoom = SettingsRepository.zoomScale(zoom),
    appFamily = family,
    chatFamily = if (fontInChat) family else null
)

/** 目前套用的字體大小、粗體與螢幕縮放 */
val LocalTextSpec = staticCompositionLocalOf { TextSpec() }

/** 手機原本的密度與系統字體大小（還沒乘上 App 的設定） */
val LocalSystemDensity = staticCompositionLocalOf<Density?> { null }

private val NormalType = Typography()
private val BoldType = NormalType.bold()

private fun Typography.bold() = mapAll { copy(fontWeight = FontWeight.Bold) }

private fun Typography.mapAll(change: TextStyle.() -> TextStyle): Typography {
    fun TextStyle.b() = change()
    return Typography(
        displayLarge = displayLarge.b(), displayMedium = displayMedium.b(), displaySmall = displaySmall.b(),
        headlineLarge = headlineLarge.b(), headlineMedium = headlineMedium.b(), headlineSmall = headlineSmall.b(),
        titleLarge = titleLarge.b(), titleMedium = titleMedium.b(), titleSmall = titleSmall.b(),
        bodyLarge = bodyLarge.b(), bodyMedium = bodyMedium.b(), bodySmall = bodySmall.b(),
        labelLarge = labelLarge.b(), labelMedium = labelMedium.b(), labelSmall = labelSmall.b()
    )
}

private val familyTypes = HashMap<Pair<Boolean, FontFamily>, Typography>()

fun typographyFor(bold: Boolean, family: FontFamily? = null): Typography {
    val base = if (bold) BoldType else NormalType
    if (family == null) return base
    return synchronized(familyTypes) {
        familyTypes.getOrPut(bold to family) { base.mapAll { copy(fontFamily = family) } }
    }
}

/** 用指定的字體倍率、粗體與縮放顯示內容（聊天室、設定頁的預覽） */
@Composable
fun TextScope(scale: Float, bold: Boolean, zoom: Float, family: FontFamily?, content: @Composable () -> Unit) {
    val base = LocalSystemDensity.current ?: LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(base.density * zoom, base.fontScale * scale)) {
        MaterialTheme(typography = typographyFor(bold, family), content = content)
    }
}

/**
 * 聊天室：改用「聊天室」的字體大小與粗體（U2、U4）。
 * 1.4.2 N19：只包在標題列與打字框之間的對話內容；標題列、打字框、選單與對話框都用「應用程式」的設定
 */
@Composable
fun ChatTextScope(content: @Composable () -> Unit) {
    val s = LocalTextSpec.current
    TextScope(s.chatScale, s.chatBold, s.zoom, s.chatFamily, content)
}

/** 「應用程式」的字體大小與縮放（從對話內容裡打開的選單、對話框也用這個） */
@Composable
internal fun appWindowDensity(): Density {
    val s = LocalTextSpec.current
    val base = LocalSystemDensity.current ?: return LocalDensity.current
    return Density(base.density * s.zoom, base.fontScale * s.appScale)
}

/** 「應用程式」的粗體與字型設定 */
@Composable
internal fun AppTypography(content: @Composable () -> Unit) {
    val s = LocalTextSpec.current
    MaterialTheme(typography = typographyFor(s.appBold, s.appFamily), content = content)
}

/** 導覽列的位置有限：字的實際大小有上限，避免分頁名稱被切掉 */
@Composable
fun NavTextScope(content: @Composable () -> Unit) {
    val d = LocalDensity.current
    val max = 1.3f / LocalTextSpec.current.zoom.coerceAtLeast(1f)
    CompositionLocalProvider(
        LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(max)),
        content = content
    )
}

/*
 * 對話框、底部面板是另外開的視窗，系統會把字體大小與縮放還原成手機原本的值；
 * 下面兩個跟原本的元件相同，只是把 App 的字體大小與縮放帶進視窗裡。
 * （AlertDialog 與 DropdownMenu 在 PopupColors.kt 一起處理）
 */

/** 與 Compose 的 Dialog 相同，字體大小與縮放跟著 App */
@Composable
fun Dialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit
) {
    val d = appWindowDensity()
    AppTypography {
        androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest, properties = properties) {
            CompositionLocalProvider(LocalDensity provides d, content = content)
        }
    }
}

/** 與 Material3 的 ModalBottomSheet 相同，字體大小與縮放跟著 App */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    content: @Composable ColumnScope.() -> Unit
) {
    val d = appWindowDensity()
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState
    ) {
        CompositionLocalProvider(LocalDensity provides d) { content() }
    }
}
