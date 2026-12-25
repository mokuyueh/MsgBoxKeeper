package com.mokuyueh.msgboxkeeper2026.ui

import com.mokuyueh.msgboxkeeper2026.ui.theme.LocalLineTheme
import com.mokuyueh.msgboxkeeper2026.ui.theme.ThemeChatBackground
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import com.mokuyueh.msgboxkeeper2026.ui.theme.LineThemeData
import com.mokuyueh.msgboxkeeper2026.ui.theme.drawLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.motionEventSpy
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.data.BackgroundStore
import kotlinx.coroutines.launch

/** 聊天室的背景圖（有設定才顯示）：圖片鋪滿，上面依設定蓋一層半透明黑色調暗 */
@Composable
fun ChatBackground(conversationKey: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val version by BackgroundStore.version.collectAsState()
    val bg = remember(conversationKey, version) { BackgroundStore.resolve(context, conversationKey) }
    if (bg == null) {
        // 沒有自訂背景：套用中的 LINE 主題有背景就用主題的
        LocalLineTheme.current?.let { ThemeChatBackground(it, modifier) }
        return
    }
    BackgroundImage(bg, bg.dimPercent, modifier)
}

/**
 * N16、N17：會跟著訊息移動的聊天室背景（捲動截圖時用）。
 * tile＝true 是重複的小圖案；false 是一整張大圖（放大到蓋滿畫面，上下鏡像接續，接縫不明顯）。
 * layers 是 LINE 主題疊在圖案上的插圖，每隔一個畫面高度重複一次。
 */
class CaptureBackdrop(
    val color: Color,
    val image: Bitmap? = null,
    val tile: Boolean = false,
    val dimPercent: Int = 0,
    val layers: List<Pair<LineThemeData.Layer, androidx.compose.ui.graphics.ImageBitmap>> = emptyList()
)

@Composable
fun rememberCaptureBackdrop(conversationKey: String): CaptureBackdrop {
    val context = LocalContext.current
    val version by BackgroundStore.version.collectAsState()
    val bg = remember(conversationKey, version) { BackgroundStore.resolve(context, conversationKey) }
    val theme = LocalLineTheme.current
    val fallback = MaterialTheme.colorScheme.background
    val custom = produceState<CaptureBackdrop?>(initialValue = null, bg) {
        value = bg?.let { b ->
            BackgroundStore.loadBitmap(b.file)?.let { bmp ->
                val color = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { averageColor(bmp, 0) }
                CaptureBackdrop(color, bmp, tile = false, dimPercent = b.dimPercent)
            }
        }
    }.value
    return remember(bg, custom, theme, fallback) {
        when {
            bg != null -> custom ?: CaptureBackdrop(fallback)
            theme == null -> CaptureBackdrop(fallback)
            else -> {
                val images = com.mokuyueh.msgboxkeeper2026.ui.theme.ThemeImages
                CaptureBackdrop(
                    color = theme.chatBackgroundColor?.takeIf { it.alpha > 0.99f }
                        ?: theme.chatPattern?.let { images.topEdgeColor(it) }
                        ?: theme.listBackground?.takeIf { it.alpha > 0.99f }
                        ?: fallback,
                    image = theme.chatPattern?.let { images.scaled(context, it) },
                    tile = true,
                    layers = theme.chatTopImages.mapNotNull { l -> images.scaled(context, l.file)?.let { l to it.asImageBitmap() } }
                )
            }
        }
    }
}

/** 畫出會移動的背景；shift 是跟著訊息移動的距離（像素），0 的時候和平常的背景一樣 */
@Composable
fun Modifier.captureBackdrop(b: CaptureBackdrop, shift: () -> Float): Modifier {
    val shader = remember(b) {
        b.image?.let {
            val mode = if (b.tile) android.graphics.Shader.TileMode.REPEAT else android.graphics.Shader.TileMode.MIRROR
            android.graphics.BitmapShader(it, mode, mode)
        }
    }
    val brush = remember(shader) { shader?.let { androidx.compose.ui.graphics.ShaderBrush(it) } }
    return this.drawBehind {
        val dy = shift()
        drawRect(b.color)
        if (b.image != null && shader != null && brush != null) {
            val scale = if (b.tile) 1f else maxOf(size.width / b.image.width, size.height / b.image.height)
            val left = if (b.tile) 0f else (size.width - b.image.width * scale) / 2f
            val top = if (b.tile) 0f else (size.height - b.image.height * scale) / 2f
            shader.setLocalMatrix(android.graphics.Matrix().apply {
                setScale(scale, scale)
                postTranslate(left, top + dy)
            })
            drawRect(brush)
        }
        if (b.layers.isNotEmpty() && size.height > 0f) {
            val y = dy.mod(size.height)
            val tops = if (y == 0f) listOf(0f) else listOf(y, y - size.height)
            clipRect {
                tops.forEach { t ->
                    translate(top = t) {
                        b.layers.forEach { (layer, bmp) ->
                            drawLayer(bmp, layer, 0f, 0f, size.width, size.height, fillWidth = bmp.width >= size.width * 0.6f)
                        }
                    }
                }
            }
        }
        if (b.dimPercent > 0) drawRect(Color.Black.copy(alpha = b.dimPercent / 100f))
    }
}

/**
 * N17：分辨「手指在滑」還是「系統自動在滑」（三星捲動截圖會自己模擬滑動）。
 * 真的觸控裝置編號大於 0；系統模擬的觸控是 0 或負數，或根本沒有觸控就捲動了。
 */
class AutoScrollDetector {
    /** 目前的捲動是不是系統自動做的；手指一碰畫面就變回 false */
    var active by mutableStateOf(false)
        private set
    /** 這次進聊天室後發生過自動捲動：背景改用會移動的版本 */
    var everActive by mutableStateOf(false)
        private set
    private var realDown = false
    private var lastReal = 0L

    fun onMotion(e: android.view.MotionEvent) {
        val real = e.deviceId > 0
        if (e.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
            if (real) active = false else start("模擬觸控 deviceId=${e.deviceId} tool=${e.getToolType(0)} source=${e.source}")
        }
        if (real) {
            lastReal = android.os.SystemClock.uptimeMillis()
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> realDown = true
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> realDown = false
            }
        }
    }

    /** 列表因為「拖動」而捲動了：前後都沒有真的觸控（或滑鼠滾輪）就是系統自動做的 */
    fun onUserScroll() {
        if (!active && !realDown && android.os.SystemClock.uptimeMillis() - lastReal > 400) start("沒有觸控的捲動")
    }

    private fun start(why: String) {
        active = true
        everActive = true
        log(why)
    }

    companion object {
        /** 最近幾次偵測結果（開發者選項顯示，查捲動截圖用） */
        val history = androidx.compose.runtime.mutableStateListOf<String>()
        fun log(text: String) {
            val t = java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date())
            history.add(0, "$t $text")
            while (history.size > 8) history.removeAt(history.lastIndex)
        }
    }
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun Modifier.watchTouches(d: AutoScrollDetector): Modifier = this.motionEventSpy { d.onMotion(it) }

/** 圖片的平均色（隔點取樣），再依調暗程度變暗 */
private fun averageColor(bmp: Bitmap, dimPercent: Int): Color {
    var r = 0L; var g = 0L; var b = 0L; var n = 0L
    val stepX = maxOf(1, bmp.width / 40)
    val stepY = maxOf(1, bmp.height / 40)
    for (y in 0 until bmp.height step stepY) for (x in 0 until bmp.width step stepX) {
        val p = bmp.getPixel(x, y)
        r += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF; n++
    }
    val k = (100 - dimPercent.coerceIn(0, 100)) / 100f / n.coerceAtLeast(1) / 255f
    return Color((r * k).coerceIn(0f, 1f), (g * k).coerceIn(0f, 1f), (b * k).coerceIn(0f, 1f))
}

@Composable
private fun BackgroundImage(bg: BackgroundStore.Background, dimPercent: Int, modifier: Modifier) {
    val bitmap = produceState<Bitmap?>(initialValue = null, bg.file.path, bg.file.lastModified()) {
        value = BackgroundStore.loadBitmap(bg.file)
    }.value ?: return
    Box(modifier) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (dimPercent > 0) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dimPercent / 100f))
            )
        }
    }
}

/**
 * 背景設定視窗。conversationKey = null 是「全部共用」的背景；
 * 有值是某個聊天室自己的背景（沒設定時用共用的）。
 */
@Composable
fun BackgroundEditorDialog(conversationKey: String?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (conversationKey == null) R.string.bg_shared_title else R.string.bg_chat_title))
        },
        text = { BackgroundEditorBody(conversationKey) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}

/** F14：背景設定的內容（對話方塊與整頁共用）；明暗在放開滑桿時就存好 */
@Composable
fun BackgroundEditorBody(conversationKey: String?, modifier: Modifier = Modifier, onDone: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val version by BackgroundStore.version.collectAsState()
    val own = remember(conversationKey, version) { BackgroundStore.get(context, conversationKey) }
    val shared = remember(version) { BackgroundStore.get(context, null) }
    var dim by remember(own?.file?.path, version) { mutableFloatStateOf((own?.dimPercent ?: 20).toFloat()) }

    // 系統的「相片挑選器」（Photo Picker）：不需要相簿權限
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            if (!BackgroundStore.import(context, conversationKey, uri)) {
                Toast.makeText(context, context.getString(R.string.bg_import_failed), Toast.LENGTH_SHORT).show()
            }
        }
    }
    fun pick() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 預覽：背景＋兩個示範泡泡，拉滑桿時立刻看得到明暗
        val previewBg = own ?: if (conversationKey != null) shared else null
        Box(
            Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
        ) {
            if (previewBg != null) {
                BackgroundImage(
                    previewBg,
                    if (own != null) dim.toInt() else previewBg.dimPercent,
                    Modifier.fillMaxSize()
                )
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SampleBubble(stringResource(R.string.bg_sample_1), MaterialTheme.colorScheme.surfaceContainerHigh)
                Row(Modifier.fillMaxWidth()) {
                    Box(Modifier.weight(1f))
                    SampleBubble(stringResource(R.string.bg_sample_2), MaterialTheme.colorScheme.primaryContainer)
                }
            }
        }
        when {
            own != null -> Text(stringResource(R.string.bg_dim_label, dim.toInt()))
            conversationKey != null && shared != null ->
                Text(stringResource(R.string.bg_using_shared), style = MaterialTheme.typography.bodySmall)
            else -> Text(stringResource(R.string.bg_none), style = MaterialTheme.typography.bodySmall)
        }
        if (own != null) {
            Slider(
                value = dim,
                onValueChange = { dim = it },
                onValueChangeFinished = { BackgroundStore.setDim(context, conversationKey, dim.toInt()) },
                valueRange = 0f..BackgroundStore.MAX_DIM.toFloat()
            )
        }
        OutlinedButton(onClick = { pick() }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(if (own == null) R.string.bg_choose else R.string.bg_change))
        }
        if (own != null) {
            OutlinedButton(
                onClick = { BackgroundStore.clear(context, conversationKey) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(if (conversationKey == null) R.string.bg_remove else R.string.bg_use_shared))
            }
        }
    }
}

@Composable
private fun SampleBubble(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(16.dp), color = color) {
        Text(text, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
    }
}
