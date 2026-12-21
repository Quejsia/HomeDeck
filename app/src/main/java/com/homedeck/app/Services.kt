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

/** Lets HomeDeck open the notification shade and lock the screen. Does not read anything. */
class GestureService : AccessibilityService() {
    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    companion object {
        @Volatile
        var instance: GestureService? = null
    }
}

/** Counts unread notifications per app for the hex badges. Only counts, never stores text. */
class BadgeService : NotificationListenerService() {
    override fun onListenerConnected() {
        refresh()
    }

    override fun onListenerDisconnected() {
        BadgeCounts.counts.clear()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refresh()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refresh()
    }

    private fun refresh() {
        try {
            val map = HashMap<String, Int>()
            val active = activeNotifications
            if (active != null) {
                for (n in active) {
                    val summary = (n.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
                    if (n.isOngoing || summary) continue
                    map[n.packageName] = (map[n.packageName] ?: 0) + 1
                }
            }
            BadgeCounts.counts.clear()
            BadgeCounts.counts.putAll(map)
        } catch (ex: Exception) {
            // service not ready yet
        }
    }
}

private fun newTask(intent: Intent): Intent = intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

fun openAccessibility(ctx: Context) {
    try {
        ctx.startActivity(newTask(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
    } catch (ex: Exception) {
    }
}

fun openNotificationAccess(ctx: Context) {
    try {
        ctx.startActivity(newTask(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
    } catch (ex: Exception) {
    }
}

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
    val svc = GestureService.instance
    if (svc != null) {
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
        return
    }
    try {
        val bar = ctx.getSystemService("statusbar") ?: return
        bar.javaClass.getMethod("expandNotificationsPanel").invoke(bar)
    } catch (ex: Exception) {
        // not allowed on this phone; the Accessibility option is the fallback
    }
}

fun lockScreen(ctx: Context) {
    val svc = GestureService.instance
    if (svc != null && Build.VERSION.SDK_INT >= 28) {
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
    } else {
        Toast.makeText(ctx, "Turn on HomeDeck in Accessibility settings first", Toast.LENGTH_LONG).show()
        openAccessibility(ctx)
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
