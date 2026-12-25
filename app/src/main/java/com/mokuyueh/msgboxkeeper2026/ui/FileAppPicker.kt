package com.mokuyueh.msgboxkeeper2026.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mokuyueh.msgboxkeeper2026.R
import com.mokuyueh.msgboxkeeper2026.ui.theme.AlertDialog

/** 手機裡一個能「幫別的 APP 選檔案」的 APP（檔案管理員等） */
class FileApp(val label: String, val icon: ImageBitmap?, val component: ComponentName)

/**
 * 列出手機裡能提供檔案的 APP：我的檔案、Solid Explorer、系統「檔案」…。
 * 新版 Android 會把「選檔案」固定交給系統的「檔案」APP（DocumentsUI），
 * 所以由本 APP 自己列清單、指定要打開哪一個，就不會被強制用「檔案」開啟。
 */
fun fileApps(context: Context): List<FileApp> {
    val pm = context.packageManager
    fun query(openable: Boolean): List<ResolveInfo> {
        val intent = Intent(Intent.ACTION_GET_CONTENT).setType("*/*")
        if (openable) intent.addCategory(Intent.CATEGORY_OPENABLE)
        return runCatching {
            if (Build.VERSION.SDK_INT >= 33) pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            else pm.queryIntentActivities(intent, 0)
        }.getOrDefault(emptyList())
    }
    // 先找標明「可以打開檔案內容」的；太少的話放寬條件再找一次
    var found = query(true)
    if (found.size <= 1) found = (found + query(false)).distinctBy { it.activityInfo.packageName + "/" + it.activityInfo.name }
    return found
        .filter { it.activityInfo.packageName != context.packageName && it.activityInfo.exported }
        .distinctBy { it.activityInfo.packageName }
        .map { ri ->
            FileApp(
                label = ri.loadLabel(pm).toString(),
                icon = runCatching { drawableToBitmap(ri.loadIcon(pm))?.asImageBitmap() }.getOrNull(),
                component = ComponentName(ri.activityInfo.packageName, ri.activityInfo.name)
            )
        }
        .sortedBy { it.label.lowercase() }
}

private fun drawableToBitmap(d: android.graphics.drawable.Drawable): Bitmap? {
    val w = d.intrinsicWidth.takeIf { it > 0 } ?: 96
    val h = d.intrinsicHeight.takeIf { it > 0 } ?: 96
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    d.setBounds(0, 0, w, h)
    d.draw(c)
    return bmp
}

/** 指定由哪個 APP 選檔案（可多選） */
fun fileAppIntent(app: FileApp): Intent =
    Intent(Intent.ACTION_GET_CONTENT)
        .setType("*/*")
        .addCategory(Intent.CATEGORY_OPENABLE)
        .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        .setComponent(app.component)

/** 選擇要用哪個 APP 選檔案 */
@Composable
fun FileAppDialog(apps: List<FileApp>, onPick: (FileApp) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.keep_pick_file_app)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(apps, key = { it.component.flattenToString() }) { app ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(app) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (app.icon != null) Image(app.icon, contentDescription = null, modifier = Modifier.size(40.dp))
                        else Spacer(Modifier.size(40.dp))
                        Spacer(Modifier.width(14.dp))
                        Column { Text(app.label, style = MaterialTheme.typography.bodyLarge) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
