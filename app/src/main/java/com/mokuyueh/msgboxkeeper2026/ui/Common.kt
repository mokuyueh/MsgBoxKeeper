package com.mokuyueh.msgboxkeeper2026.ui

import com.mokuyueh.msgboxkeeper2026.ui.theme.LocalLineTheme
import com.mokuyueh.msgboxkeeper2026.ui.theme.ThemeImages
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import com.mokuyueh.msgboxkeeper2026.LinkFinder
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.mokuyueh.msgboxkeeper2026.PermissionState
import com.mokuyueh.msgboxkeeper2026.Permissions
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.AvatarStore
import com.mokuyueh.msgboxkeeper2026.data.StickerStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 顯示日期用的語系：一律用西元（泰文介面在部分手機會預設佛曆，例如 2026 年顯示成 2569 年）
 */
fun displayLocale(): Locale {
    val l = Locale.getDefault()
    return runCatching { Locale.Builder().setLocale(l).setUnicodeLocaleKeyword("ca", "gregory").build() }.getOrDefault(l)
}

/** 今天：14:30；今年：10/15 14:30；更早：2025/10/15 */
fun formatTime(timestamp: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = timestamp }
    val sameYear = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
    val sameDay = sameYear && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    val pattern = when {
        sameDay -> "HH:mm"
        sameYear -> "M/d HH:mm"
        else -> "yyyy/M/d"
    }
    return SimpleDateFormat(pattern, displayLocale()).format(Date(timestamp))
}

fun formatClock(timestamp: Long): String =
    SimpleDateFormat("HH:mm", displayLocale()).format(Date(timestamp))

fun formatDay(timestamp: Long): String =
    java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, displayLocale())
        .format(Date(timestamp))

/** 圓形頭像：有存到頭貼就顯示圖片；否則個人顯示名字第一個字，群組顯示群組圖示 */
@Composable
fun Avatar(name: String, isGroup: Boolean, imageKey: String? = null, size: Dp = 44.dp) {
    // 小幫手：用 APP 圖示當頭貼
    if (com.mokuyueh.msgboxkeeper2026.data.HelperChat.isHelper(imageKey)) {
        AppIconImage(size, corner = size / 2)
        return
    }
    val context = LocalContext.current
    val version by AvatarStore.version.collectAsState()
    val bitmap by produceState(initialValue = imageKey?.let { AvatarStore.cached(it) }, imageKey, version) {
        value = if (imageKey == null) null else withContext(Dispatchers.IO) { AvatarStore.load(context, imageKey) }
    }

    val lineTheme = LocalLineTheme.current
    val themeAvatar = remember(lineTheme?.key, isGroup) {
        (if (isGroup) lineTheme?.defaultGroupAvatar else lineTheme?.defaultUserAvatar)?.let { ThemeImages.bitmap(it) }
    }
    // 群組沒有頭貼也沒主題頭貼時，用「名稱首字」文字頭像，底色依群組名變化；個人維持原本樣式
    val tileBg = if (isGroup) groupTileColor(name) else MaterialTheme.colorScheme.primaryContainer
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(tileBg),
        contentAlignment = Alignment.Center
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (themeAvatar != null) {
            // LINE 主題的預設頭貼
            Image(
                bitmap = themeAvatar.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = name.trim().take(1).ifEmpty { "?" },
                color = if (isGroup) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

/** 群組文字頭像的底色：依群組名固定挑一個顏色（不同群組不同色；通知與泡泡也用同一個顏色） */
private fun groupTileColor(name: String): Color = Color(AvatarStore.groupColor(name))

/** 貼圖：下載好就顯示圖片；還在下載或下載失敗時顯示文字 */
@Composable
fun StickerImage(url: String, fallbackText: String, size: Dp) {
    val context = LocalContext.current
    val bitmap by produceState(initialValue = StickerStore.cached(url), url) {
        if (value == null) value = StickerStore.loadBitmap(context, url)
    }
    val image = bitmap
    if (image != null) {
        Image(
            bitmap = image.asImageBitmap(),
            contentDescription = fallbackText,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size)
        )
    } else {
        Text(fallbackText)
    }
}

@Composable
fun LoadingState() {
    // K7：資料還在讀取時顯示載入圈圈，不先閃出「沒有內容」的畫面
    Box(Modifier.fillMaxWidth().padding(vertical = 64.dp), contentAlignment = Alignment.Center) {
        androidx.compose.material3.CircularProgressIndicator()
    }
}

@Composable
fun EmptyState(text: String, withArt: Boolean = false) {
    // H5：有套 LINE 主題時，在文字上方顯示主題的 zero 圖案（跟備份／還原成功時同一張）
    val art = if (withArt) LocalLineTheme.current?.zeroEmpty else null
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = if (art != null) 40.dp else 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (art != null) {
            val bmp = remember(art.path) { ThemeImages.bitmap(art)?.asImageBitmap() }
            if (bmp != null) {
                Image(
                    bmp, contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(16.dp))
            }
        }
        Text(
            text = text,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 權限狀態；每次回到 APP 時重新檢查（例如從系統設定頁返回） */
@Composable
fun rememberPermissionState(): PermissionState {
    val context = LocalContext.current
    var state by remember { mutableStateOf(Permissions.check(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        state = Permissions.check(context)
    }
    return state
}

/** 要求「顯示通知」權限；被拒絕過的話改開系統設定頁 */
@Composable
fun rememberNotificationPermissionRequester(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) Permissions.openAppNotificationSettings(context)
    }
    return {
        val needsRuntimeRequest = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsRuntimeRequest) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            Permissions.openAppNotificationSettings(context)
        }
    }
}

/** 首頁上方的提醒：有設定沒開時才出現 */
@Composable
fun PermissionBanner(state: PermissionState) {
    val context = LocalContext.current
    val requestPost = rememberNotificationPermissionRequester()
    if (state.allGood) return

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.banner_title), style = MaterialTheme.typography.titleSmall)
            }
            if (!state.listener) {
                BannerRow(stringResource(R.string.perm_listener)) { Permissions.openListenerSettings(context) }
            }
            if (!state.postNotifications) {
                BannerRow(stringResource(R.string.perm_post)) { requestPost() }
            }
            if (!state.battery) {
                BannerRow(stringResource(R.string.perm_battery)) { Permissions.openBatterySettings(context) }
            }
        }
    }
}

@Composable
private fun BannerRow(label: String, onFix: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("• $label", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onFix) { Text(stringResource(R.string.action_fix)) }
    }
}

/** 把文字裡的網址變成可點的連結（點了用預設瀏覽器或對應的 APP 開啟） */
@Composable
fun rememberLinkified(text: String, linkColor: Color? = null): AnnotatedString {
    val color = linkColor ?: MaterialTheme.colorScheme.primary
    return remember(text, color) {
        val links = LinkFinder.findAll(text)
        buildAnnotatedString {
            var last = 0
            links.forEach { link ->
                append(text.substring(last, link.start))
                withLink(
                    LinkAnnotation.Url(
                        link.url,
                        TextLinkStyles(style = SpanStyle(color = color, textDecoration = TextDecoration.Underline))
                    )
                ) { append(link.text) }
                last = link.end
            }
            append(text.substring(last))
        }
    }
}
