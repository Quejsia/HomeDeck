package com.homedeck.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppEntry(
    val key: String,
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: ImageBitmap,
)

class AppRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("homedeck", Context.MODE_PRIVATE)

    suspend fun loadApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        infos
            .filter { it.activityInfo.packageName != context.packageName }
            .map { ri ->
                val pkg = ri.activityInfo.packageName
                val act = ri.activityInfo.name
                AppEntry(
                    key = "$pkg/$act",
                    packageName = pkg,
                    activityName = act,
                    label = ri.loadLabel(pm).toString(),
                    icon = ri.loadIcon(pm).toBitmap(144, 144).asImageBitmap(),
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    // ---- hidden apps ----
    fun hidden(): Set<String> = HashSet(prefs.getStringSet("hidden", emptySet()) ?: emptySet())

    fun saveHidden(set: Set<String>) {
        prefs.edit().putStringSet("hidden", HashSet(set)).apply()
    }

    // ---- dock ----
    fun dockInitialized(): Boolean = prefs.contains("dock")

    fun dock(): List<String> =
        (prefs.getString("dock", "") ?: "").split("|").filter { it.isNotBlank() }

    fun saveDock(keys: List<String>) {
        prefs.edit().putString("dock", keys.joinToString("|")).apply()
    }

    /** Picks Phone, Messages, Browser, Camera if the phone has them. */
    fun defaultDock(apps: List<AppEntry>): List<String> {
        val pm = context.packageManager
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            Intent("android.media.action.IMAGE_CAPTURE"),
        )
        val result = mutableListOf<String>()
        for (i in intents) {
            val pkg = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            if (pkg == null || pkg == "android") continue
            val app = apps.firstOrNull { it.packageName == pkg && it.key !in result } ?: continue
            result += app.key
        }
        return result
    }

    // ---- custom names ----
    fun labels(apps: List<AppEntry>): Map<String, String> =
        apps.mapNotNull { a -> prefs.getString("label:${a.key}", null)?.let { a.key to it } }.toMap()

    fun saveLabel(key: String, label: String?) {
        val e = prefs.edit()
        if (label.isNullOrBlank()) e.remove("label:$key") else e.putString("label:$key", label.trim())
        e.apply()
    }
}
