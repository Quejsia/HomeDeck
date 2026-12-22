package com.homedeck.app

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {

    private var reload by mutableIntStateOf(0)
    private var resetTick by mutableIntStateOf(0)
    private var isDefault by mutableStateOf(false)
    private var firstStart = true
    private lateinit var widgets: WidgetController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val savedPrefs = Prefs(this)
        Palette.accent = ThemeColors[savedPrefs.themeIndex.coerceIn(0, ThemeColors.lastIndex)]
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        widgets = WidgetController(this)
        setContent {
            HomeDeckTheme {
                HomeScreen(
                    reload = reload,
                    resetTick = resetTick,
                    isDefault = isDefault,
                    onSetDefault = { requestDefault() },
                    widgets = widgets,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        widgets.start()
        isDefault = computeIsDefault()
        if (firstStart) firstStart = false else reload++
    }

    override fun onStop() {
        super.onStop()
        widgets.stop()
    }

    @Deprecated("Widget setup screens still report back this way")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        widgets.onResult(requestCode, resultCode)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home button pressed while we are already open: go back to the top.
        resetTick++
    }

    @Suppress("DEPRECATION")
    private fun computeIsDefault(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val info = packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        return info?.activityInfo?.packageName == packageName
    }

    private fun requestDefault() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (ex: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
            } catch (ex2: Exception) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
    }
}
