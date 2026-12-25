package com.mokuyueh.msgboxkeeper2026.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppSettings
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import com.mokuyueh.msgboxkeeper2026.ui.theme.LocalTextSpec
import com.mokuyueh.msgboxkeeper2026.ui.theme.Switch
import com.mokuyueh.msgboxkeeper2026.ui.theme.TextScope
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 1 → 「100%」、0.925 → 「92.5%」 */
private fun percent(scale: Float): String {
    val v = (scale * 1000).roundToInt()
    return if (v % 10 == 0) "${v / 10}%" else "${v / 10}.${v % 10}%"
}

/** 設定頁「字體大小與螢幕縮放」下方的小字：目前的大小 */
@Composable
fun displaySummary(settings: AppSettings): String = stringResource(
    R.string.display_summary,
    percent(SettingsRepository.fontScale(settings.fontApp)),
    percent(SettingsRepository.fontScale(settings.fontChat)),
    percent(SettingsRepository.zoomScale(settings.zoom))
)

/**
 * 1.4.1「字體大小與螢幕縮放」頁（U1～U5）：
 * 切換開關（字體大小｜螢幕縮放）→ 應用程式｜聊天室 → 預覽 → 粗體；調整的拉桿固定在最下方。
 * 拖動時只有預覽跟著變，放開手指才套用到整個 App。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisplayScreen(onBack: () -> Unit, onOpenFonts: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { SettingsRepository(context) }
    val loaded by remember { repo.settings.map<AppSettings, AppSettings?> { it } }.collectAsStateWithLifecycle(initialValue = null)
    // 0 字體大小、1 螢幕縮放
    var item by rememberSaveable { mutableIntStateOf(0) }
    // 0 應用程式、1 聊天室
    var target by rememberSaveable { mutableIntStateOf(0) }
    val title = stringResource(R.string.display_title)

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
        val isZoom = item == 1
        val isChat = !isZoom && target == 1
        val saved = when {
            isZoom -> settings.zoom
            isChat -> settings.fontChat
            else -> settings.fontApp
        }
        val scales = if (isZoom) SettingsRepository.ZOOM_SCALES else SettingsRepository.FONT_SCALES
        val default = if (isZoom) SettingsRepository.ZOOM_DEFAULT else SettingsRepository.FONT_DEFAULT
        val bold = if (isChat) settings.boldChat else settings.boldApp
        // 拖動中的刻度；切換項目或存好之後，回到儲存的值
        var step by remember(isZoom, isChat, saved) { mutableIntStateOf(saved.coerceIn(0, scales.lastIndex)) }

        fun commit(index: Int) {
            step = index
            scope.launch { if (isZoom) repo.setZoom(index) else repo.setFont(isChat, index) }
        }

        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp)
            ) {
                PillGroup(
                    labels = listOf(stringResource(R.string.display_font), stringResource(R.string.display_zoom)),
                    selected = item,
                    enabled = true,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) { item = it }
                if (!isZoom) {
                    PillGroup(
                        labels = listOf(stringResource(R.string.display_app), stringResource(R.string.display_chat)),
                        selected = target,
                        enabled = true,
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 4.dp),
                        tonal = true
                    ) { target = it }
                }

                // 預覽：高度固定，拖動時下面的內容不會跳動
                Surface(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .fillMaxWidth()
                        .height(280.dp),
                    shape = BlockShape,
                    color = blockColor()
                ) {
                    TextScope(
                        scale = SettingsRepository.fontScale(if (isZoom) settings.fontApp else step),
                        bold = bold,
                        zoom = SettingsRepository.zoomScale(if (isZoom) step else settings.zoom),
                        family = LocalTextSpec.current.let { if (isChat) it.chatFamily else it.appFamily }
                    ) {
                        if (isChat) ChatPreview() else AppPreview(showTabs = isZoom)
                    }
                }

                if (!isZoom) {
                    // U6／V1：字型樣式（1.4.3），點進去是獨立一頁
                    BlockGroup {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenFonts)
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.font_title),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                fontName(settings.fontId),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 160.dp)
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Switch) { scope.launch { repo.setBold(isChat, !bold) } }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.display_bold),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(checked = bold, onCheckedChange = { scope.launch { repo.setBold(isChat, it) } })
                        }
                    }
                }
                Text(
                    stringResource(if (isZoom) R.string.display_zoom_desc else R.string.display_font_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp)
                )
            }

            // 拉桿：固定在最下方
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(percent(scales[step]), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        TextButton(enabled = step != default, onClick = { commit(default) }) {
                            Text(stringResource(R.string.display_reset))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(enabled = step > 0, onClick = { commit(step - 1) }) {
                            Icon(
                                if (isZoom) Icons.Filled.Remove else Icons.Filled.FormatSize,
                                contentDescription = stringResource(R.string.display_smaller),
                                modifier = Modifier.size(if (isZoom) 24.dp else 18.dp)
                            )
                        }
                        Slider(
                            value = step.toFloat(),
                            onValueChange = { step = it.roundToInt().coerceIn(0, scales.lastIndex) },
                            onValueChangeFinished = { commit(step) },
                            valueRange = 0f..scales.lastIndex.toFloat(),
                            steps = scales.size - 2,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(enabled = step < scales.lastIndex, onClick = { commit(step + 1) }) {
                            Icon(
                                if (isZoom) Icons.Filled.Add else Icons.Filled.FormatSize,
                                contentDescription = stringResource(R.string.display_larger),
                                modifier = Modifier.size(if (isZoom) 24.dp else 28.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 預覽「應用程式」：訊息列表；調整螢幕縮放時多顯示一列分頁圖示 */
@Composable
internal fun AppPreview(showTabs: Boolean) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        if (showTabs) {
            Row(
                Modifier.fillMaxWidth().background(c.surfaceContainerHighest).padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val icons = listOf(
                    Icons.Filled.Home, Icons.AutoMirrored.Filled.Chat, Icons.Filled.Bookmark,
                    Icons.Filled.Notifications, Icons.Filled.Settings
                )
                icons.forEachIndexed { i, icon ->
                    Icon(icon, null, Modifier.size(24.dp), tint = if (i == 1) c.primary else c.onSurfaceVariant)
                }
            }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.nav_messages), style = MaterialTheme.typography.headlineSmall, color = c.onSurface)
            PreviewRow(stringResource(R.string.display_preview_friend), stringResource(R.string.display_preview_msg1), "09:41")
            PreviewRow(stringResource(R.string.display_preview_group), stringResource(R.string.display_preview_msg2), "08:30")
            PreviewRow(stringResource(R.string.display_preview_friend2), stringResource(R.string.display_preview_msg3), "07:15")
        }
    }
}

@Composable
private fun PreviewAvatar(size: Int) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.size(size.dp).clip(CircleShape).background(c.primaryContainer), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Person, null, Modifier.size((size * 0.6f).dp), tint = c.onPrimaryContainer)
    }
}

@Composable
private fun PreviewRow(name: String, message: String, time: String) {
    val c = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        PreviewAvatar(44)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text(time, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
    }
}

/** 預覽「聊天室」：好友與自己的訊息 */
@Composable
internal fun ChatPreview() {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row {
            PreviewAvatar(36)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(stringResource(R.string.display_preview_friend), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                PreviewBubble(stringResource(R.string.display_preview_msg1), mine = false)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            PreviewBubble(stringResource(R.string.display_preview_reply), mine = true)
        }
        Row {
            PreviewAvatar(36)
            Spacer(Modifier.width(8.dp))
            PreviewBubble(stringResource(R.string.display_preview_msg3), mine = false)
        }
    }
}

@Composable
private fun PreviewBubble(text: String, mine: Boolean) {
    val c = MaterialTheme.colorScheme
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = if (mine) c.onPrimary else c.onSurface,
        modifier = Modifier
            .widthIn(max = 240.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (mine) c.primary else c.surfaceContainerLowest)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}
