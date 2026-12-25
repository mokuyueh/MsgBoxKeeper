package com.mokuyueh.msgboxkeeper2026.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.mokuyueh.msgboxkeeper2026.LineNotificationListener
import com.mokuyueh.msgboxkeeper2026.ui.theme.LocalLineTheme
import com.mokuyueh.msgboxkeeper2026.data.HelperChat
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.Instagram
import com.mokuyueh.msgboxkeeper2026.data.SOURCE_ALL
import com.mokuyueh.msgboxkeeper2026.data.SOURCE_IG
import com.mokuyueh.msgboxkeeper2026.data.SOURCE_LINE

/** 各 APP 自己的品牌色：不受主題與深淺色影響 */
val LineGreen = Color(0xFF06C755)
val InstagramPink = Color(0xFFE1306C)  // H4

/**
 * G3：訊息分頁的分類按鈕「全部／LINE／Instagram」。樣式跟通知記錄的 APP 分類按鈕一樣（膠囊形）；
 * LINE、Instagram 兩個按鈕固定用各自 APP 的品牌色：選取時實心底色＋白字，沒選時同色外框與文字。
 */
@Composable
fun SourceFilterRow(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SourcePill(stringResource(R.string.notilog_all), selected == SOURCE_ALL, null) { onSelect(SOURCE_ALL) }
        SourcePill("LINE", selected == SOURCE_LINE, LineGreen) { onSelect(SOURCE_LINE) }
        SourcePill("Instagram", selected == SOURCE_IG, InstagramPink) { onSelect(SOURCE_IG) }
    }
}

@Composable
private fun SourcePill(label: String, selected: Boolean, brand: Color?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val bg = when {
        brand != null && selected -> brand
        brand == null && selected -> MaterialTheme.colorScheme.inverseSurface
        else -> MaterialTheme.colorScheme.surface
    }
    val fg = when {
        selected && brand != null -> Color.White
        selected -> MaterialTheme.colorScheme.inverseOnSurface
        brand != null -> brand
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = brand ?: MaterialTheme.colorScheme.outlineVariant
    Surface(
        shape = shape,
        color = bg,
        contentColor = fg,
        modifier = Modifier
            .clip(shape)
            .then(if (selected) Modifier else Modifier.border(1.dp, borderColor, shape))
            .clickable(onClick = onClick)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

/**
 * H1～H3：頭貼右下角的來源小圖示。
 * 直接讀取手機上已安裝的 LINE／Instagram 圖示（APP 本身不內建商標圖），一律裁成圓形；
 * 手機沒裝該 APP 時退回簡易圖示（IG 桃紅色相機、LINE 綠色對話框）。
 * show = false 時只顯示頭貼（例如訊息分頁切到 LINE 或 Instagram 分類時）。
 */
@Composable
fun SourceBadge(
    conversationKey: String?,
    avatarSize: Dp = 44.dp,
    show: Boolean = true,
    content: @Composable () -> Unit
) {
    val pkg = sourcePackageOf(conversationKey)
    if (!show || pkg == null) { content(); return }
    val context = LocalContext.current
    val icon = remember(pkg) { AppIconCache.round(context, pkg) }
    val ring = LocalLineTheme.current?.listBackground ?: MaterialTheme.colorScheme.surface
    Box {
        content()
        val badge = avatarSize * 0.42f
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 3.dp, y = 3.dp)
                .size(badge + 3.dp)
                .clip(CircleShape)
                .background(ring),
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) {
                Image(
                    icon, contentDescription = null,
                    modifier = Modifier.size(badge).clip(CircleShape)
                )
            } else {
                val ig = pkg == Instagram.PKG
                Surface(color = if (ig) InstagramPink else LineGreen, shape = CircleShape, modifier = Modifier.size(badge)) {
                    Icon(
                        if (ig) Icons.Outlined.PhotoCamera else Icons.Filled.ChatBubble,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.padding(badge * 0.2f)
                    )
                }
            }
        }
    }
}

/** 聊天室來自哪個 APP；本 APP 自己的聊天室（收藏、小幫手）回傳 null */
fun sourcePackageOf(conversationKey: String?): String? = when {
    conversationKey == null -> null
    Instagram.isKey(conversationKey) -> Instagram.PKG
    conversationKey.startsWith("msgbox:") || HelperChat.isHelper(conversationKey) -> null
    else -> LineNotificationListener.LINE_PACKAGE
}

/** 讀取已安裝 APP 的圖示，去掉系統外框形狀後畫成正方形（之後裁成圓形） */
object AppIconCache {
    private val cache = HashMap<String, ImageBitmap?>()

    fun round(context: Context, pkg: String): ImageBitmap? = synchronized(cache) {
        if (cache.containsKey(pkg)) return cache[pkg]
        val img = runCatching { render(context.packageManager.getApplicationIcon(pkg)) }.getOrNull()
        cache[pkg] = img
        img
    }

    private fun render(d: Drawable): ImageBitmap {
        val size = 144
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && d is AdaptiveIconDrawable) {
            // 可調式圖示：圖層是 108 單位，中間 72 單位才是看得到的部分，放大後只取中間
            val pad = size * 18 / 72
            listOfNotNull(d.background, d.foreground).forEach { layer ->
                layer.setBounds(-pad, -pad, size + pad, size + pad)
                layer.draw(canvas)
            }
        } else {
            d.setBounds(0, 0, size, size)
            d.draw(canvas)
        }
        return bmp.asImageBitmap()
    }
}
