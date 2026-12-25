package com.mokuyueh.msgboxkeeper2026.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.NinePatch
import android.graphics.Rect
import android.graphics.drawable.NinePatchDrawable
import android.util.DisplayMetrics
import android.util.LruCache
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

/**
 * 解析好的 LINE 主題（只取本 APP 用得到的部位）。
 * 顏色 null＝主題沒指定，畫面維持原本的樣子。
 */
class LineThemeData(
    val key: String,
    // 聊天室
    val chatBackgroundColor: Color?,
    val chatPattern: File?,
    val chatTopImages: List<Layer>,
    val recvBalloon: File?, val recvPadding: List<Float>,
    val sendBalloon: File?, val sendPadding: List<Float>,
    val recvTextColor: Color?, val sendTextColor: Color?,
    val timeColor: Color?, val nameColor: Color?,
    val dateBar: File?, val dateTextColor: Color?,
    /** 訊息裡的連結顏色（自己的／對方的） */
    val sendLinkColor: Color?, val recvLinkColor: Color?,
    /** 連結預覽卡片的標題與網站名稱顏色 */
    val sendUrlTitleColor: Color?, val sendUrlSubColor: Color?,
    val recvUrlTitleColor: Color?, val recvUrlSubColor: Color?,
    /** 聊天室裡的浮動按鈕（「↓」跳到最新）顏色 */
    val chatFloatingButton: Color?, val chatFloatingIcon: Color?,
    /** 聊天室底部打字區：背景圖（九宮格或重複花紋）、文字、提示文字、傳送按鈕顏色 */
    val inputBackground: File?, val inputBackgroundPattern: Boolean,
    val inputTextColor: Color?, val inputHintColor: Color?, val sendButtonColor: Color?,
    /** 打字區左邊的圖片按鈕（主題自己的圖，一般／選取中）與迴紋針等小圖示的顏色 */
    val inputPhotoIcon: File?, val inputPhotoIconSelected: File?, val inputIconTint: Color?,
    // 頂端應用程式列與狀態列
    val statusBarColor: Color?,
    /** 狀態列圖示要用白色（主題指定白色圖示時） */
    val statusIconsLight: Boolean,
    /** 狀態列自己的圖（九宮格） */
    val statusImage: File?,
    /** 新式「無縫」頂端圖：從底部往上鋪，可蓋到狀態列 */
    val headerLayers: List<Layer>,
    /** 可伸縮的頂端圖（九宮格） */
    val headerNinePatch: File?,
    /** 舊式頂端花紋 */
    val headerPattern: File?,
    val headerTitleColor: Color?,
    val headerButtonColor: Color?,
    // 下方分頁列
    val tabPattern: File?,
    val tabTextNormal: Color?, val tabTextSelected: Color?,
    val tabShadowNormal: Color?, val tabShadowSelected: Color?,
    val tabIcons: Map<String, Pair<File?, File?>>,
    /** 系統導覽列（最底下手勢條那一塊）的圖 */
    val systemNavLayers: List<Layer>,
    // 列表與一般畫面
    val listBackground: Color?,
    val listNameColor: Color?,
    val listDescriptionColor: Color?,
    val listTimeColor: Color?,
    val dividerColor: Color?,
    val badgeBackground: Color?, val badgeText: Color?,
    val positiveButton: Color?, val positiveButtonText: Color?,
    val floatingButton: Color?, val floatingButtonIcon: Color?,
    val newBackground: Color?,
    // 預設頭貼
    val defaultUserAvatar: File?, val defaultGroupAvatar: File?,
    // 無內容／錯誤提示圖（備份還原結果等）
    val zeroEmpty: File?, val zeroError: File?
) {
    enum class Repeat { NONE, HORIZONTAL, BOTH }

    /** 一張依位置擺放的圖：gravity 例如 "top left"、"bottom center"、"right bottom" */
    data class Layer(val file: File, val gravity: String, val repeat: Repeat) {
        val bottom: Boolean get() = gravity.contains("bottom")
        val top: Boolean get() = gravity.contains("top")
        /** -1 靠左、0 置中、1 靠右 */
        val horizontal: Int
            get() = when {
                gravity.contains("left") -> -1
                gravity.contains("right") -> 1
                else -> 0
            }
    }

    companion object {
        /** 讀取並解析某個主題；看不懂的部位就跳過（LINE 改版也不會當掉） */
        fun load(dir: File, key: String): LineThemeData? = runCatching {
            val root = JSONObject(File(dir, "theme.json").readText())
            val images = File(dir, "images")
            val sections = mutableMapOf<String, Map<String, Any>>()
            root.keys().forEach { name ->
                (root.opt(name) as? JSONObject)?.let { sections[name] = flatten(it) }
            }
            fun raw(section: String, key: String): Any? = sections[section]?.let { it[key] ?: it["$key.normal"] }
            fun color(section: String, key: String): Color? = (raw(section, key) as? String)?.let(::parseColor)
            fun file(name: String?): File? =
                name?.takeIf { it.isNotBlank() && !it.contains("/") && !it.contains("..") }
                    ?.let { File(images, it) }?.takeIf { it.exists() }
            fun img(section: String, key: String): File? = file(raw(section, key) as? String)
            fun padding(section: String): List<Float> =
                (raw(section, "background.image.padding") as? String)
                    ?.split(" ")?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 4 }
                    ?: listOf(12f, 8f, 12f, 8f)

            /** 讀「background.image」裡的 top／gravity／pattern（新版是清單，舊版是單一文字） */
            fun layers(section: String): List<Layer> {
                val bg = root.optJSONObject(section)?.optJSONObject("background.image") ?: return emptyList()
                val tops = strings(bg.opt("top"))
                val gravs = strings(bg.opt("gravity"))
                val pats = strings(bg.opt("pattern"))
                return tops.mapIndexedNotNull { i, name ->
                    val f = file(name) ?: return@mapIndexedNotNull null
                    val repeat = when (pats.getOrNull(i)) {
                        "both" -> Repeat.BOTH
                        "horizontal" -> Repeat.HORIZONTAL
                        else -> Repeat.NONE
                    }
                    Layer(f, gravs.getOrNull(i).orEmpty(), repeat)
                }
            }

            val view = "chathistory.view.common"

            // 分頁圖示：新版在 tabBar.bottom.icon，舊版（LINE 8 時代）在 tabBar.item.朋友／聊天／更多
            // 收藏分頁借用 VOOM（舊版叫 timeline）的圖示
            // 通知分頁借用「通話」（舊版 call），沒有就用 LINE TODAY（舊版 news）
            val legacyTab = mapOf(
                "home" to "friend", "chat" to "talk", "wallet" to "more", "voom" to "timeline",
                "call" to "call", "today" to "news"
            )
            val tabIcons = listOf("home", "chat", "wallet", "voom", "call", "today").associateWith { tab ->
                val n = img("tabBar.bottom.icon", "$tab.normal.image") ?: img("tabBar.item.${legacyTab[tab]}", "normal.image")
                val s = img("tabBar.bottom.icon", "$tab.selected.image") ?: img("tabBar.item.${legacyTab[tab]}", "selected.image")
                n to s
            }

            // 頂端列：新式無縫圖 > 可伸縮的九宮格圖 > 舊式花紋
            val navBg = raw("navigationBar", "background.image") as? String
            val seamlessNine = img("navigationBar.seamless", "background.image.normal")
            val headerNine = seamlessNine?.takeIf { it.name.endsWith(".9.png") }
                ?: file(navBg)?.takeIf { it.name.endsWith(".9.png") }
            val headerPattern = file(navBg)?.takeIf { !it.name.endsWith(".9.png") }

            val titleColor = color("navigationBar", "title.text.color")
            val statusIcon = color("navigationBar.protector", "statusBar.icon.tintcolor")
            val tabNormal = color("tabBar.bottom", "text.color")
            val tabSelected = (raw("tabBar.bottom", "text.color.selected") as? String)?.let(::parseColor)

            LineThemeData(
                key = key,
                chatBackgroundColor = color(view, "background.color"),
                chatPattern = img(view, "background.image.normal") ?: img(view, "background.image"),
                chatTopImages = layers(view),
                recvBalloon = img("chathistory.balloon.text.recv", "background.image.normal")
                    ?: img("chathistory.balloon.recv", "background.image.normal"),
                recvPadding = padding("chathistory.balloon.text.recv"),
                sendBalloon = img("chathistory.balloon.text.send", "background.image.normal")
                    ?: img("chathistory.balloon.send", "background.image.normal"),
                sendPadding = padding("chathistory.balloon.text.send"),
                recvTextColor = color("chathistory.text.recv.msg", "text.color"),
                sendTextColor = color("chathistory.text.send.msg", "text.color"),
                timeColor = color("chathistory.common", "time.color"),
                nameColor = color("chathistory.common", "name.color"),
                dateBar = img("chathistory.common", "datebar.background.image"),
                dateTextColor = color("chathistory.common", "datebar.text.color"),
                sendLinkColor = color("chathistory.url.send.msg", "url.text.color")
                    ?: color("chathistory.text.send.msg", "prominent.text.color"),
                recvLinkColor = color("chathistory.url.recv.msg", "url.text.color")
                    ?: color("chathistory.text.recv.msg", "prominent.text.color"),
                sendUrlTitleColor = color("chathistory.url.send.msg", "title.text.color"),
                sendUrlSubColor = color("chathistory.url.send.msg", "sub.text.color"),
                recvUrlTitleColor = color("chathistory.url.recv.msg", "title.text.color"),
                recvUrlSubColor = color("chathistory.url.recv.msg", "sub.text.color"),
                chatFloatingButton = color("chathistory.common", "floating.button.background.tintcolor"),
                chatFloatingIcon = color("chathistory.common", "floating.button.icon.tintcolor"),
                inputBackground = img("chathistory.input", "background.image"),
                inputBackgroundPattern = raw("chathistory.input", "background.image.pattern").let { it == true || it == "true" },
                inputTextColor = color("chathistory.input", "inputText.color"),
                inputHintColor = color("chathistory.input", "inputText.hint"),
                sendButtonColor = color("chathistory.input", "sendButton.background.color")
                    ?: color("chathistory.input2", "sendButton.tintcolor"),
                // 新版打字區（input2）的相片按鈕圖；舊版主題只有 input 的相片圖示
                inputPhotoIcon = img("chathistory.input2", "photoButton.image")
                    ?: img("chathistory.input", "photoButton.icon.image"),
                inputPhotoIconSelected = img("chathistory.input2", "photoButton.image.selected"),
                inputIconTint = color("chathistory.input2", "addButton.tintcolor")
                    ?: color("chathistory.input2", "actionButton.tintcolor"),
                statusBarColor = color("navigationBar.protector", "statusBar.background.color")?.takeIf { it.alpha > 0f }
                    ?: color("navigationBar", "statusBar.background.color")
                    ?: color("navigationBar", "status.background.color"),
                statusIconsLight = statusIcon != null && statusIcon.luminance() > 0.5f,
                statusImage = img("navigationBar.seamless", "status.background.image"),
                headerLayers = layers("navigationBar.seamless"),
                headerNinePatch = headerNine,
                headerPattern = headerPattern,
                headerTitleColor = titleColor,
                headerButtonColor = color("navigationBar", "button.tintcolor"),
                tabPattern = img("tabBar.bottom", "background.image") ?: img("tabBar", "background.image"),
                // 舊版主題沒有分頁文字顏色：借用頂端列標題的顏色
                tabTextNormal = tabNormal ?: titleColor,
                tabTextSelected = tabSelected ?: tabNormal ?: titleColor,
                tabShadowNormal = color("tabBar.bottom", "text.shadow")?.takeIf { it.alpha > 0f },
                tabShadowSelected = (raw("tabBar.bottom", "text.shadow.selected") as? String)
                    ?.let(::parseColor)?.takeIf { it.alpha > 0f },
                tabIcons = tabIcons,
                systemNavLayers = layers("navigationBar.bottom.seamless"),
                listBackground = color("list.common", "background.color") ?: color("view.common", "background.color"),
                listNameColor = color("chatlist.item", "nameText.color") ?: color("list.common", "name.text.color"),
                listDescriptionColor = color("chatlist.item", "messageText.color") ?: color("list.common", "description.text.color"),
                listTimeColor = color("chatlist.item", "timeText.color"),
                dividerColor = color("list.common", "divider.background.color"),
                badgeBackground = color("chatlist.item", "messageCountText.background.tintcolor"),
                badgeText = color("chatlist.item", "messageCountText.color"),
                positiveButton = color("list.common", "positiveButton.background.color"),
                positiveButtonText = color("list.common", "positiveButton.text.color"),
                floatingButton = color("list.common", "floatingBtn.background.color"),
                floatingButtonIcon = color("list.common", "floatingBtn.icon.tintcolor"),
                newBackground = color("list.common", "new.background.color"),
                defaultUserAvatar = img("profile.thumbnail", "single.big.image"),
                defaultGroupAvatar = img("profile.thumbnail", "group.big.image"),
                zeroEmpty = file("zero_img_empty") ?: file("zero_img_empty.png"),
                zeroError = file("zero_img_error") ?: file("zero_img_error.png")
            )
        }.getOrNull()

        /** 清單或單一文字都轉成文字清單 */
        private fun strings(v: Any?): List<String> = when (v) {
            is JSONArray -> (0 until v.length()).map { v.optString(it) }
            is String -> listOf(v)
            else -> emptyList()
        }

        /** 巢狀的設定攤平成「a.b.c」的形式，方便查詢 */
        private fun flatten(o: JSONObject, prefix: String = "", out: MutableMap<String, Any> = mutableMapOf()): Map<String, Any> {
            o.keys().forEach { k ->
                val v = o.opt(k)
                val name = if (prefix.isEmpty()) k else "$prefix.$k"
                if (v is JSONObject) flatten(v, name, out) else if (v != null) out[name] = v
            }
            return out
        }

        /** #rrggbb 或 #aarrggbb */
        fun parseColor(s: String): Color? = runCatching { Color(android.graphics.Color.parseColor(s.trim())) }.getOrNull()
    }
}

/** 目前套用的 LINE 主題（null＝預設樣式） */
val LocalLineTheme = compositionLocalOf<LineThemeData?> { null }

/**
 * 主題圖片的原始密度：LINE 主題以 720 寬的螢幕（約 2 倍，xhdpi）為準製作，
 * 例如分頁圖示 128×150 在手機上約 64×75dp。
 */
const val THEME_DENSITY = DisplayMetrics.DENSITY_XHIGH

/** 主題圖片的原始像素換算成 dp */
fun themePxToDp(px: Int): Dp = (px * 160f / THEME_DENSITY).dp

object ThemeImages {
    private val cache = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    fun bitmap(file: File): Bitmap? {
        cache.get(file.path)?.let { return it }
        val b = runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull() ?: return null
        cache.put(file.path, b)
        return b
    }

    private val edgeColors = HashMap<String, Color?>()

    /** 圖片最上緣兩排像素的平均顏色（透明的不算）；找不到回傳 null */
    fun topEdgeColor(file: File): Color? = synchronized(edgeColors) {
        edgeColors.getOrPut(file.path) {
            val b = bitmap(file) ?: return@getOrPut null
            var r = 0L; var g = 0L; var bl = 0L; var n = 0L
            val rows = minOf(2, b.height)
            val step = maxOf(1, b.width / 200)
            for (y in 0 until rows) {
                var x = 0
                while (x < b.width) {
                    val px = b.getPixel(x, y)
                    if ((px ushr 24) > 200) {
                        r += (px shr 16) and 0xFF; g += (px shr 8) and 0xFF; bl += px and 0xFF; n++
                    }
                    x += step
                }
            }
            if (n == 0L) null else Color((r / n).toInt(), (g / n).toInt(), (bl / n).toInt())
        }
    }

    /** 依螢幕密度縮放過的圖（實際畫在畫面上的大小） */
    fun scaled(context: Context, file: File, zoom: Float = 1f): Bitmap? {
        val src = bitmap(file) ?: return null
        val f = context.resources.displayMetrics.densityDpi.toFloat() / THEME_DENSITY * zoom
        return resized(file, src, (src.width * f).roundToInt(), (src.height * f).roundToInt())
    }

    /** 等比例縮放到指定高度（例如頂端列的花紋要撐滿整條列） */
    fun scaledToHeight(file: File, heightPx: Int): Bitmap? {
        val src = bitmap(file) ?: return null
        if (heightPx <= 0) return null
        val w = (src.width * heightPx.toFloat() / src.height).roundToInt()
        return resized(file, src, w, heightPx)
    }

    private fun resized(file: File, src: Bitmap, w: Int, h: Int): Bitmap? {
        val width = w.coerceIn(1, 4096)
        val height = h.coerceIn(1, 4096)
        if (width == src.width && height == src.height) return src
        val k = "${file.path}#$width x $height"
        cache.get(k)?.let { return it }
        val b = runCatching { Bitmap.createScaledBitmap(src, width, height, true) }.getOrNull() ?: return null
        cache.put(k, b)
        return b
    }

    /** 九宮格圖片（Nine-patch）：檔案本身已帶有可拉伸區的資料 */
    fun ninePatch(context: Context, file: File): NinePatchDrawable? {
        val b = bitmap(file) ?: return null
        val chunk = b.ninePatchChunk ?: return null
        if (!NinePatch.isNinePatchChunk(chunk)) return null
        b.density = THEME_DENSITY
        return NinePatchDrawable(context.resources, b, chunk, Rect(), null).apply {
            setTargetDensity(context.resources.displayMetrics)
        }
    }

    fun clear() = cache.evictAll()
}

/** 用主題的圖片「重複鋪滿」當背景 */
fun Modifier.themePattern(file: File?, fallback: Color? = null): Modifier = composed {
    val context = LocalContext.current
    val bmp = remember(file?.path) { file?.let { ThemeImages.scaled(context, it)?.asImageBitmap() } }
    drawBehind {
        fallback?.let { drawRect(it) }
        if (bmp != null) {
            drawRect(ShaderBrush(ImageShader(bmp, TileMode.Repeated, TileMode.Repeated)))
        }
    }
}

/** 用九宮格圖片當背景（對話框、日期標籤） */
fun Modifier.themeNinePatch(file: File?): Modifier = composed {
    val context = LocalContext.current
    val drawable = remember(file?.path) { file?.let { ThemeImages.ninePatch(context, it) } }
    if (drawable == null) this else drawBehind {
        drawIntoCanvas { c ->
            drawable.setBounds(0, 0, size.width.toInt(), size.height.toInt())
            drawable.draw(c.nativeCanvas)
        }
    }
}

/**
 * 在 [left, top, right, bottom] 範圍內依位置畫一張圖。
 * NONE＝只畫一張；HORIZONTAL＝左右重複一排；BOTH＝從擺放的位置往四周重複鋪滿。
 * fillWidth：一張圖比範圍窄時，是否等比例放大到範圍寬度（大張背景插圖用）。
 */
internal fun DrawScope.drawLayer(
    bmp: ImageBitmap,
    layer: LineThemeData.Layer,
    left: Float, top: Float, right: Float, bottom: Float,
    fillWidth: Boolean = false
) {
    val areaW = right - left
    val areaH = bottom - top
    if (areaW <= 0f || areaH <= 0f) return
    var w = bmp.width.toFloat()
    var h = bmp.height.toFloat()
    if (layer.repeat == LineThemeData.Repeat.NONE && fillWidth && w < areaW) {
        h *= areaW / w
        w = areaW
    }
    val x = when (layer.horizontal) {
        -1 -> left
        1 -> right - w
        else -> left + (areaW - w) / 2f
    }
    val y = when {
        layer.bottom -> bottom - h
        layer.top -> top
        else -> top + (areaH - h) / 2f
    }
    clipRect(left, top, right, bottom) {
        when (layer.repeat) {
            LineThemeData.Repeat.NONE -> drawImage(
                bmp,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(bmp.width, bmp.height),
                dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
                dstSize = IntSize(w.roundToInt(), h.roundToInt())
            )
            LineThemeData.Repeat.HORIZONTAL -> translate(x, y) {
                drawRect(
                    ShaderBrush(ImageShader(bmp, TileMode.Repeated, TileMode.Clamp)),
                    topLeft = Offset(left - x, 0f),
                    size = Size(areaW, h)
                )
            }
            LineThemeData.Repeat.BOTH -> translate(x, y) {
                drawRect(
                    ShaderBrush(ImageShader(bmp, TileMode.Repeated, TileMode.Repeated)),
                    topLeft = Offset(left - x, top - y),
                    size = Size(areaW, areaH)
                )
            }
        }
    }
}

/** 聊天室的主題背景：底色＋重複花紋＋插圖（依主題指定的位置） */
@Composable
fun ThemeChatBackground(theme: LineThemeData, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val layers = remember(theme) {
        theme.chatTopImages.mapNotNull { l -> ThemeImages.scaled(context, l.file)?.let { l to it.asImageBitmap() } }
    }
    Box(
        modifier
            .themePattern(theme.chatPattern, theme.chatBackgroundColor)
            .drawBehind {
                layers.forEach { (layer, bmp) ->
                    drawLayer(bmp, layer, 0f, 0f, size.width, size.height, fillWidth = bmp.width >= size.width * 0.6f)
                }
            }
    )
}

/** 標題列：套用主題時背景透明（由 themeHeader 畫圖），文字與圖示用主題顏色 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun themedTopBarColors(): TopAppBarColors {
    val t = LocalLineTheme.current ?: return TopAppBarDefaults.topAppBarColors()
    val title = t.headerTitleColor ?: Color.Black
    val icon = t.headerButtonColor ?: title
    return TopAppBarDefaults.topAppBarColors(
        containerColor = Color.Transparent,
        scrolledContainerColor = Color.Transparent,
        titleContentColor = title,
        navigationIconContentColor = icon,
        actionIconContentColor = icon
    )
}

/**
 * 頂端應用程式列＋狀態列的主題背景（沒有套用主題時不做任何事）。依主題的寫法：
 * 1. 新式無縫圖：從底部往上鋪，連狀態列一起蓋住（寶可夢、史迪奇）
 * 2. 可伸縮的九宮格圖：狀態列另外用自己的圖或顏色（瑪利歐、屎蛋唐尼）
 * 3. 舊式花紋：左右重複、撐滿列的高度（小松先生）
 */
fun Modifier.themeHeader(extraPx: () -> Float = { 0f }): Modifier = composed {
    val t = LocalLineTheme.current
    if (t == null) {
        this
    } else {
        val context = LocalContext.current
        val density = LocalDensity.current
        val statusTop = WindowInsets.statusBars.getTop(density).toFloat()
        val statusNine = remember(t) { t.statusImage?.let { ThemeImages.ninePatch(context, it) } }
        val headerNine = remember(t) { t.headerNinePatch?.let { ThemeImages.ninePatch(context, it) } }
        val layers = remember(t) { t.headerLayers.mapNotNull { l -> ThemeImages.scaled(context, l.file)?.let { l to it } } }
        val fill = t.statusBarColor ?: t.listBackground
        // F18：下拉大標題時，圖上方空出來的地方用圖最上緣的顏色補滿（像天空往上延伸）
        val gapColor = remember(t) {
            val src = t.headerLayers.firstOrNull { it.repeat != LineThemeData.Repeat.BOTH }?.file
                ?: t.headerNinePatch ?: t.headerPattern
            src?.let { ThemeImages.topEdgeColor(it) } ?: t.statusBarColor ?: t.listBackground
        }
        drawBehind {
            val extra = extraPx().coerceIn(0f, size.height)
            val statusH = statusTop.coerceAtMost(size.height)
            // 一般標題列的高度（不含下拉展開的部分）：圖片依這個高度縮放，展開時大小不變、不會糊
            val barH = (size.height - statusH - extra).roundToInt().coerceAtLeast(1)
            fill?.let { drawRect(it) }
            fun drawStatus() {
                if (statusH <= 0f) return
                if (statusNine != null) drawIntoCanvas { c ->
                    statusNine.setBounds(0, 0, size.width.toInt(), statusH.roundToInt())
                    statusNine.draw(c.nativeCanvas)
                } else t.statusBarColor?.let { drawRect(it, size = Size(size.width, statusH)) }
            }
            /** 展開時：從狀態列下方到圖片上緣之間補色 */
            fun fillGap(imageTop: Float) {
                if (extra <= 0.5f) return
                val top = statusH
                val bottom = imageTop + 1f
                if (bottom > top) gapColor?.let { drawRect(it, topLeft = Offset(0f, top), size = Size(size.width, bottom - top)) }
            }
            when {
                layers.isNotEmpty() -> {
                    drawStatus()
                    val tiled = layers.any { it.first.repeat == LineThemeData.Repeat.BOTH }
                    layers.forEach { (layer, bmp) ->
                        when (layer.repeat) {
                            // 上下左右都能接的花紋：原本大小鋪滿整個區域（含展開部分）
                            LineThemeData.Repeat.BOTH ->
                                drawLayer(bmp.asImageBitmap(), layer, 0f, 0f, size.width, size.height)
                            else -> {
                                // 只左右重複的圖比列矮時，等比例放大到撐滿一般列的高度，避免上方露出空白
                                val img = if (layer.repeat == LineThemeData.Repeat.HORIZONTAL && bmp.height < barH) {
                                    ThemeImages.scaledToHeight(layer.file, barH) ?: bmp
                                } else bmp
                                val imgH = img.height.toFloat()
                                if (!tiled && layer.bottom) fillGap(size.height - imgH)
                                // 跟收起時一樣的位置，只是整體往下移 extra
                                drawLayer(img.asImageBitmap(), layer, 0f, extra, size.width, size.height)
                            }
                        }
                    }
                }
                headerNine != null -> {
                    drawStatus()
                    val top = statusH + extra
                    fillGap(top)
                    drawIntoCanvas { c ->
                        headerNine.setBounds(0, top.roundToInt(), size.width.toInt(), size.height.toInt())
                        headerNine.draw(c.nativeCanvas)
                    }
                }
                t.headerPattern != null -> {
                    drawStatus()
                    ThemeImages.scaledToHeight(t.headerPattern, barH)?.let { bmp ->
                        fillGap(size.height - bmp.height)
                        drawLayer(
                            bmp.asImageBitmap(),
                            LineThemeData.Layer(t.headerPattern, "bottom left", LineThemeData.Repeat.HORIZONTAL),
                            0f, statusH + extra, size.width, size.height
                        )
                    }
                }
                else -> drawStatus()
            }
        }
    }
}

/** 預設頭貼的大小基準 */
val ThemeAvatarFallbackSize: Dp = 44.dp
