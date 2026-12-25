package com.mokuyueh.msgboxkeeper2026.ui

import android.annotation.SuppressLint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.material.color.utilities.Hct
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppSettings
import com.mokuyueh.msgboxkeeper2026.data.BackgroundStore
import com.mokuyueh.msgboxkeeper2026.data.LineThemeStore
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import com.mokuyueh.msgboxkeeper2026.ui.theme.Palettes
import com.mokuyueh.msgboxkeeper2026.ui.theme.Switch
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** 配色分頁 */
private const val KIND_WALL = 0
private const val KIND_BASIC = 1
private const val KIND_PICK = 2

/** 目前選中的是哪個分頁的第幾格（還沒選過時的預設：有動態顏色＝與系統相同，沒有＝紫） */
private fun AppSettings.selected(): Pair<Int, Int> = when {
    paletteKind == -1 -> if (Palettes.hasDynamic) KIND_WALL to 0 else KIND_BASIC to Palettes.BASIC_DEFAULT
    paletteKind == KIND_WALL && !Palettes.hasDynamic -> KIND_BASIC to Palettes.BASIC_DEFAULT
    else -> paletteKind to paletteIndex
}

/**
 * 1.4.0「主題與配色」頁：上方迷你聊天室預覽 → 調色盤開關與三個配色分頁
 * （桌布色彩／基本色彩／精選配色）→ 深色／淺色 → 聊天室背景 → 套用 LINE 主題。
 * 套用 LINE 主題時，配色與深色／淺色暫停（變灰），取消主題後恢復原本的選擇。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorsScreen(onBack: () -> Unit, onOpenLineThemes: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { SettingsRepository(context) }
    val loaded by remember { repo.settings.map<AppSettings, AppSettings?> { it } }.collectAsStateWithLifecycle(initialValue = null)
    val activeTheme by LineThemeStore.active.collectAsStateWithLifecycle()
    val themeVersion by LineThemeStore.version.collectAsStateWithLifecycle()
    val themeName = remember(activeTheme, themeVersion) {
        activeTheme?.let { LineThemeStore.get(context, it)?.displayName }
    }
    val bgVersion by BackgroundStore.version.collectAsStateWithLifecycle()
    val sharedBg = remember(bgVersion) { BackgroundStore.get(context, null) }
    var showBgEditor by remember { mutableStateOf(false) }
    val title = stringResource(R.string.colors_title)

    LargeTitleScaffold(
        title = title,
        topBar = { titleAlpha ->
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = themedTopBarColors(),
                title = { FadingTitle(title, titleAlpha) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.chat_back))
                    }
                }
            )
        }
    ) {
        val settings = loaded
        if (settings == null) {
            LoadingState()
            return@LargeTitleScaffold
        }
        val paused = activeTheme != null
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            ColorPreview(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

            if (paused) {
                Row(
                    Modifier
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        stringResource(R.string.palette_line_paused),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            // 1.4.6：套用過 LINE 主題後，可以直接在這裡開關，不用進主題頁
            val lastTheme = remember(activeTheme, themeVersion) { LineThemeStore.last(context) }
            if (lastTheme != null) {
                val setTheme: (Boolean) -> Unit = { on ->
                    com.mokuyueh.msgboxkeeper2026.ui.theme.ThemeImages.clear()
                    LineThemeStore.setActive(context, if (on) lastTheme.key else null)
                }
                BlockGroup {
                    BlockItem(
                        modifier = Modifier.clickable { setTheme(!paused) },
                        headlineContent = { Text(stringResource(R.string.line_theme_switch)) },
                        supportingContent = { Text(lastTheme.displayName) },
                        trailingContent = { Switch(checked = paused, onCheckedChange = setTheme) }
                    )
                }
            }

            Column(Modifier.alpha(if (paused) 0.38f else 1f)) {
                PaletteCard(settings, enabled = !paused, repo = repo)

                // 深色／淺色／黑色
                BlockHeader(stringResource(R.string.palette_mode_title), Modifier.padding(bottom = 4.dp))
                PillGroup(
                    labels = listOf(
                        stringResource(R.string.theme_system),
                        stringResource(R.string.theme_light),
                        stringResource(R.string.theme_dark),
                        stringResource(R.string.theme_black)
                    ),
                    selected = settings.themeMode.coerceIn(0, 3),
                    enabled = !paused,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) { scope.launch { repo.setThemeMode(it) } }
            }

            Spacer(Modifier.height(16.dp))
            BlockGroup {
                BlockItem(
                    modifier = Modifier.settingHighlight("background").clickable { showBgEditor = true },
                    leadingContent = { Icon(Icons.Filled.Wallpaper, null, tint = MaterialTheme.colorScheme.primary) },
                    headlineContent = { Text(stringResource(R.string.bg_shared_title)) },
                    supportingContent = {
                        Text(stringResource(if (sharedBg != null) R.string.bg_status_set else R.string.bg_status_none))
                    },
                    trailingContent = { BlockArrow() }
                )
                BlockItem(
                    modifier = Modifier.settingHighlight("line_theme").clickable { onOpenLineThemes() },
                    leadingContent = { Icon(Icons.Filled.FormatPaint, null, tint = MaterialTheme.colorScheme.primary) },
                    headlineContent = { Text(stringResource(R.string.line_theme_row)) },
                    supportingContent = { Text(themeName ?: stringResource(R.string.line_theme_none)) },
                    trailingContent = { BlockArrow() }
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    SubPage(showBgEditor, stringResource(R.string.bg_shared_title), { showBgEditor = false }) {
        BlockGroup(dividers = false) { BackgroundEditorBody(null, Modifier.padding(16.dp)) }
    }
}

/** 迷你聊天室預覽：好友訊息＋未讀數字（輔色）、自己的訊息（主色）、底部分頁列 */
@Composable
private fun ColorPreview(modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = BlockShape,
        color = blockColor()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(c.primaryContainer))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.palette_preview_received),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurface,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.surfaceContainerLowest)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "3",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.onTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(c.tertiary)
                        .widthIn(min = 22.dp)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    stringResource(R.string.palette_preview_sent),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.primary)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.surfaceContainerHigh)
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val icons = listOf(Icons.Filled.Home, Icons.AutoMirrored.Filled.Chat, Icons.Filled.Bookmark, Icons.Filled.Notifications, Icons.Filled.Settings)
                icons.forEachIndexed { i, icon ->
                    if (i == 1) {
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(c.secondaryContainer).padding(horizontal = 14.dp, vertical = 3.dp)
                        ) { Icon(icon, null, Modifier.size(18.dp), tint = c.onSecondaryContainer) }
                    } else {
                        Icon(icon, null, Modifier.size(18.dp), tint = c.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** 調色盤卡片：總開關＋三個分頁＋色塊（＋自訂顏色） */
@SuppressLint("RestrictedApi")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaletteCard(settings: AppSettings, enabled: Boolean, repo: SettingsRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val (selKind, selIndex) = settings.selected()
    val kinds = buildList { if (Palettes.hasDynamic) add(KIND_WALL); add(KIND_BASIC); add(KIND_PICK) }
    var tab by rememberSaveable { mutableIntStateOf(if (selKind in kinds) selKind else KIND_BASIC) }
    val wallPairs = remember { Palettes.wallpaperPairs(context) }
    val systemColors = remember {
        if (Palettes.hasDynamic) dynamicLightColorScheme(context).let { it.primary.toArgb() to it.tertiary.toArgb() } else null
    }
    val basicNames = stringArrayResource(R.array.palette_basic_names)
    val pickNames = stringArrayResource(R.array.palette_pick_names)
    val canPick = enabled && settings.paletteOn

    Surface(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
        shape = BlockShape,
        color = blockColor()
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            // 調色盤總開關
            Row(
                Modifier
                    .settingHighlight("palette")
                    .fillMaxWidth()
                    .clickable(enabled = enabled) { scope.launch { repo.setPaletteOn(!settings.paletteOn) } }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.palette_switch), style = MaterialTheme.typography.titleMedium)
                    if (!settings.paletteOn) {
                        Text(
                            stringResource(R.string.palette_off_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = settings.paletteOn,
                    enabled = enabled,
                    onCheckedChange = { scope.launch { repo.setPaletteOn(it) } }
                )
            }

            Column(Modifier.alpha(if (settings.paletteOn) 1f else 0.38f)) {
                // 三個分頁
                PillGroup(
                    labels = kinds.map {
                        stringResource(
                            when (it) {
                                KIND_WALL -> R.string.palette_tab_wallpaper
                                KIND_BASIC -> R.string.palette_tab_basic
                                else -> R.string.palette_tab_picks
                            }
                        )
                    },
                    selected = kinds.indexOf(tab).coerceAtLeast(0),
                    enabled = canPick,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    tonal = true
                ) { tab = kinds[it] }

                // 色塊
                FlowRow(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    fun isSel(i: Int) = selKind == tab && selIndex == i
                    when (tab) {
                        KIND_WALL -> {
                            val sys = systemColors
                            if (sys != null) {
                                Swatch(sys.first, sys.second, isSel(0), canPick, stringResource(R.string.palette_system)) {
                                    scope.launch { repo.setPalette(KIND_WALL, 0, 0, 0) }
                                }
                            }
                            wallPairs.forEachIndexed { i, (p, a) ->
                                Swatch(p, if (a == 0) p else a, isSel(i + 1), canPick, stringResource(R.string.palette_tab_wallpaper) + " " + (i + 1)) {
                                    scope.launch { repo.setPalette(KIND_WALL, i + 1, p, a) }
                                }
                            }
                        }
                        KIND_BASIC -> {
                            Palettes.BASIC.forEachIndexed { i, color ->
                                Swatch(color, color, isSel(i), canPick, basicNames.getOrElse(i) { "" }) {
                                    scope.launch { repo.setPalette(KIND_BASIC, i, color, 0) }
                                }
                            }
                            RainbowSwatch(isSel(Palettes.CUSTOM_INDEX), canPick, stringResource(R.string.palette_custom)) {
                                scope.launch {
                                    repo.setCustomColors(settings.customPrimary, settings.customAccent, Palettes.CUSTOM_INDEX)
                                }
                            }
                        }
                        else -> {
                            Palettes.PICKS.forEachIndexed { i, (p, a) ->
                                Swatch(p, a, isSel(i), canPick, pickNames.getOrElse(i) { "" }) {
                                    scope.launch { repo.setPalette(KIND_PICK, i, p, a) }
                                }
                            }
                        }
                    }
                }

                // 色塊下方的說明
                val note = when {
                    tab == KIND_WALL && selKind == KIND_WALL && selIndex == 0 -> stringResource(R.string.palette_system_desc)
                    tab == KIND_WALL && wallPairs.isEmpty() -> stringResource(R.string.palette_wallpaper_none)
                    tab == KIND_WALL -> stringResource(R.string.palette_wallpaper_desc)
                    tab == KIND_BASIC && selKind == KIND_BASIC -> if (selIndex == Palettes.CUSTOM_INDEX) stringResource(R.string.palette_custom) else basicNames.getOrElse(selIndex) { "" }
                    tab == KIND_PICK && selKind == KIND_PICK -> pickNames.getOrElse(selIndex) { "" }
                    else -> ""
                }
                if (note.isNotEmpty()) {
                    Text(
                        note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                if (tab == KIND_BASIC && selKind == KIND_BASIC && selIndex == Palettes.CUSTOM_INDEX) {
                    CustomColorEditor(settings, canPick, repo)
                }
            }
        }
    }
}

/** 自訂：分別調整主色與輔色（色相滑桿＋色碼輸入），輔色可選自動搭配 */
@SuppressLint("RestrictedApi")
@Composable
private fun CustomColorEditor(settings: AppSettings, enabled: Boolean, repo: SettingsRepository) {
    val scope = rememberCoroutineScope()
    var editAccent by rememberSaveable { mutableStateOf(false) }
    val autoAccent = settings.customAccent == 0
    val current = if (editAccent && !autoAccent) settings.customAccent else settings.customPrimary
    val shownColor = if (editAccent && autoAccent) settings.customPrimary else current
    var hue by remember(editAccent, current) { mutableFloatStateOf(Hct.fromInt(shownColor).hue.toFloat()) }
    var hex by remember(editAccent, current) { mutableStateOf(toHex(shownColor)) }
    var hexError by remember { mutableStateOf(false) }

    fun save(color: Int) {
        scope.launch {
            if (editAccent) repo.setCustomColors(settings.customPrimary, color, Palettes.CUSTOM_INDEX)
            else repo.setCustomColors(color, settings.customAccent, Palettes.CUSTOM_INDEX)
        }
    }

    Column(
        Modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(12.dp)
    ) {
        PillGroup(
            labels = listOf(stringResource(R.string.palette_primary), stringResource(R.string.palette_accent)),
            selected = if (editAccent) 1 else 0,
            enabled = enabled
        ) { editAccent = it == 1 }

        if (editAccent) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled) {
                        save(if (autoAccent) settings.customPrimary else 0)
                    }
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = autoAccent, enabled = enabled, onCheckedChange = { on ->
                    save(if (on) 0 else settings.customPrimary)
                })
                Text(stringResource(R.string.palette_accent_auto), style = MaterialTheme.typography.bodyMedium)
            }
        }

        val sliderOn = enabled && !(editAccent && autoAccent)
        Column(Modifier.alpha(if (sliderOn) 1f else 0.38f)) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.palette_hue), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // 色相彩虹條
            Canvas(Modifier.fillMaxWidth().height(10.dp).padding(horizontal = 10.dp).clip(RoundedCornerShape(5.dp))) {
                val stops = (0..12).map { Color(Hct.from(it * 30.0, 48.0, 55.0).toInt()) }
                drawRect(Brush.horizontalGradient(stops), Offset.Zero, Size(size.width, size.height))
            }
            Slider(
                value = hue,
                onValueChange = {
                    hue = it
                    hex = toHex(hueColor(it))
                    hexError = false
                },
                onValueChangeFinished = { save(hueColor(hue)) },
                valueRange = 0f..359f,
                enabled = sliderOn,
                colors = SliderDefaults.colors(
                    thumbColor = Color(hueColor(hue)),
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent
                )
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                DoubleTapSelect(Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { hex = it.take(7); hexError = false },
                        enabled = sliderOn,
                        singleLine = true,
                        label = { Text(stringResource(R.string.palette_hex)) },
                        isError = hexError,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Ascii),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.width(8.dp))
                TextButton(enabled = sliderOn, onClick = {
                    val c = parseHex(hex)
                    if (c == null) hexError = true else {
                        hexError = false
                        hue = Hct.fromInt(c).hue.toFloat()
                        save(c)
                    }
                }) { Text(stringResource(R.string.palette_hex_apply)) }
            }
            if (hexError) {
                Text(
                    stringResource(R.string.palette_hex_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

/** 從色相做出一個鮮豔、深淺適中的顏色 */
@SuppressLint("RestrictedApi")
private fun hueColor(hue: Float): Int = Hct.from(hue.toDouble(), 48.0, 50.0).toInt()

private fun toHex(c: Int) = "#%06X".format(c and 0xFFFFFF)

private fun parseHex(text: String): Int? {
    val t = text.trim().removePrefix("#")
    if (t.length != 6 || !t.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
    return (0xFF000000.toInt()) or t.toInt(16)
}

/** 圓形色塊：主色與輔色斜切兩半（相同就是單色），選中時外圈加框 */
@Composable
private fun Swatch(primary: Int, accent: Int, selected: Boolean, enabled: Boolean, label: String, onClick: () -> Unit) {
    val ring = MaterialTheme.colorScheme.onSurface
    Box(
        Modifier
            .size(48.dp)
            .then(if (selected) Modifier.border(2.5.dp, ring, CircleShape) else Modifier)
            .padding(5.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.RadioButton, onClickLabel = label, onClick = onClick)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(Color(primary), 135f, 180f, useCenter = true)
            drawArc(Color(accent), -45f, 180f, useCenter = true)
        }
    }
}

/** 「自訂」色塊：彩虹圓 */
@SuppressLint("RestrictedApi")
@Composable
private fun RainbowSwatch(selected: Boolean, enabled: Boolean, label: String, onClick: () -> Unit) {
    val ring = MaterialTheme.colorScheme.onSurface
    Box(
        Modifier
            .size(48.dp)
            .then(if (selected) Modifier.border(2.5.dp, ring, CircleShape) else Modifier)
            .padding(5.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.RadioButton, onClickLabel = label, onClick = onClick)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stops = (0..12).map { Color(Hct.from(it * 30.0, 60.0, 60.0).toInt()) }
            drawCircle(Brush.sweepGradient(stops))
        }
    }
}

/** 一排膠囊按鈕（分頁、深色／淺色、主色／輔色；1.4.1 字體大小與螢幕縮放頁也用），選中的那個填滿顏色 */
@Composable
internal fun PillGroup(
    labels: List<String>,
    selected: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    tonal: Boolean = false,
    onSelect: (Int) -> Unit
) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(if (tonal) c.surfaceContainerHighest else c.surfaceContainer)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            val bg = when {
                !on -> Color.Transparent
                tonal -> c.surface
                else -> c.primary
            }
            val fg = when {
                !on -> c.onSurfaceVariant
                tonal -> c.onSurface
                else -> c.onPrimary
            }
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .clickable(enabled = enabled, role = Role.Tab) { onSelect(i) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1, textAlign = TextAlign.Center)
            }
        }
    }
}

/** 設定頁「主題與配色」下方的小字：目前的配色 */
@Composable
fun colorsSummary(settings: AppSettings, lineThemeName: String?): String {
    if (lineThemeName != null) return stringResource(R.string.line_theme_using, lineThemeName)
    if (!settings.paletteOn) return stringResource(R.string.palette_summary_off)
    val (kind, index) = settings.selected()
    return when (kind) {
        KIND_WALL -> if (index == 0) stringResource(R.string.palette_system) else stringResource(R.string.palette_tab_wallpaper) + " " + index
        KIND_BASIC -> if (index == Palettes.CUSTOM_INDEX) stringResource(R.string.palette_custom)
            else stringArrayResource(R.array.palette_basic_names).getOrElse(index) { "" }
        else -> stringArrayResource(R.array.palette_pick_names).getOrElse(index) { "" }
    }
}
