package com.mokuyueh.msgboxkeeper2026.data

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import com.mokuyueh.msgboxkeeper2026.IShizukuFileService
import com.mokuyueh.msgboxkeeper2026.ShizukuFileService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlin.coroutines.resume

/**
 * 透過 Shizuku 讀取 LINE 聊天室資料夾裡的照片與影片（完整版的功能）。
 *
 * Android 11 起，一般 APP 不能讀別的 APP 的 Android/data 資料夾。
 * Shizuku 讓本 APP 用「ADB 身分」（和電腦接上手機下指令時一樣的權限）讀取，才讀得到。
 *
 * LINE 的照片影片放在 Android/data/jp.naver.line.android/files/chats/<聊天室ID>/messages/：
 * 檔名是 LINE 內部的流水號，「沒有後綴」＝原檔、「.thumb」＝縮圖、「.original」＝原始畫質（有開過才有）。
 * 直接讀檔不會讓對方看到「已讀」。
 *
 * 讀法：優先用 Shizuku 官方建議的常駐小服務（ShizukuFileService，一次列完、直接開檔，很快）；
 * 連不上時退回「下指令」的方式（慢一點，但一樣讀得到）。
 */
object ShizukuReader {
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val PERMISSION_REQUEST_CODE = 7301

    /** F3：直接打開 Shizuku App（官方版與 thedjchi 修改版套件名稱相同）；沒裝回傳 false */
    fun openShizukuApp(context: android.content.Context): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
            ?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) ?: return false
        return runCatching { context.startActivity(launch) }.isSuccess
    }
    /** thedjchi 修改版（支援 Android 17）的最新版下載頁 */
    const val FORK_RELEASES_URL = "https://github.com/thedjchi/Shizuku/releases/latest"
    /** Android 17（API 37）以上：官方版無法授權新 APP，只推薦修改版 */
    val officialUnsupported: Boolean get() = android.os.Build.VERSION.SDK_INT >= 37
    private const val LINE_CHATS = "/storage/emulated/0/Android/data/jp.naver.line.android/files/chats"

    /**
     * Android 10 以下：系統還沒擋 Android/data，不用 Shizuku，
     * 有「存取檔案」權限（READ_EXTERNAL_STORAGE）就能直接讀（Android 10 另外在設定裡註明沿用舊的存取方式）。
     */
    val direct: Boolean get() = android.os.Build.VERSION.SDK_INT <= 29

    private fun chatsRoot(): String =
        if (direct) android.os.Environment.getExternalStorageDirectory().path + "/Android/data/jp.naver.line.android/files/chats"
        else LINE_CHATS
    /** 小服務的版本：服務的程式改了就加一，Shizuku 才會換成新的 */
    private const val SERVICE_VERSION = 1

    enum class State { NOT_INSTALLED, NOT_RUNNING, TOO_OLD, NOT_GRANTED, READY }

    /**
     * 只要 Shizuku 服務有在執行，不管是官方版或社群修改版（例如支援 Android 17 的版本，套件名稱可能不同）都認得；
     * 沒在執行時，才用套件名稱分辨「未安裝」或「未啟動」。
     */
    fun state(context: Context): State {
        if (direct) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            return if (granted) State.READY else State.NOT_GRANTED
        }
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!running) {
            val installed = runCatching { context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0) }.isSuccess
            return if (installed) State.NOT_RUNNING else State.NOT_INSTALLED
        }
        if (runCatching { Shizuku.isPreV11() }.getOrDefault(true)) return State.TOO_OLD
        val granted = runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
        return if (granted) State.READY else State.NOT_GRANTED
    }

    fun requestPermission() {
        runCatching { Shizuku.requestPermission(PERMISSION_REQUEST_CODE) }
    }

    /**
     * 聊天室資料夾裡的一則：同一個流水號的原檔、縮圖、原始畫質合在一起。
     * time：縮圖存進手機的時間（收到訊息時 LINE 就會先下載縮圖，最接近訊息時間）；沒有縮圖就用原檔的時間。
     * kind：i＝照片、v＝影片、a＝語音、f＝其他檔案、?＝不知道（沒有原檔可以判斷）
     */
    data class Item(
        val id: String,
        val time: Long,
        val kind: Char,
        val size: Long,
        val hasThumb: Boolean,
        val hasPlain: Boolean,
        val hasOriginal: Boolean
    ) {
        val isVideo get() = kind == 'v'
        /** 相簿裡要顯示的：有縮圖的照片與影片（語音、一般檔案不列） */
        val isVisual get() = hasThumb && (kind == 'i' || kind == 'v' || kind == '?')
        fun thumbPath(chatId: String) = "${dir(chatId)}/$id.thumb"
        /** 大圖：有原始畫質用原始畫質，沒有用一般原檔 */
        fun fullPath(chatId: String) = "${dir(chatId)}/$id" + if (hasOriginal) ".original" else ""
        val canOpenFull get() = hasPlain || hasOriginal
    }

    sealed class ListResult {
        data class Ok(val items: List<Item>, val fileCount: Int) : ListResult()
        object NotReady : ListResult()
        object FolderMissing : ListResult()
        data class Blocked(val detail: String) : ListResult()
        data class Failed(val detail: String) : ListResult()
    }

    /** 從本 APP 的聊天室識別（jp.naver.line.android|chat|<ID>）取出 LINE 的聊天室 ID */
    fun chatIdOf(conversationKey: String): String? =
        conversationKey.substringAfter("|chat|", "").takeIf { it.isNotEmpty() && SAFE_ID.matches(it) }

    private val SAFE_ID = Regex("[A-Za-z0-9_-]+")

    private fun dir(chatId: String) = "${chatsRoot()}/$chatId/messages"

    // ── 常駐小服務 ──

    @Volatile private var service: IShizukuFileService? = null
    private val bindLock = Mutex()

    private suspend fun service(context: Context): IShizukuFileService? = bindLock.withLock {
        service?.takeIf { runCatching { it.asBinder().pingBinder() }.getOrDefault(false) }?.let { return@withLock it }
        service = null
        val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, ShizukuFileService::class.java.name))
            .daemon(false)
            .processNameSuffix("files")
            .version(SERVICE_VERSION)
        withContext(Dispatchers.Main) {
            withTimeoutOrNull(6000) {
                suspendCancellableCoroutine<IShizukuFileService?> { cont ->
                    val conn = object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                            val s = binder?.takeIf { it.pingBinder() }?.let { IShizukuFileService.Stub.asInterface(it) }
                            service = s
                            if (cont.isActive) cont.resume(s)
                        }
                        override fun onServiceDisconnected(name: ComponentName?) {
                            service = null
                        }
                    }
                    runCatching { Shizuku.bindUserService(args, conn) }
                        .onFailure { if (cont.isActive) cont.resume(null) }
                }
            }
        }
    }

    /** 列出聊天室資料夾裡的檔案，新的在前 */
    suspend fun list(context: Context, chatId: String): ListResult = withContext(Dispatchers.IO) {
        if (state(context) != State.READY) return@withContext ListResult.NotReady
        if (!SAFE_ID.matches(chatId)) return@withContext ListResult.Failed("bad chat id")
        // 每行：時間(毫秒) 大小 種類 檔名
        val lines: List<String> = (if (direct) {
            when (val out = runCatching { com.mokuyueh.msgboxkeeper2026.listFolderText(dir(chatId)) }
                .getOrElse { return@withContext ListResult.Failed("${it.javaClass.simpleName}: ${it.message}") }) {
                "!missing" -> return@withContext ListResult.FolderMissing
                "!denied" -> return@withContext ListResult.Blocked("denied")
                else -> out.lines()
            }
        } else null) ?: service(context)?.let { s ->
            val out = runCatching { s.list(dir(chatId)) }
                .getOrElse { return@withContext ListResult.Failed("${it.javaClass.simpleName}: ${it.message}") }
            when (out) {
                "!missing" -> return@withContext ListResult.FolderMissing
                "!denied" -> return@withContext ListResult.Blocked("denied")
                else -> out.lines()
            }
        } ?: run {
            // 退回下指令的方式（沒有種類資訊，種類記成「?」）
            val r = runCatching {
                exec("cd '${dir(chatId)}' && find . -maxdepth 1 -type f -exec stat -c '%Y %s %n' {} +")
            }.getOrElse { return@withContext ListResult.Failed("${it.javaClass.simpleName}: ${it.message}") }
            if (r.exit != 0) {
                val err = r.stderr
                return@withContext when {
                    err.contains("No such file", true) -> ListResult.FolderMissing
                    err.contains("Permission denied", true) || err.contains("not permitted", true) -> ListResult.Blocked(err.trim())
                    else -> ListResult.Failed("exit ${r.exit}: ${err.trim()}")
                }
            }
            String(r.stdout, Charsets.UTF_8).lines().mapNotNull { line ->
                val p = line.split(' ', limit = 3)
                if (p.size < 3) null else "${(p[0].toLongOrNull() ?: 0) * 1000} ${p[1]} ? ${p[2].removePrefix("./")}"
            }
        }
        data class F(val time: Long, val size: Long, val kind: Char, val name: String)
        val files = lines.mapNotNull { line ->
            val p = line.split(' ', limit = 4)
            if (p.size < 4) return@mapNotNull null
            F(p[0].toLongOrNull() ?: return@mapNotNull null, p[1].toLongOrNull() ?: 0, p[2].firstOrNull() ?: '?', p[3])
        }
        val items = files.groupBy { it.name.substringBefore('.') }.map { (id, fs) ->
            val thumb = fs.firstOrNull { it.name == "$id.thumb" }
            val plain = fs.firstOrNull { it.name == id }
            Item(
                id = id,
                time = thumb?.time ?: plain?.time ?: fs.maxOf { it.time },
                kind = plain?.kind ?: '?',
                size = plain?.size ?: 0,
                hasThumb = thumb != null,
                hasPlain = plain != null,
                hasOriginal = fs.any { it.name == "$id.original" }
            )
        }.sortedByDescending { it.time }
        ListResult.Ok(items, files.size)
    }

    /** 打開一個檔案來讀（呼叫的地方負責關閉） */
    suspend fun open(context: Context, path: String): InputStream? = withContext(Dispatchers.IO) {
        if (state(context) != State.READY) return@withContext null
        if (direct) return@withContext runCatching { java.io.File(path).inputStream() as InputStream }.getOrNull()
        service(context)?.let { s ->
            runCatching { ParcelFileDescriptor.AutoCloseInputStream(s.open(path)) }.getOrNull()?.let { return@withContext it }
        }
        runCatching {
            val r = exec("cat '${path.replace("'", "")}'")
            if (r.exit == 0) ByteArrayInputStream(r.stdout) else null
        }.getOrNull()
    }

    /** 讀出整個檔案（縮圖等小檔案用） */
    suspend fun read(context: Context, path: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { open(context, path)?.use { it.readBytes() } }.getOrNull()
    }

    private class ExecResult(val exit: Int, val stdout: ByteArray, val stderr: String)

    /** 退回用：以 Shizuku 的 ADB 身分執行一行指令（Shizuku 13 已不公開這個方法，所以直接呼叫） */
    private fun exec(cmd: String): ExecResult {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        )
        m.isAccessible = true
        val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as ShizukuRemoteProcess
        var err = ""
        val errThread = Thread { err = runCatching { p.errorStream.readBytes().toString(Charsets.UTF_8) }.getOrDefault("") }
        errThread.start()
        val out = p.inputStream.readBytes()
        val exit = p.waitFor()
        errThread.join(2000)
        return ExecResult(exit, out, err)
    }
}
