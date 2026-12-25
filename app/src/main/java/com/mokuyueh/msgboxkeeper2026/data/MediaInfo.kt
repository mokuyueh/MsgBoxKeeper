package com.mokuyueh.msgboxkeeper2026.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import android.util.Size
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 相簿裡的一張照片或一部影片 */
data class GalleryItem(
    val uri: Uri,
    val kind: Attachment.Kind,
    val dateAdded: Long,
    val durationMs: Long,
    val bucketId: String?,
    val bucketName: String?,
    val mime: String?,
    val size: Long,
    val name: String?
) {
    fun toAttachment() = Attachment(kind, uri.toString(), name, size, mime, copied = false, durationMs = durationMs)
}

/** 相簿（相片和影片）讀取、縮圖與影片長度 */
object MediaInfo {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** 最近的照片（includeVideo＝也列出影片），新的在前；bucketId＝只看某個相簿 */
    suspend fun gallery(context: Context, includeVideo: Boolean, limit: Int = 1500): List<GalleryItem> = withContext(Dispatchers.IO) {
        val uri = MediaStore.Files.getContentUri("external")
        val types = buildList {
            add(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE)
            if (includeVideo) add(MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO)
        }
        val selection = MediaStore.Files.FileColumns.MEDIA_TYPE + " IN (" + types.joinToString(",") + ")"
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            // 用 Images 的欄位名稱（API 26 就有；字串和 MediaColumns 的一樣）
            MediaStore.Images.ImageColumns.BUCKET_ID,
            MediaStore.Images.ImageColumns.BUCKET_DISPLAY_NAME,
            MediaStore.Video.VideoColumns.DURATION
        )
        val out = ArrayList<GalleryItem>()
        runCatching {
            context.contentResolver.query(uri, projection, selection, null, MediaStore.Files.FileColumns.DATE_ADDED + " DESC")?.use { c ->
                while (c.moveToNext() && out.size < limit) {
                    val id = c.getLong(0)
                    val isVideo = c.getInt(1) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                    val itemUri = ContentUris.withAppendedId(
                        if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id
                    )
                    out.add(
                        GalleryItem(
                            uri = itemUri,
                            kind = if (isVideo) Attachment.Kind.VIDEO else Attachment.Kind.IMAGE,
                            dateAdded = c.getLong(2) * 1000,
                            durationMs = if (isVideo && !c.isNull(8)) c.getLong(8) else 0,
                            bucketId = c.getString(6),
                            bucketName = c.getString(7),
                            mime = c.getString(3),
                            size = if (c.isNull(4)) 0 else c.getLong(4),
                            name = c.getString(5)
                        )
                    )
                }
            }
        }
        out
    }

    fun cached(key: String): Bitmap? = cache.get(key)

    /** 縮圖：先用系統做好的縮圖，不行再自己縮小讀取（不另外存檔） */
    suspend fun thumbnail(context: Context, uri: Uri, kind: Attachment.Kind, sizePx: Int): Bitmap? = withContext(Dispatchers.IO) {
        val key = "$uri@$sizePx"
        cache.get(key)?.let { return@withContext it }
        val bmp = runCatching {
            if (Build.VERSION.SDK_INT >= 29) context.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null) else null
        }.getOrNull() ?: when (kind) {
            Attachment.Kind.VIDEO -> videoFrame(context, uri, sizePx)
            Attachment.Kind.IMAGE -> decodeScaled(context, uri, sizePx)
            Attachment.Kind.FILE -> null
        }
        bmp?.also { cache.put(key, it) }
    }

    /** 放大看圖用：縮到最長邊不超過 maxPx，並照照片記錄的方向轉正（手機直拿拍的照片才不會躺倒） */
    suspend fun decodeScaled(context: Context, uri: Uri, maxPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxPx || bounds.outHeight / (sample * 2) >= maxPx) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return@runCatching null
            rotateByExif(bmp, orientation(context, uri))
        }.getOrNull()
    }

    /** 照片記錄的方向（EXIF Orientation）；讀不到就當作正常 */
    private fun orientation(context: Context, uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

    private fun rotateByExif(bmp: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
            else -> return bmp
        }
        return runCatching { Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true) }.getOrDefault(bmp)
    }

    /** 圖片資訊：名稱、位置、大小、解析度、時間、相機與拍攝參數、GPS；查不到的項目是 null */
    data class Details(
        val name: String?,
        val path: String?,
        val size: Long,
        val width: Int,
        val height: Int,
        val modified: Long?,
        val taken: Long?,
        val camera: String?,
        val settings: String?,
        val lat: Double?,
        val lng: Double?
    )

    suspend fun details(context: Context, uri: Uri, fallbackName: String?, fallbackSize: Long): Details = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var name: String? = null
        var path: String? = null
        var size = 0L
        var width = 0
        var height = 0
        var modified: Long? = null
        var taken: Long? = null
        if (uri.authority == MediaStore.AUTHORITY) {
            val cols = buildList {
                add(MediaStore.MediaColumns.DISPLAY_NAME)
                add(MediaStore.MediaColumns.SIZE)
                add(MediaStore.MediaColumns.WIDTH)
                add(MediaStore.MediaColumns.HEIGHT)
                add(MediaStore.MediaColumns.DATE_MODIFIED)
                add(MediaStore.MediaColumns.DATA) // 舊欄位（已不建議使用），只讀取完整路徑顯示用
                add(MediaStore.Images.ImageColumns.DATE_TAKEN)
                if (Build.VERSION.SDK_INT >= 29) add(MediaStore.MediaColumns.RELATIVE_PATH)
            }.toTypedArray()
            runCatching {
                resolver.query(uri, cols, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        fun str(i: Int) = if (c.isNull(i)) null else c.getString(i)
                        fun lng(i: Int) = if (c.isNull(i)) null else c.getLong(i)
                        name = str(0)
                        size = lng(1) ?: 0L
                        width = lng(2)?.toInt() ?: 0
                        height = lng(3)?.toInt() ?: 0
                        modified = lng(4)?.takeIf { it > 0 }?.times(1000)
                        path = str(5)
                        taken = lng(6)?.takeIf { it > 0 }
                        if (path == null && cols.size > 7) str(7)?.let { rel -> path = "/storage/emulated/0/" + rel + (name ?: "") }
                    }
                }
            }
        } else {
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        name = c.getString(0)
                        size = if (c.isNull(1)) 0L else c.getLong(1)
                    }
                }
            }
        }
        // 解析度：資料庫沒記錄就自己量
        if (width <= 0 || height <= 0) runCatching {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            width = o.outWidth
            height = o.outHeight
        }

        // 拍攝資訊（EXIF）：要讀 GPS 得先拿到「原始檔」（Android 10 以上需要「存取相片位置」權限）
        val exif = runCatching {
            val original = if (Build.VERSION.SDK_INT >= 29 && uri.authority == MediaStore.AUTHORITY)
                runCatching { MediaStore.setRequireOriginal(uri) }.getOrNull() else null
            (original?.let { o -> runCatching { resolver.openInputStream(o)?.use { ExifInterface(it) } }.getOrNull() })
                ?: resolver.openInputStream(uri)?.use { ExifInterface(it) }
        }.getOrNull()
        var camera: String? = null
        var settings: String? = null
        var lat: Double? = null
        var lng: Double? = null
        if (exif != null) {
            val rot = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            if (rot == ExifInterface.ORIENTATION_ROTATE_90 || rot == ExifInterface.ORIENTATION_ROTATE_270 ||
                rot == ExifInterface.ORIENTATION_TRANSPOSE || rot == ExifInterface.ORIENTATION_TRANSVERSE
            ) { val w = width; width = height; height = w }
            if (taken == null) exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)?.let { t ->
                taken = runCatching { java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.US).parse(t)?.time }.getOrNull()
            }
            val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
            val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
            camera = when {
                model.isEmpty() -> make.ifEmpty { null }
                make.isEmpty() || model.startsWith(make, ignoreCase = true) -> model
                else -> "$make $model"
            }
            val parts = mutableListOf<String>()
            exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, 0.0).takeIf { it > 0 }?.let { parts.add("f/" + trim1(it)) }
            exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, 0.0).takeIf { it > 0 }?.let { e ->
                parts.add(if (e >= 1) trim1(e) + "s" else "1/" + Math.round(1 / e) + "s")
            }
            exif.getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, 0).takeIf { it > 0 }?.let { parts.add("ISO $it") }
            exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0).takeIf { it > 0 }?.let { parts.add(trim1(it) + "mm") }
            settings = parts.joinToString("  ").ifEmpty { null }
            exif.latLong?.let { ll -> if (ll[0] != 0.0 || ll[1] != 0.0) { lat = ll[0]; lng = ll[1] } }
        }
        Details(
            name = name ?: fallbackName,
            path = path,
            size = if (size > 0) size else fallbackSize,
            width = width.coerceAtLeast(0),
            height = height.coerceAtLeast(0),
            modified = modified,
            taken = taken,
            camera = camera,
            settings = settings,
            lat = lat,
            lng = lng
        )
    }

    private fun trim1(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)

    private fun videoFrame(context: Context, uri: Uri, sizePx: Int): Bitmap? = runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, uri)
            val frame = r.getFrameAtTime(0) ?: return@runCatching null
            val scale = sizePx.toFloat() / maxOf(frame.width, frame.height)
            if (scale < 1f) Bitmap.createScaledBitmap(frame, (frame.width * scale).toInt().coerceAtLeast(1), (frame.height * scale).toInt().coerceAtLeast(1), true)
            else frame
        } finally {
            r.release()
        }
    }.getOrNull()

    fun videoDuration(context: Context, uri: Uri): Long = runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, uri)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            r.release()
        }
    }.getOrDefault(0L)
}
