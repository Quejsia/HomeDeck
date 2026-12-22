package com.homedeck.app

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private const val HOST_ID = 4711
private const val REQ_BIND = 9001
private const val REQ_CONFIGURE = 9002

/** Adds, shows and removes standard Android widgets. */
class WidgetController(private val activity: ComponentActivity) {
    private val host = AppWidgetHost(activity.applicationContext, HOST_ID)
    private val manager: AppWidgetManager = AppWidgetManager.getInstance(activity)
    private val sp = activity.getSharedPreferences("homedeck_widgets", Context.MODE_PRIVATE)
    private var pending = sp.getInt("pending", -1)

    val ids = mutableStateListOf<Int>()

    init {
        val saved = sp.getString("ids", "") ?: ""
        for (part in saved.split(",")) {
            val id = part.toIntOrNull() ?: continue
            if (manager.getAppWidgetInfo(id) != null) ids.add(id)
        }
    }

    fun start() {
        try {
            host.startListening()
        } catch (ex: Exception) {
        }
    }

    fun stop() {
        try {
            host.stopListening()
        } catch (ex: Exception) {
        }
    }

    fun providers(): List<AppWidgetProviderInfo> = try {
        manager.installedProviders
    } catch (ex: Exception) {
        emptyList()
    }

    fun info(id: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)

    fun label(info: AppWidgetProviderInfo): String {
        val pm = activity.packageManager
        val widget = info.loadLabel(pm)
        val app = try {
            pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
        } catch (ex: Exception) {
            info.provider.packageName
        }
        return "$app  ·  $widget"
    }

    fun add(info: AppWidgetProviderInfo) {
        try {
            val id = host.allocateAppWidgetId()
            setPending(id)
            if (manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)) {
                configure(id)
            } else {
                val ask = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
                @Suppress("DEPRECATION")
                activity.startActivityForResult(ask, REQ_BIND)
            }
        } catch (ex: Exception) {
            Toast.makeText(activity, "Could not add that widget", Toast.LENGTH_SHORT).show()
        }
    }

    private fun configure(id: Int) {
        if (manager.getAppWidgetInfo(id)?.configure != null) {
            try {
                host.startAppWidgetConfigureActivityForResult(activity, id, 0, REQ_CONFIGURE, null)
                return
            } catch (ex: Exception) {
                // the setup screen is not open to us; add the widget with its defaults
            }
        }
        finish(id)
    }

    fun onResult(requestCode: Int, resultCode: Int) {
        if (requestCode != REQ_BIND && requestCode != REQ_CONFIGURE) return
        val id = pending
        if (id == -1) return
        if (resultCode != Activity.RESULT_OK) {
            host.deleteAppWidgetId(id)
            setPending(-1)
        } else if (requestCode == REQ_BIND) {
            configure(id)
        } else {
            finish(id)
        }
    }

    private fun finish(id: Int) {
        if (id !in ids) ids.add(id)
        save()
        setPending(-1)
        Toast.makeText(activity, "Widget added", Toast.LENGTH_SHORT).show()
    }

    fun remove(id: Int) {
        host.deleteAppWidgetId(id)
        ids.remove(id)
        save()
    }

    private fun save() {
        sp.edit().putString("ids", ids.joinToString(",")).apply()
    }

    private fun setPending(id: Int) {
        pending = id
        sp.edit().putInt("pending", id).apply()
    }

    fun createView(id: Int, info: AppWidgetProviderInfo) =
        host.createView(activity, id, info).apply { setAppWidget(id, info) }
}

@Composable
fun WidgetCard(controller: WidgetController, id: Int) {
    val info = controller.info(id) ?: return
    val density = LocalDensity.current.density
    val heightDp = (info.minHeight / density).toInt().coerceIn(110, 320)
    AndroidView(
        factory = { controller.createView(id, info) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .height(heightDp.dp),
        update = { view ->
            val widthDp = (view.resources.displayMetrics.widthPixels / density).toInt() - 24
            @Suppress("DEPRECATION")
            view.updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp)
        },
    )
}

@Composable
fun WidgetPicker(controller: WidgetController, onClose: () -> Unit) {
    val choices = remember {
        controller.providers()
            .map { controller.label(it) to it }
            .sortedBy { it.first.lowercase() }
    }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Panel,
        title = { Text("Add a widget", color = Cream) },
        text = {
            if (choices.isEmpty()) {
                Column { Text("No widgets found", color = Cream) }
            } else {
                LazyColumn(Modifier.height(360.dp)) {
                    items(choices) { choice ->
                        Text(
                            text = choice.first,
                            color = Cream,
                            fontSize = 15.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onClose()
                                    controller.add(choice.second)
                                }
                                .padding(vertical = 12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cancel", color = Amber) } },
    )
}
