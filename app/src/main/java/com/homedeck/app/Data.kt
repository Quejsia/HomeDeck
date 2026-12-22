package com.homedeck.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.util.LruCache
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.Dispatchers
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.withContext

/** Unread notification counts per package, filled by BadgeService. */
object BadgeCounts {
    val counts = mutableStateMapOf<String, Int>()
}

val GROUP_ORDER = listOf("Social", "Games", "Media", "Work", "Money", "Tools", "Other")

data class AppEntry(
    val key: String,
    val component: ComponentName,
    val pkg: String,
    val label: String,
    val icon: ImageBitmap,
    val group: String,
)

private val MONEY = listOf(
    "gcash", "paymaya", "com.maya", "bank", "bdo", "bpi", "paypal", "wallet",
    "coins", "gotyme", "cimb", "seabank", "finance", "gpay",
)
private val SOCIAL = listOf(
    "facebook", "instagram", "whatsapp", "telegram", "twitter", "tiktok",
    "musically", "ugc.trill", "snapchat", "messenger", "discord", "reddit",
    "viber", "wechat", "jp.naver.line", "pinterest", "linkedin",
)
private val GAMES = listOf(
    "game", "supercell", "mobile.legends", "moba", "mojang", "minecraft",
    "roblox", "garena", "netease", "xbox", "pubg", "freefire", "clashofclans",
)
private val MEDIA = listOf(
    "camera", "gallery", "photos", "music", "video", "youtube", "spotify",
    "netflix", "player", "podcast", "radio", "soundcloud", "twitch", "capcut", "vlc",
)
private val WORK = listOf(
    "docs", "sheets", "slides", "excel", "powerpoint", "office", "calendar",
    "gmail", "outlook", "notes", "slack", "zoom", "teams", "classroom",
    "notion", "trello", "onedrive", "evernote", "scanner", "pdf", "grammarly",
)
private val TOOLS = listOf(
    "settings", "calculator", "clock", "files", "filemanager", "contacts",
    "dialer", "phone", "mms", "messaging", "chrome", "browser", "vending",
    "termux", "userland", "vpn", "cloudflare", "cleaner", "security",
    "backup", "weather", "compass", "recorder", "flashlight",
)

fun autoGroup(pkg: String, label: String, ai: ApplicationInfo): String {
    val text = "$pkg $label".lowercase()
    fun hit(words: List<String>): Boolean = words.any { text.contains(it) }
    val cat = ai.category
    val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    return when {
        cat == ApplicationInfo.CATEGORY_GAME -> "Games"
        hit(MONEY) -> "Money"
        hit(SOCIAL) -> "Social"
        hit(GAMES) -> "Games"
        hit(MEDIA) -> "Media"
        hit(WORK) -> "Work"
        hit(TOOLS) -> "Tools"
        cat == ApplicationInfo.CATEGORY_SOCIAL -> "Social"
        cat == ApplicationInfo.CATEGORY_AUDIO -> "Media"
        cat == ApplicationInfo.CATEGORY_VIDEO -> "Media"
        cat == ApplicationInfo.CATEGORY_IMAGE -> "Media"
        cat == ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Work"
        isSystem -> "Tools"
        else -> "Other"
    }
}

private const val ICON_PX = 112

/** Keeps decoded icons between reloads, capped at 10 MB. */
private val iconCache = object : LruCache<String, ImageBitmap>(10 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}

private fun cachedIcon(cacheKey: String, load: () -> Drawable): ImageBitmap {
    iconCache.get(cacheKey)?.let { return it }
    val bitmap = load().toBitmap(ICON_PX, ICON_PX).asImageBitmap()
    iconCache.put(cacheKey, bitmap)
    return bitmap
}

private fun entryOf(
    component: ComponentName,
    label: String,
    info: ApplicationInfo,
    icon: () -> Drawable,
): AppEntry {
    val key = component.flattenToString()
    return AppEntry(
        key = key,
        component = component,
        pkg = component.packageName,
        label = label,
        // sourceDir changes when an app updates, so a new icon is picked up
        icon = cachedIcon(key + "|" + info.sourceDir, icon),
        group = autoGroup(component.packageName, label, info),
    )
}

private fun fromLauncherApps(ctx: Context): List<AppEntry> {
    val launcherApps = ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    return launcherApps.getActivityList(null, Process.myUserHandle()).mapNotNull { info ->
        try {
            val label = info.label?.toString() ?: info.componentName.packageName
            entryOf(info.componentName, label, info.applicationInfo) { info.getBadgedIcon(0) }
        } catch (ex: Exception) {
            null // one broken app must not take down the home screen
        }
    }
}

/** Second way to list apps, used if the launcher service throws. */
@Suppress("DEPRECATION")
private fun fromPackageManager(ctx: Context): List<AppEntry> {
    val pm = ctx.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0).mapNotNull { r ->
        try {
            val a = r.activityInfo
            val component = ComponentName(a.packageName, a.name)
            entryOf(component, r.loadLabel(pm).toString(), a.applicationInfo) { r.loadIcon(pm) }
        } catch (ex: Exception) {
            null
        }
    }
}

suspend fun loadApps(ctx: Context): List<AppEntry> = withContext(Dispatchers.Default) {
    var list: List<AppEntry> = try {
        fromLauncherApps(ctx)
    } catch (ex: Exception) {
        emptyList()
    }
    if (list.isEmpty()) {
        list = try {
            fromPackageManager(ctx)
        } catch (ex: Exception) {
            emptyList()
        }
    }
    list.filter { it.pkg != ctx.packageName }.sortedBy { it.label.lowercase() }
}

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("homedeck", Context.MODE_PRIVATE)

    fun loadHidden(): Set<String> {
        val saved = sp.getStringSet("hidden", null) ?: return emptySet()
        return saved.toSet()
    }

    fun saveHidden(items: Set<String>) {
        sp.edit().putStringSet("hidden", HashSet(items)).apply()
    }

    fun loadNames(): Map<String, String> {
        val out = HashMap<String, String>()
        for ((k, v) in sp.all) {
            if (k.startsWith("rn:") && v != null) out[k.removePrefix("rn:")] = v.toString()
        }
        return out
    }

    fun loadGroups(): Map<String, String> {
        val out = HashMap<String, String>()
        for ((k, v) in sp.all) {
            if (k.startsWith("gr:") && v != null) out[k.removePrefix("gr:")] = v.toString()
        }
        return out
    }

    fun setGroup(key: String, group: String?) {
        val editor = sp.edit()
        if (group.isNullOrBlank()) editor.remove("gr:$key") else editor.putString("gr:$key", group)
        editor.apply()
    }

    fun loadDock(): List<String> {
        val raw = sp.getString("dock", "") ?: ""
        return if (raw.isEmpty()) emptyList() else raw.split("|")
    }

    fun saveDock(items: List<String>) {
        sp.edit().putString("dock", items.joinToString("|")).apply()
    }

    var hexSize: Int
        get() = sp.getInt("hexSize", 1)
        set(v) { sp.edit().putInt("hexSize", v).apply() }

    var themeIndex: Int
        get() = sp.getInt("themeIndex", 0)
        set(v) { sp.edit().putInt("themeIndex", v).apply() }

    var swipeDown: Boolean
        get() = sp.getBoolean("swipeDown", true)
        set(v) { sp.edit().putBoolean("swipeDown", v).apply() }

    var doubleTapLock: Boolean
        get() = sp.getBoolean("doubleTapLock", false)
        set(v) { sp.edit().putBoolean("doubleTapLock", v).apply() }

    var showInfo: Boolean
        get() = sp.getBoolean("showInfo", true)
        set(v) { sp.edit().putBoolean("showInfo", v).apply() }

    var pauseSeconds: Int
        get() = sp.getInt("pauseSeconds", 5)
        set(v) { sp.edit().putInt("pauseSeconds", v).apply() }

    fun loadPaused(): Set<String> {
        val saved = sp.getStringSet("paused", null) ?: return emptySet()
        return saved.toSet()
    }

    fun savePaused(items: Set<String>) {
        sp.edit().putStringSet("paused", HashSet(items)).apply()
    }

    var groupRail: Boolean
        get() = sp.getBoolean("groupRail", true)
        set(v) { sp.edit().putBoolean("groupRail", v).apply() }

    var popIn: Boolean
        get() = sp.getBoolean("popIn", true)
        set(v) { sp.edit().putBoolean("popIn", v).apply() }

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) { sp.edit().putBoolean("onboarded", v).apply() }

    var startupAnim: Boolean
        get() = sp.getBoolean("startupAnim", true)
        set(v) { sp.edit().putBoolean("startupAnim", v).apply() }

    var chargeAnim: Boolean
        get() = sp.getBoolean("chargeAnim", true)
        set(v) { sp.edit().putBoolean("chargeAnim", v).apply() }

    fun exportJson(): String {
        val o = JSONObject()
        o.put("app", "HomeDeck")
        o.put("version", 1)
        o.put("hidden", JSONArray(loadHidden().toList()))
        o.put("dock", JSONArray(loadDock()))
        o.put("names", JSONObject(loadNames()))
        o.put("groups", JSONObject(loadGroups()))
        o.put("hexSize", hexSize)
        o.put("themeIndex", themeIndex)
        o.put("swipeDown", swipeDown)
        o.put("doubleTapLock", doubleTapLock)
        o.put("showInfo", showInfo)
        o.put("chargeAnim", chargeAnim)
        o.put("startupAnim", startupAnim)
        o.put("groupRail", groupRail)
        o.put("popIn", popIn)
        o.put("pauseSeconds", pauseSeconds)
        o.put("paused", JSONArray(loadPaused().toList()))
        return o.toString(2)
    }

    fun importJson(text: String): Boolean {
        return try {
            val o = JSONObject(text)
            if (o.optString("app") != "HomeDeck") return false
            val e = sp.edit()
            for (k in sp.all.keys) {
                if (k.startsWith("rn:") || k.startsWith("gr:")) e.remove(k)
            }
            val names = o.optJSONObject("names")
            if (names != null) {
                for (k in names.keys()) e.putString("rn:$k", names.getString(k))
            }
            val groups = o.optJSONObject("groups")
            if (groups != null) {
                for (k in groups.keys()) e.putString("gr:$k", groups.getString(k))
            }
            val hidden = HashSet<String>()
            val hArr = o.optJSONArray("hidden")
            if (hArr != null) {
                for (i in 0 until hArr.length()) hidden.add(hArr.getString(i))
            }
            e.putStringSet("hidden", hidden)
            val dock = ArrayList<String>()
            val dArr = o.optJSONArray("dock")
            if (dArr != null) {
                for (i in 0 until dArr.length()) dock.add(dArr.getString(i))
            }
            e.putString("dock", dock.joinToString("|"))
            e.putInt("hexSize", o.optInt("hexSize", 1))
            e.putInt("themeIndex", o.optInt("themeIndex", 0))
            e.putBoolean("swipeDown", o.optBoolean("swipeDown", true))
            e.putBoolean("doubleTapLock", o.optBoolean("doubleTapLock", false))
            e.putBoolean("showInfo", o.optBoolean("showInfo", true))
            e.putBoolean("chargeAnim", o.optBoolean("chargeAnim", true))
            e.putBoolean("startupAnim", o.optBoolean("startupAnim", true))
            e.putBoolean("groupRail", o.optBoolean("groupRail", true))
            e.putBoolean("popIn", o.optBoolean("popIn", true))
            e.putInt("pauseSeconds", o.optInt("pauseSeconds", 5))
            val paused = HashSet<String>()
            val pArr = o.optJSONArray("paused")
            if (pArr != null) {
                for (i in 0 until pArr.length()) paused.add(pArr.getString(i))
            }
            e.putStringSet("paused", paused)
            e.apply()
            true
        } catch (ex: Exception) {
            false
        }
    }

    fun setName(key: String, name: String?) {
        val editor = sp.edit()
        if (name.isNullOrBlank()) editor.remove("rn:$key") else editor.putString("rn:$key", name.trim())
        editor.apply()
    }
}
