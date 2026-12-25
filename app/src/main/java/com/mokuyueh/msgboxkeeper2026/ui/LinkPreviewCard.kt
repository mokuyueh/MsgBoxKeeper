package com.mokuyueh.msgboxkeeper2026.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.data.LinkPreviewStore

/** 預覽卡片的寬度（約 LINE 的大小） */
val LinkPreviewWidth = 240.dp

/**
 * 訊息泡泡裡的連結預覽：上面是縮圖，下面是網頁標題與網站名稱（LINE 樣式）。
 * 還沒抓過的會自動上網抓；抓不到就什麼都不顯示。
 */
@Composable
fun LinkPreviewSection(
    url: String,
    contentColor: Color,
    /** 套用 LINE 主題時，主題指定的標題與網站名稱顏色 */
    titleColor: Color? = null,
    subColor: Color? = null
) {
    val context = LocalContext.current
    // 先看存好的（只在網址改變時讀一次檔案，不要每次重畫都讀）
    val initial = remember(url) { LinkPreviewStore.cached(context, url) }
    val preview = produceState(initialValue = initial, url) {
        // 還沒抓過、或之前只抓到空殼：上網（重）抓
        val current = value
        if (current == null || LinkPreviewStore.isWeak(current)) {
            LinkPreviewStore.get(context, url)?.let { value = it }
        }
    }.value ?: return
    val image = produceState<android.graphics.Bitmap?>(initialValue = null, preview.imageUrl) {
        value = preview.imageUrl?.let { LinkPreviewStore.image(context, it) }
    }.value

    Column(
        Modifier
            .width(LinkPreviewWidth)
            .clickable {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
    ) {
        HorizontalDivider(color = contentColor.copy(alpha = 0.15f))
        // 有縮圖的先留好位置：圖片載入前後高度一樣，捲動和長截圖時內容才不會跳動
        if (preview.imageUrl != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.91f)
                    .background(contentColor.copy(alpha = 0.06f))
            ) {
                if (image != null) {
                    Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = preview.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall,
                color = titleColor ?: contentColor
            )
            if (preview.siteName.isNotEmpty()) {
                Text(
                    text = preview.siteName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = subColor ?: contentColor.copy(alpha = 0.7f)
                )
            }
        }
    }
}
