package com.mokuyueh.msgboxkeeper2026

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

data class PermissionState(
    val listener: Boolean,
    val postNotifications: Boolean,
    val battery: Boolean
) {
    val allGood: Boolean get() = listener && postNotifications && battery
}

/** 檢查各項權限，以及打開對應的系統設定頁 */
object Permissions {

    fun check(context: Context) = PermissionState(
        listener = NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName),
        postNotifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
        battery = context.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName)
    )

    /** 直接開到本 APP 的「通知存取權」開關（Android 11 以上），否則開到總列表 */
    fun openListenerSettings(context: Context) {
        val list = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(context, LineNotificationListener::class.java).flattenToString()
            )
            start(context, detail, list)
        } else {
            start(context, list, null)
        }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        start(context, intent, appDetails(context))
    }

    /** 尚未設定時跳出系統的「允許不受限制」對話框；已設定則開到 APP 資訊頁 */
    @SuppressLint("BatteryLife")
    fun openBatterySettings(context: Context) {
        val alreadyUnrestricted = check(context).battery
        if (alreadyUnrestricted) {
            start(context, appDetails(context), null)
        } else {
            val request = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + context.packageName)
            )
            start(context, request, appDetails(context))
        }
    }

    private fun appDetails(context: Context) = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:" + context.packageName)
    )

    private fun start(context: Context, intent: Intent, fallback: Intent?) {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            if (fallback != null) start(context, fallback, null)
        } catch (e: SecurityException) {
            if (fallback != null) start(context, fallback, null)
        }
    }
}
