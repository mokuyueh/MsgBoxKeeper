package com.mokuyueh.msgboxkeeper2026.data

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream

/**
 * 手機裡看得到的 MsgBoxKeeper 資料夾：
 * 照片、影片存到 Pictures／MsgBoxKeeper（相簿裡會多一個 MsgBoxKeeper 相簿），
 * 其他檔案存到 Download／MsgBoxKeeper（「我的檔案」等檔案管理員看得到）。
 * 用 Android 的媒體庫（MediaStore）存，不需要額外的權限；Android 10 以上才支援。
 */
object PublicFolder {
    const val FOLDER = "MsgBoxKeeper"

    val supported get() = Build.VERSION.SDK_INT >= 29

    /** 存一個檔案，回傳它在手機裡的位置；不支援或失敗回傳 null（呼叫的地方改存到 APP 裡） */
    fun save(context: Context, input: InputStream, name: String, mime: String?, kind: Attachment.Kind): Uri? {
        if (Build.VERSION.SDK_INT < 29) return null
        val resolver = context.contentResolver
        val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
        val (collection, relative) = when (kind) {
            Attachment.Kind.IMAGE -> MediaStore.Images.Media.getContentUri(volume) to Environment.DIRECTORY_PICTURES
            Attachment.Kind.VIDEO -> MediaStore.Video.Media.getContentUri(volume) to Environment.DIRECTORY_PICTURES
            Attachment.Kind.FILE -> MediaStore.Downloads.getContentUri(volume) to Environment.DIRECTORY_DOWNLOADS
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime ?: "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$relative/$FOLDER")
            // 寫完之前先標成「處理中」，相簿不會顯示寫到一半的檔案
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val item = resolver.insert(collection, values) ?: return null
        return try {
            resolver.openOutputStream(item)?.use { out -> input.copyTo(out) } ?: throw IOException("no output")
            resolver.update(item, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            item
        } catch (e: Exception) {
            runCatching { resolver.delete(item, null, null) }
            null
        }
    }

    fun sizeOf(context: Context, uri: Uri): Long = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L
        } ?: 0L
    }.getOrDefault(0L)
}

/**
 * 收藏看圖的「刪除原始檔案」：把手機裡的照片移到垃圾桶（Android 11 以上，相簿的垃圾桶 30 天內救得回來）。
 * 別的 APP 拍的照片需要使用者在系統的確認視窗按允許（NeedsConfirm）。
 */
object OriginalFiles {
    sealed class Result {
        object Done : Result()
        class NeedsConfirm(val sender: IntentSender) : Result()
        object Failed : Result()
    }

    suspend fun trash(context: Context, a: Attachment): Result = withContext(Dispatchers.IO) {
        // 存在 APP 裡的複本：刪除記錄時會一起刪掉
        if (a.copied) return@withContext Result.Done
        // 原檔早就不見了：只要刪記錄
        if (!KeepStore.exists(context, a)) return@withContext Result.Done
        val uri = Uri.parse(a.uri)
        if (uri.authority != MediaStore.AUTHORITY) return@withContext Result.Failed
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= 30) {
            // 本 APP 自己存的（MsgBoxKeeper 資料夾）可以直接移到垃圾桶
            val moved = runCatching {
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_TRASHED, 1) }, null, null) > 0
            }.getOrDefault(false)
            if (moved) return@withContext Result.Done
            // 別的 APP 的照片：請系統跳出確認視窗
            return@withContext runCatching {
                Result.NeedsConfirm(MediaStore.createTrashRequest(resolver, listOf(uri), true).intentSender)
            }.getOrDefault(Result.Failed)
        }
        // Android 10 以下沒有垃圾桶：直接刪除
        try {
            if (resolver.delete(uri, null, null) > 0) Result.Done else Result.Failed
        } catch (e: SecurityException) {
            if (Build.VERSION.SDK_INT >= 29 && e is RecoverableSecurityException) Result.NeedsConfirm(e.userAction.actionIntent.intentSender)
            else Result.Failed
        }
    }

    /** Android 10：使用者在系統視窗允許後再刪一次 */
    suspend fun deleteAfterConfirm(context: Context, a: Attachment): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= 30) return@withContext true // 系統已經移到垃圾桶
        runCatching { context.contentResolver.delete(Uri.parse(a.uri), null, null) > 0 }.getOrDefault(false)
    }
}
