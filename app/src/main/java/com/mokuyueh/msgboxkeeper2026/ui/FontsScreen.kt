package com.mokuyueh.msgboxkeeper2026.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppSettings
import com.mokuyueh.msgboxkeeper2026.data.FontStore
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import com.mokuyueh.msgboxkeeper2026.ui.theme.Switch
import com.mokuyueh.msgboxkeeper2026.ui.theme.TextScope
import com.mokuyueh.msgboxkeeper2026.ui.theme.rememberAppFont
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 4911464 → 「4.9 MB」、22220806 → 「22 MB」 */
private fun megabytes(size: Long): String {
    val mb = size / 1_000_000.0
    return if (mb < 10) "%.1f MB".format(java.util.Locale.US, mb) else "${mb.roundToInt()} MB"
}

/** 目前使用的字型名稱（系統預設、下載的或匯入的） */
@Composable
internal fun fontName(id: String): String {
    val context = LocalContext.current
    val revision by FontStore.revision.collectAsStateWithLifecycle()
    val name = remember(id, revision, context) { if (id.isEmpty()) null else FontStore.nameOf(context, id) }
    return name ?: stringResource(R.string.font_system)
}

/**
 * 1.4.3「字型樣式」頁（V1～V5）：
 * 切換開關（應用程式｜聊天室）→ 預覽 → 聊天室一併套用 → 字型名單 → 我的字型、匯入 → 授權說明
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { SettingsRepository(context) }
    val loaded by remember { repo.settings.map<AppSettings, AppSettings?> { it } }.collectAsStateWithLifecycle(initialValue = null)
    val progress by FontStore.progress.collectAsStateWithLifecycle()
    val revision by FontStore.revision.collectAsStateWithLifecycle()
    val error by FontStore.error.collectAsStateWithLifecycle()
    // 預覽：0 應用程式、1 聊天室（只換預覽，不影響設定）
    var preview by rememberSaveable { mutableIntStateOf(0) }
    var askDownload by remember { mutableStateOf<FontStore.Entry?>(null) }
    var askDelete by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showLicense by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { FontStore.importFont(context, uri) }
    }
    val title = stringResource(R.string.font_title)

    LaunchedEffect(error) {
        val e = error ?: return@LaunchedEffect
        val msg = when (e) {
            FontStore.Error.NETWORK -> R.string.font_err_network
            FontStore.Error.SPACE -> R.string.font_err_space
            FontStore.Error.BROKEN -> R.string.font_err_broken
            FontStore.Error.NOT_FONT -> R.string.font_err_not_font
            FontStore.Error.TOO_BIG -> R.string.font_err_too_big
        }
        Toast.makeText(context, context.getString(msg), Toast.LENGTH_LONG).show()
        FontStore.clearError()
    }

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
        val family = rememberAppFont(settings.fontId)
        // 檔案不在時實際用的是系統預設，名單也標在系統預設
        val current = if (family == null) "" else settings.fontId
        val ready = remember(revision) { FontStore.catalog.filter { FontStore.isReady(context, it) }.map { it.id }.toSet() }
        // 1.4.6：名單只列出適合目前語言的字型；其他語言下載過的另外列在下面，可以刪除
        val config = LocalConfiguration.current
        val lang = remember(config) { FontStore.lang(context) }
        val fonts = remember(lang) { FontStore.catalog.filter { lang in it.langs } }
        val others = FontStore.catalog.filter { lang !in it.langs && it.id in ready }
        val mine = remember(revision) { FontStore.imported(context) }
        // 1.4.6.1：勾過「不再顯示」就直接下載
        fun startDownload(e: FontStore.Entry) {
            if (Tips.seen(context, Tips.FONT_DOWNLOAD)) FontStore.download(context, e) else askDownload = e
        }
        fun pick(id: String) { scope.launch { repo.setFontId(id) } }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            PillGroup(
                labels = listOf(stringResource(R.string.display_app), stringResource(R.string.display_chat)),
                selected = preview,
                enabled = true,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            ) { preview = it }
            Surface(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .height(280.dp),
                shape = BlockShape,
                color = blockColor()
            ) {
                val chat = preview == 1
                TextScope(
                    scale = SettingsRepository.fontScale(if (chat) settings.fontChat else settings.fontApp),
                    bold = if (chat) settings.boldChat else settings.boldApp,
                    zoom = SettingsRepository.zoomScale(settings.zoom),
                    family = if (chat && !settings.fontInChat) null else family
                ) {
                    if (chat) ChatPreview() else AppPreview(showTabs = false)
                }
            }

            // V4：聊天室一併套用；切換時預覽跟著換到聊天室，直接看到差別
            fun setInChat(on: Boolean) {
                preview = 1
                scope.launch { repo.setFontInChat(on) }
            }
            BlockGroup {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Switch) { setInChat(!settings.fontInChat) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.font_in_chat), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.font_in_chat_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(checked = settings.fontInChat, onCheckedChange = { setInChat(it) })
                }
            }

            BlockHeader(stringResource(R.string.font_list))
            BlockGroup {
                FontRow(
                    selected = current.isEmpty(),
                    title = { Text(stringResource(R.string.font_system), style = MaterialTheme.typography.titleMedium) },
                    desc = stringResource(R.string.font_system_desc),
                    onClick = { pick("") }
                )
                fonts.forEach { e ->
                    val p = progress[e.id]
                    val has = e.id in ready
                    val name = stringResource(e.nameRes)
                    val size = megabytes(e.totalSize)
                    FontRow(
                        selected = current == e.id,
                        title = {
                            Icon(
                                painterResource(e.sampleRes),
                                contentDescription = name,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        desc = when {
                            p != null -> stringResource(R.string.font_downloading, (p * 100).roundToInt())
                            has -> stringResource(R.string.font_desc_ready, stringResource(e.descRes), size)
                            else -> stringResource(R.string.font_desc_size, stringResource(e.descRes), size)
                        },
                        progress = p,
                        action = stringResource(
                            when {
                                p != null -> R.string.cancel
                                has -> R.string.font_delete
                                else -> R.string.font_download
                            }
                        ),
                        onAction = {
                            when {
                                p != null -> FontStore.cancel(e.id)
                                has -> askDelete = e.id to name
                                else -> startDownload(e)
                            }
                        },
                        onClick = { if (has) pick(e.id) else if (p == null) startDownload(e) }
                    )
                }
            }

            Text(
                stringResource(R.string.font_lang_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp)
            )

            if (others.isNotEmpty()) {
                BlockHeader(stringResource(R.string.font_other_lang))
                BlockGroup {
                    others.forEach { e ->
                        val name = stringResource(e.nameRes)
                        Row(
                            Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Icon(painterResource(e.sampleRes), contentDescription = name, tint = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    megabytes(e.totalSize),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { askDelete = e.id to name }) { Text(stringResource(R.string.font_delete)) }
                        }
                    }
                }
            }

            BlockHeader(stringResource(R.string.font_mine))
            BlockGroup {
                if (mine.isEmpty()) {
                    Text(
                        stringResource(R.string.font_mine_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                    )
                }
                mine.forEach { (id, name) ->
                    FontRow(
                        selected = current == id,
                        title = {
                            Text(
                                name,
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = rememberAppFont(id),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        desc = stringResource(R.string.font_imported),
                        action = stringResource(R.string.font_delete),
                        onAction = { askDelete = id to name },
                        onClick = { pick(id) }
                    )
                }
            }
            BlockGroup {
                Row(
                    Modifier
                        .fillMaxWidth()
                        // 各家檔案管理員對字型檔的類型標示不一，先全部列出，選了再檢查
                        .clickable { runCatching { picker.launch(arrayOf("*/*")) } }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(stringResource(R.string.font_import), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.font_import_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(
                stringResource(R.string.font_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp)
            )
            TextButton(onClick = { showLicense = true }, modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.font_license))
            }
        }
    }

    askDownload?.let { e ->
        var dontShow by remember(e.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { askDownload = null },
            title = { Text(stringResource(R.string.font_download_title, stringResource(e.nameRes))) },
            text = {
                Column {
                    Text(stringResource(R.string.font_download_msg, megabytes(e.totalSize)))
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth().clickable { dontShow = !dontShow },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = dontShow, onCheckedChange = { dontShow = it })
                        Text(stringResource(R.string.delay_intro_dont_show))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (dontShow) Tips.markSeen(context, Tips.FONT_DOWNLOAD)
                    askDownload = null
                    FontStore.download(context, e)
                }) {
                    Text(stringResource(R.string.font_download))
                }
            },
            dismissButton = { TextButton(onClick = { askDownload = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    askDelete?.let { (id, name) ->
        AlertDialog(
            onDismissRequest = { askDelete = null },
            title = { Text(stringResource(R.string.font_delete_title, name)) },
            text = { Text(stringResource(if (id.startsWith("my:")) R.string.font_delete_mine_msg else R.string.font_delete_msg)) },
            confirmButton = {
                TextButton(onClick = { askDelete = null; FontStore.delete(context, id) }) {
                    Text(stringResource(R.string.font_delete))
                }
            },
            dismissButton = { TextButton(onClick = { askDelete = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (showLicense) {
        fun openPage(url: String) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
        AlertDialog(
            onDismissRequest = { showLicense = false },
            title = { Text(stringResource(R.string.font_license)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.font_license_msg), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { openPage("https://openfontlicense.org") }) { Text("SIL Open Font License 1.1") }
                    FontStore.catalog.forEach { e ->
                        Column(Modifier.fillMaxWidth().clickable { openPage(e.source) }.padding(vertical = 8.dp)) {
                            Text(stringResource(e.nameRes), style = MaterialTheme.typography.titleSmall)
                            Text(e.credit, style = MaterialTheme.typography.bodySmall)
                            Text(e.source, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLicense = false }) { Text(stringResource(R.string.close)) } }
        )
    }
}

@Composable
private fun FontRow(
    selected: Boolean,
    title: @Composable () -> Unit,
    desc: String,
    progress: Float? = null,
    action: String? = null,
    onAction: () -> Unit = {},
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f)) {
            title()
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (progress != null) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }
        }
        if (action != null) TextButton(onClick = onAction) { Text(action) }
        else Spacer(Modifier.width(12.dp))
    }
}
