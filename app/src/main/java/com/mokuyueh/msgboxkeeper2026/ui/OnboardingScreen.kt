package com.mokuyueh.msgboxkeeper2026.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.mokuyueh.msgboxkeeper2026.ui.theme.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.Permissions
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AppSettings
import com.mokuyueh.msgboxkeeper2026.data.LineThemeStore
import com.mokuyueh.msgboxkeeper2026.data.SettingsRepository
import com.mokuyueh.msgboxkeeper2026.ui.theme.Switch
import com.mokuyueh.msgboxkeeper2026.ui.theme.ThemeImages
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import kotlinx.coroutines.launch

private const val PAGE_COUNT = 6
private const val PERMISSION_PAGE = PAGE_COUNT - 1

/** 綠色：已完成、「不會有已讀」等正面提示 */
private val OkGreen = Color(0xFF2E7D32)
private val OkContainer = Color(0xFFE3F4E4)
private val OkBorder = Color(0xFF9FD3A3)

/**
 * 歡迎畫面（初次使用導覽，Android 常見的「引導頁 Onboarding」）：
 * 起始頁＋4 頁功能簡介（1.5.0.2 加上通知記錄），最後一頁開權限。通知存取權必開；另外兩個可以稍後（會提醒一次）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pager = rememberPagerState { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    val perms = rememberPermissionState()
    val appContext = LocalContext.current
    val repo = remember { SettingsRepository(appContext) }
    val settings by repo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val lineTheme by LineThemeStore.active.collectAsStateWithLifecycle()
    var confirmSkip by remember { mutableStateOf(false) }
    var showRestricted by remember { mutableStateOf(false) }

    // 返回鍵：回上一頁；第一頁時把 APP 退到背景（不要動到歡迎畫面底下的頁面）
    val activity = LocalContext.current as? android.app.Activity
    BackHandler {
        if (pager.currentPage > 0) scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
        else activity?.moveTaskToBack(true)
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            PageDots(pager.currentPage)
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                when (page) {
                    0 -> WelcomePage()
                    1 -> IntroPage(R.string.onb2_title, R.string.onb2_body) { MergedDemo() }
                    2 -> IntroPage(R.string.onb3_title, R.string.onb3_body) { ChatDemo() }
                    // 通知記錄：開關預設關閉，沒有打開就按略過或繼續，都不會開啟
                    3 -> IntroPage(R.string.onb_log_title, R.string.onb_log_body, extra = {
                        NotiLogSwitch(settings.notiLogEnabled) { on -> scope.launch { repo.setNotiLogEnabled(on) } }
                    }) { NotiLogDemo() }
                    // 深色／淺色：點了立刻換；沒選就維持跟隨系統
                    4 -> IntroPage(R.string.onb4_title, R.string.onb4_body, extra = {
                        PillGroup(
                            labels = listOf(
                                stringResource(R.string.theme_system),
                                stringResource(R.string.theme_light),
                                stringResource(R.string.theme_dark),
                                stringResource(R.string.theme_black)
                            ),
                            // 套用 LINE 主題時深淺色是暫停的，所以都不亮；點了就關掉主題、改用選的模式
                            selected = if (lineTheme == null) settings.themeMode.coerceIn(0, 3) else -1,
                            enabled = true
                        ) { mode ->
                            if (lineTheme != null) {
                                ThemeImages.clear()
                                LineThemeStore.setActive(appContext, null)
                            }
                            scope.launch { repo.setThemeMode(mode) }
                        }
                        if (lineTheme != null) Text(
                            stringResource(R.string.onb4_line_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }) { ThemeDemo() }
                    else -> PermissionPage(perms, onOpenRestricted = { showRestricted = true })
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (pager.currentPage < PERMISSION_PAGE) {
                    BigButton(stringResource(R.string.onb_continue), enabled = true) {
                        scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    }
                    TextButton(onClick = { scope.launch { pager.animateScrollToPage(PERMISSION_PAGE) } }) {
                        Text(stringResource(R.string.onb_skip))
                    }
                } else {
                    DataSafetyCard(Modifier.widthIn(max = 480.dp).padding(bottom = 12.dp))
                    BigButton(stringResource(R.string.onb_finish), enabled = perms.listener) {
                        if (perms.postNotifications && perms.battery) onFinish() else confirmSkip = true
                    }
                    Text(
                        stringResource(if (perms.listener) R.string.onb_finish_hint else R.string.onb_finish_need_listener),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 10.dp, bottom = 12.dp)
                    )
                }
            }
        }
    }

    if (confirmSkip) {
        AlertDialog(
            onDismissRequest = { confirmSkip = false },
            title = { Text(stringResource(R.string.onb_skip_confirm_title)) },
            text = { Text(stringResource(R.string.onb_skip_confirm_msg)) },
            confirmButton = {
                TextButton(onClick = { confirmSkip = false; onFinish() }) { Text(stringResource(R.string.onb_skip_confirm_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSkip = false }) { Text(stringResource(R.string.onb_skip_confirm_back)) }
            }
        )
    }

    if (showRestricted) {
        ModalBottomSheet(
            onDismissRequest = { showRestricted = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(stringResource(R.string.restricted_title), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                RestrictedSettingsSteps()
            }
        }
    }
}

@Composable
private fun PageDots(current: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        repeat(PAGE_COUNT) { i ->
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(width = if (i == current) 18.dp else 7.dp, height = 7.dp)
                    .clip(CircleShape)
                    .background(
                        if (i == current) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}

@Composable
private fun BigButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 480.dp)
            .height(52.dp)
    ) { Text(text, style = MaterialTheme.typography.titleMedium) }
}

/** APP 圖示（前景圖＋漸層底，跟桌面上的圖示一樣） */
@Composable
fun AppIconImage(size: androidx.compose.ui.unit.Dp, corner: androidx.compose.ui.unit.Dp = size * 0.26f) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(Color(0xFF4FACFE), Color(0xFF43E97B)))),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painterResource(R.mipmap.ic_launcher_foreground),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size * 1.5f)
        )
    }
}

/** 「不會有已讀」的綠色提示框 */
@Composable
fun NoReadReceiptCard(modifier: Modifier = Modifier) =
    GreenCard("👀 " + stringResource(R.string.no_read_title), stringResource(R.string.no_read_body), modifier)

/** 「你的資料，自己管理」的安心說明（權限頁完成按鈕上方、使用說明） */
@Composable
fun DataSafetyCard(modifier: Modifier = Modifier) =
    GreenCard("🛡️ " + stringResource(R.string.onb_safe_title), stringResource(R.string.onb_safe_body), modifier)

@Composable
private fun GreenCard(title: String, body: String, modifier: Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(OkContainer)
            .border(1.5.dp, OkBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1B4D1F)
        )
        Spacer(Modifier.height(2.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF1B4D1F))
    }
}

@Composable
private fun WelcomePage() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(40.dp))
        AppIconImage(110.dp)
        Spacer(Modifier.height(28.dp))
        Text(
            stringResource(R.string.onb1_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.onb1_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        NoReadReceiptCard(Modifier.widthIn(max = 480.dp))
        Spacer(Modifier.height(16.dp))
    }
}

/** 功能簡介頁：上方示意圖、下方標題與說明；extra 是說明下面可以直接操作的設定 */
@Composable
private fun IntroPage(titleRes: Int, bodyRes: Int, extra: (@Composable () -> Unit)? = null, demo: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier
                .fillMaxWidth()
                // 下面有設定時，示意圖矮一點，小螢幕才看得到
                .heightIn(min = if (extra != null) 190.dp else 250.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) { demo() }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(titleRes), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(bodyRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (extra != null) {
            Spacer(Modifier.height(14.dp))
            Column { extra() }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** 通知記錄頁的開關 */
@Composable
private fun NotiLogSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clip(shape).clickable { onChange(!checked) }
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.onb_log_switch), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.onb_log_switch_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}

// ── 示意圖（模擬畫面，不是真的資料） ──

@Composable
private fun DemoCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) { Box(Modifier.padding(12.dp)) { content() } }
}

@Composable
private fun DemoAvatar(color: Color) {
    Box(Modifier.size(32.dp).clip(CircleShape).background(color))
}

@Composable
private fun MergedDemo() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DemoCard {
            Row {
                DemoAvatar(Color(0xFFF4C27A))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(stringResource(R.string.demo_friend) + " · 4", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.demo_lines) + "\n" + stringResource(R.string.demo_sticker),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        // 貼圖也會顯示在通知上
                        Text("🐻", style = MaterialTheme.typography.displaySmall)
                    }
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DemoChip(stringResource(R.string.notif_reply))
                        DemoChip(stringResource(R.string.open_line_button))
                    }
                }
            }
        }
        DemoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DemoAvatar(Color(0xFF9CCBE8))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(stringResource(R.string.demo_group) + " · 2", style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(R.string.demo_group_line), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** 通知記錄：各種 APP 的通知（假資料） */
@Composable
private fun NotiLogDemo() {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            "🏦" to R.string.demo_log1,
            "📦" to R.string.demo_log2,
            "📅" to R.string.demo_log3
        ).forEach { (icon, text) ->
            DemoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(icon, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(text), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun DemoChip(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

@Composable
private fun ChatDemo() {
    Box(Modifier.fillMaxWidth().heightIn(min = 250.dp)) {
        ChatDemoMessages()
        // 右下角：浮在畫面上的對話泡泡
        Box(Modifier.align(Alignment.BottomEnd).padding(14.dp)) {
            Surface(shape = CircleShape, shadowElevation = 6.dp, color = MaterialTheme.colorScheme.surface) {
                Box(Modifier.padding(4.dp).size(46.dp).clip(CircleShape).background(Color(0xFFF4C27A)))
            }
            Text(
                "2",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(Color(0xFFE53935))
                    .widthIn(min = 18.dp)
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun ChatDemoMessages() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "📢 " + stringResource(R.string.demo_announce),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFFFF3C4))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            color = Color(0xFF3A2F00)
        )
        Row(verticalAlignment = Alignment.Top) {
            DemoAvatar(Color(0xFFF4C27A))
            Spacer(Modifier.width(6.dp))
            DemoBubble(stringResource(R.string.demo_msg1), send = false)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            DemoBubble(stringResource(R.string.demo_msg2), send = true)
        }
        Row(verticalAlignment = Alignment.Top) {
            DemoAvatar(Color(0xFFF4C27A))
            Spacer(Modifier.width(6.dp))
            DemoBubble(stringResource(R.string.demo_msg3), send = false, italic = true)
        }
    }
}

@Composable
private fun DemoBubble(text: String, send: Boolean, italic: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        color = if (send) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .widthIn(max = 200.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (send) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    )
}

@Composable
private fun ThemeDemo() {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 84.dp, height = 160.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFBFE7F0), Color(0xFFD9F3F7), Color(0xFFBFE7F0))))
        ) {
            Box(Modifier.padding(6.dp).fillMaxWidth().height(14.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF5FB9CF)))
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(6.dp)
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF5FB9CF))
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "🎨 " + stringResource(R.string.demo_theme),
                "🔠 " + stringResource(R.string.demo_import),
                "🖼️ " + stringResource(R.string.demo_backup)
            ).forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

// ── 權限頁 ──

@Composable
private fun PermissionPage(perms: com.mokuyueh.msgboxkeeper2026.PermissionState, onOpenRestricted: () -> Unit) {
    val context = LocalContext.current
    val requestPost = rememberNotificationPermissionRequester()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.onb_perm_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.onb_perm_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        PermissionCard(
            Icons.Filled.NotificationsActive,
            stringResource(R.string.perm_listener),
            stringResource(R.string.onb_perm_listener_desc),
            required = true,
            granted = perms.listener
        ) { Permissions.openListenerSettings(context) }
        if (!perms.listener) {
            Text(
                stringResource(R.string.restricted_link),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .clickable(onClick = onOpenRestricted)
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        PermissionCard(
            Icons.Filled.Notifications,
            stringResource(R.string.perm_post),
            stringResource(R.string.onb_perm_post_desc),
            required = false,
            granted = perms.postNotifications
        ) { requestPost() }
        Spacer(Modifier.height(10.dp))
        PermissionCard(
            Icons.Filled.BatteryChargingFull,
            stringResource(R.string.perm_battery),
            stringResource(R.string.onb_perm_battery_desc),
            required = false,
            granted = perms.battery
        ) { Permissions.openBatterySettings(context) }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    desc: String,
    required: Boolean,
    granted: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape,
        color = if (granted) OkContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, if (granted) OkBorder else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(enabled = !granted, onClick = onClick)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (granted) Color(0xFFC8E6C9) else MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon, contentDescription = null,
                    tint = if (granted) OkGreen else MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (granted) Color(0xFF1B4D1F) else MaterialTheme.colorScheme.onSurface
                    )
                    if (required) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.onb_required),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(horizontal = 7.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (granted) Color(0xFF2F5F33) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            if (granted) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = OkGreen, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.onb_done), color = OkGreen, style = MaterialTheme.typography.labelLarge)
            } else {
                Text(stringResource(R.string.onb_open), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

// ── 「受限制的設定」圖文教學（權限頁與使用說明共用） ──

/** 小米（含 Redmi、POCO）：「允許受限制的設定」在應用程式資訊的最下方 */
fun isXiaomi(): Boolean = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")

/** 打開本 APP 的「應用程式資訊」頁 */
fun openAppDetails(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
fun RestrictedSettingsSteps() {
    val context = LocalContext.current
    val xiaomi = remember { isXiaomi() }
    Text(
        stringResource(R.string.restricted_intro),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Step(1, stringResource(R.string.restricted_step1), R.drawable.tut_restricted_dialog)
    Step(2, stringResource(R.string.restricted_step2), null) {
        Button(onClick = { openAppDetails(context) }, modifier = Modifier.padding(top = 6.dp)) {
            Text(stringResource(R.string.restricted_open_app_info))
        }
    }
    Step(
        3,
        stringResource(if (xiaomi) R.string.restricted_step3_xiaomi else R.string.restricted_step3_other),
        if (xiaomi) R.drawable.tut_allow_restricted else null
    )
    Step(4, stringResource(R.string.restricted_step4), null)
    if (xiaomi) Step(5, stringResource(R.string.restricted_step5_xiaomi), R.drawable.tut_danger_warning)
}

@Composable
private fun Step(number: Int, text: String, image: Int?, extra: @Composable () -> Unit = {}) {
    Row(Modifier.padding(top = 14.dp)) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(number.toString(), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            if (image != null) {
                Image(
                    painterResource(image),
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                )
            }
            extra()
        }
    }
}
