package com.homedeck.app

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.provider.CalendarContract
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

private fun newTask(intent: Intent): Intent = intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

fun openWallpaper(ctx: Context) {
    try {
        val launch = ctx.packageManager.getLaunchIntentForPackage("com.wallshare.app")
        if (launch != null) {
            ctx.startActivity(newTask(launch))
        } else {
            val chooser = Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper")
            ctx.startActivity(newTask(chooser))
        }
    } catch (ex: Exception) {
    }
}

fun expandNotifications(ctx: Context) {
    try {
        val bar = ctx.getSystemService("statusbar") ?: return
        bar.javaClass.getMethod("expandNotificationsPanel").invoke(bar)
    } catch (ex: Exception) {
        // not allowed on this phone
    }
}

data class BatteryInfo(val percent: Int, val charging: Boolean)

fun readBattery(ctx: Context): BatteryInfo? {
    val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
    val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    if (level < 0 || scale <= 0) return null
    val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL
    return BatteryInfo(level * 100 / scale, charging)
}

data class NextEvent(val title: String, val begin: Long)

fun hasCalendarPermission(ctx: Context): Boolean =
    ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

fun readNextEvent(ctx: Context): NextEvent? {
    if (!hasCalendarPermission(ctx)) return null
    return try {
        val now = System.currentTimeMillis()
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, now)
        ContentUris.appendId(builder, now + 24L * 60L * 60L * 1000L)
        val cursor = ctx.contentResolver.query(
            builder.build(),
            arrayOf(
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.ALL_DAY,
            ),
            null,
            null,
            CalendarContract.Instances.BEGIN + " ASC",
        )
        var result: NextEvent? = null
        if (cursor != null) {
            cursor.use { c ->
                while (result == null && c.moveToNext()) {
                    if (c.getInt(2) == 1) continue
                    result = NextEvent(c.getString(0) ?: "Event", c.getLong(1))
                }
            }
        }
        result
    } catch (ex: Exception) {
        null
    }
}
