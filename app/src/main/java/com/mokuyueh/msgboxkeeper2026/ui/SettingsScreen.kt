package com.mokuyueh.msgboxkeeper2026.ui

import androidx.compose.material.icons.filled.PhotoLibrary
import com.mokuyueh.msgboxkeeper2026.ui.theme.themedTopBarColors
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import com.mokuyueh.msgboxkeeper2026.ui.theme.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokuyueh.msgboxkeeper2026.Permissions
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppDatabase
import com.mokuyueh.msgboxkeeper2026.data.AppSettings
import com.mokuyueh.msgboxkeeper2026.data.Instagram
import com.mokuyueh.msgboxkeeper2026.data.LineThemeStore
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import kotlinx.coroutines.launch

private enum class SettingsDialog { Language, Hidden, Delay }

private val LANGUAGE_TAGS = listOf("", "zh-TW", "zh-CN", "en", "ja", "ko", "th")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenColors: () -> Unit = {},
    onOpenDisplay: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenGuide: () -> Unit = {},
    onOpenNotiLogSettings: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenClear: () -> Unit = {},
    onOpenDevOptions: () -> Unit = {},
    onOpenLineAlbum: () -> Unit = {},
    onOpenAbout: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { SettingsRepository(context) }
    val dao = remember { AppDatabase.get(context).messageDao() }
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val permissions = rememberPermissionState()
    val requestPost = rememberNotificationPermissionRequester()

    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    val hiddenChats by remember { dao.observeConversations(1) }.collectAsStateWithLifecycle(initialValue = emptyList())

    val currentLanguage = remember { AppCompatDelegate.getApplicationLocales().toLanguageTags() }
    val languageIndex = when {
        currentLanguage.startsWith("zh") &&
            (currentLanguage.contains("CN") || currentLanguage.contains("Hans")) -> 2
        currentLanguage.startsWith("zh") -> 1
        currentLanguage.startsWith("en") -> 3
        currentLanguage.startsWith("ja") -> 4
        currentLanguage.startsWith("ko") -> 5
        currentLanguage.startsWith("th") -> 6
        else -> 0
    }
    val languageLabels = listOf(
        stringResource(R.string.lang_system),
        stringResource(R.string.lang_zh),
        stringResource(R.string.lang_zh_cn),
        stringResource(R.string.lang_en),
        stringResource(R.string.lang_ja),
        stringResource(R.string.lang_ko),
        stringResource(R.string.lang_th)
    )
    // Y6：下拉大標題「設定」，下方顯示目前版本號
    val versionLabel = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
    LargeTitleScaffold(
        title = stringResource(R.string.nav_settings),
        subtitle = stringResource(R.string.app_name) + " " + versionLabel,
        topBar = { titleAlpha ->
            TopAppBar(
                colors = themedTopBarColors(),
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = { FadingTitle(stringResource(R.string.nav_settings), titleAlpha) }
            )
        }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // ── 權限與背景執行（1.4.0 移到第一項）──
            SectionHeader(stringResource(R.string.settings_permissions))
            Column(Modifier.settingHighlight("permissions")) {
                PermissionItem(Icons.Filled.NotificationsActive, stringResource(R.string.perm_listener), permissions.listener) {
                    Permissions.openListenerSettings(context)
                }
                PermissionItem(Icons.Filled.Notifications, stringResource(R.string.perm_post), permissions.postNotifications) {
                    requestPost()
                }
                PermissionItem(Icons.Filled.BatteryFull, stringResource(R.string.perm_battery), permissions.battery) {
                    Permissions.openBatterySettings(context)
                }
            }

            // ── 介面與外觀：語言、字體大小與螢幕縮放、主題與配色 ──
            SectionHeader(stringResource(R.string.settings_appearance))
            SettingItem(Icons.Filled.Language, stringResource(R.string.settings_language), languageLabels[languageIndex]) {
                dialog = SettingsDialog.Language
            }
            SettingItem(Icons.Filled.FormatSize, stringResource(R.string.display_title), displaySummary(settings), Modifier.settingHighlight("display")) {
                onOpenDisplay()
            }
            // 主題與配色（深色／淺色、配色、聊天室背景、LINE 主題都在裡面）
            val activeTheme by LineThemeStore.active.collectAsStateWithLifecycle()
            val themeVersion by LineThemeStore.version.collectAsStateWithLifecycle()
            val themeName = remember(activeTheme, themeVersion) {
                activeTheme?.let { LineThemeStore.get(context, it)?.displayName }
            }
            SettingItem(
                Icons.Filled.Palette,
                stringResource(R.string.colors_title),
                colorsSummary(settings, themeName)
            ) { onOpenColors() }

            // ── 通知設定（1.4.6：都收進同一頁；1.4.6.1：跟「通知記錄」分開放）──
            SectionHeader(stringResource(R.string.settings_notifications))
            SettingItem(Icons.Filled.Notifications, stringResource(R.string.settings_notifications), stringResource(R.string.settings_notifications_desc)) {
                onOpenNotifications()
            }
            // ── 通知記錄（1.1.11 起是正式功能）──
            SectionHeader(stringResource(R.string.notilog_title))
            ListItem(
                modifier = Modifier.clickable { onOpenNotiLogSettings() },
                leadingContent = { Icon(painterResource(R.drawable.ic_notilog), contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.notilog_title)) },
                supportingContent = {
                    Text(
                        if (settings.notiLogEnabled) stringResource(R.string.notilog_status_on, settings.notiLogDays)
                        else stringResource(R.string.notilog_status_off)
                    )
                }
            )

            // ── 資料 ──
            SectionHeader(stringResource(R.string.settings_data))
            SettingItem(Icons.Filled.Restore, stringResource(R.string.notilog_backup_section), stringResource(R.string.settings_backup_desc)) {
                onOpenBackup()
            }
            SettingItem(
                Icons.Filled.VisibilityOff,
                stringResource(R.string.settings_hidden_chats),
                stringResource(R.string.settings_hidden_desc, hiddenChats.size)
            ) {
                dialog = SettingsDialog.Hidden
            }
            SettingItem(Icons.Filled.DeleteForever, stringResource(R.string.data_clear_title), stringResource(R.string.settings_clear_desc), Modifier.settingHighlight("clear")) {
                onOpenClear()
            }

            // ── 實驗室：還在試驗中的功能 ──
            SectionHeader(stringResource(R.string.settings_labs))
            ListItem(
                modifier = Modifier.settingHighlight("keep").clickable { scope.launch { repo.setKeepEnabled(!settings.keepOn) } },
                leadingContent = { Icon(Icons.Filled.Bookmark, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.nav_keep)) },
                supportingContent = { Text(stringResource(R.string.labs_keep_desc)) },
                trailingContent = {
                    Switch(
                        checked = settings.keepOn,
                        onCheckedChange = { checked -> scope.launch { repo.setKeepEnabled(checked) } }
                    )
                }
            )
            // LINE 聊天室相簿（透過 Shizuku）：點進去才是開關與設定
            ListItem(
                modifier = Modifier.clickable { onOpenLineAlbum() },
                leadingContent = { Icon(Icons.Filled.PhotoLibrary, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.la_title)) },
                supportingContent = {
                    Text(
                        stringResource(R.string.la_labs_desc) + "\n" +
                            stringResource(if (com.mokuyueh.msgboxkeeper2026.data.LineAlbum.enabled(context)) R.string.la_on else R.string.la_off)
                    )
                }
            )

            // 定時發送（1.4.6 從開發者選項移過來）：點進去是開關與說明
            SettingItem(
                Icons.Filled.Schedule,
                stringResource(R.string.delay_title),
                stringResource(R.string.delay_enable_desc) + "\n" + stringResource(if (settings.delayOn) R.string.la_on else R.string.la_off),
                Modifier.settingHighlight("delay")
            ) { dialog = SettingsDialog.Delay }
            // Instagram 私訊（1.4.6 從開發者選項移過來）
            val igOn by remember { Instagram.enabledFlow(context) }.collectAsStateWithLifecycle()
            ListItem(
                modifier = Modifier.settingHighlight("instagram").clickable { Instagram.setEnabled(context, !igOn) },
                leadingContent = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.ig_test_title)) },
                supportingContent = { Text(stringResource(R.string.ig_test_desc)) },
                trailingContent = { Switch(checked = igOn, onCheckedChange = { Instagram.setEnabled(context, it) }) }
            )

            // ── 關於 ──
            SectionHeader(stringResource(R.string.settings_about))
            SettingItem(Icons.AutoMirrored.Filled.MenuBook, stringResource(R.string.guide_title), stringResource(R.string.guide_settings_desc)) {
                onOpenGuide()
            }
            // 1.3.3 L1：「版本」改成「關於」，點進去是關於頁面（更新紀錄與開發者模式彩蛋都在裡面）
            SettingItem(Icons.Filled.Info, stringResource(R.string.settings_about), stringResource(R.string.about_version, appVersion(context))) {
                onOpenAbout()
            }

            // ── 開發者選項：在「關於」連點版本號 7 下才會出現 ──
            if (settings.devMode) {
                SectionHeader(stringResource(R.string.settings_developer))
                SettingItem(
                    Icons.Filled.DataObject,
                    stringResource(R.string.settings_developer),
                    stringResource(R.string.dev_entry_desc)
                ) { onOpenDevOptions() }
            }

            Spacer(Modifier.height(24.dp + navSpace()))
        }
    }

    // ── 對話框 ──
    // F14：選項改成整頁顯示（手機整頁、大螢幕右欄）
    SubPage(dialog == SettingsDialog.Language, stringResource(R.string.settings_language), { dialog = null }) {
        OptionRows(languageLabels, languageIndex) { index ->
            val tag = LANGUAGE_TAGS[index]
            AppCompatDelegate.setApplicationLocales(
                if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList()
                else LocaleListCompat.forLanguageTags(tag)
            )
        }
    }
    SubPage(dialog == SettingsDialog.Delay, stringResource(R.string.delay_title), { dialog = null }) {
        BlockGroup {
            BlockItem(
                modifier = Modifier.clickable { scope.launch { repo.setDelayEnabled(!settings.delayEnabled) } },
                headlineContent = { Text(stringResource(R.string.delay_enable)) },
                trailingContent = {
                    Switch(checked = settings.delayEnabled, onCheckedChange = { on -> scope.launch { repo.setDelayEnabled(on) } })
                }
            )
        }
        HelpBlocks(stringResource(R.string.delay_help))
    }
    SubPage(dialog == SettingsDialog.Hidden, stringResource(R.string.settings_hidden_chats), { dialog = null }) {
        if (hiddenChats.isEmpty()) {
            PageHint(stringResource(R.string.hidden_none))
        } else {
            BlockGroup {
            hiddenChats.forEach { c ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(c.conversationTitle, c.isGroup, imageKey = c.conversationKey, size = 40.dp)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        if (com.mokuyueh.msgboxkeeper2026.data.HelperChat.isHelper(c.conversationKey)) stringResource(R.string.helper_name)
                        else c.conversationTitle,
                        modifier = Modifier.weight(1f),
                        maxLines = 1
                    )
                    TextButton(onClick = { scope.launch { dao.setHidden(c.conversationKey, false) } }) {
                        Text(stringResource(R.string.action_unhide))
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
    )
}

@Composable
private fun SettingItem(icon: ImageVector, title: String, subtitle: String?, modifier: Modifier = Modifier, onClick: (() -> Unit)?) {
    ListItem(
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier,
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(title) },
        supportingContent = if (subtitle != null) {
            { Text(subtitle) }
        } else null
    )
}

@Composable
private fun PermissionItem(icon: ImageVector, title: String, granted: Boolean, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = { Icon(icon, contentDescription = null) },
        headlineContent = { Text(title) },
        supportingContent = {
            Text(
                text = stringResource(if (granted) R.string.status_on else R.string.status_off),
                color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        },
        trailingContent = {
            Icon(
                if (granted) Icons.Filled.CheckCircle else Icons.Filled.Error,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        }
    )
}

@Suppress("DEPRECATION")
/**
 * 更新紀錄：最新的在最上面（內容在 strings.xml 的 changelog，跟著 APP 語言）。
 * 記錄方式（1.4.4.2 起）：只寫到版本號第三位，第四位的內容併進第三位；
 * 只列主要更新，小修正寫成「修復多項錯誤」「調整版面與元件」，細節記在開發計劃書。
 */
@Composable
internal fun ChangelogContent() {
    val entries = stringArrayResource(R.array.changelog)
    Column {
        // L4：保留最近 10 個版本；1.4.5 起每個版本一個方塊
        entries.take(10).forEach { entry ->
            val lines = entry.trim().lines()
            BlockGroup(dividers = false) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(lines.first(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                lines.drop(1).filter { it.isNotBlank() }.forEach { line ->
                    Text("• " + line.trim(), style = MaterialTheme.typography.bodyMedium)
                }
            }
            }
        }
    }
}

private fun appVersion(context: Context): String =
    runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "-"
