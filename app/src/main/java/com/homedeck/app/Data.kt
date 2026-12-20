package com.homedeck.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

suspend fun loadApps(ctx: Context): List<AppEntry> = withContext(Dispatchers.Default) {
    val launcherApps = ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    launcherApps.getActivityList(null, Process.myUserHandle())
        .filter { it.componentName.packageName != ctx.packageName }
        .map { info ->
            val pkg = info.componentName.packageName
            val label = info.label?.toString() ?: pkg
            val bitmap = info.getBadgedIcon(0).toBitmap(144, 144)
            AppEntry(
                key = info.componentName.flattenToString(),
                component = info.componentName,
                pkg = pkg,
                label = label,
                icon = bitmap.asImageBitmap(),
                group = autoGroup(pkg, label, info.applicationInfo),
            )
        }
        .sortedBy { it.label.lowercase() }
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

    fun setName(key: String, name: String?) {
        val editor = sp.edit()
        if (name.isNullOrBlank()) editor.remove("rn:$key") else editor.putString("rn:$key", name.trim())
        editor.apply()
    }
}
