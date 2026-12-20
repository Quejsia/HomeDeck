package com.homedeck.launcher.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.homedeck.launcher.data.AppEntry
import com.homedeck.launcher.data.AppRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = AppRepository(app)

    var apps by mutableStateOf<List<AppEntry>>(emptyList())
        private set
    var hidden by mutableStateOf(repo.hidden())
        private set
    var dock by mutableStateOf<List<String>>(emptyList())
        private set
    var labels by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var loading by mutableStateOf(true)
        private set

    private val _homeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val homeEvents: SharedFlow<Unit> = _homeEvents.asSharedFlow()

    private var job: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            if (!loading) delay(300) // debounce bursts of install/uninstall broadcasts
            val list = repo.loadApps()
            apps = list
            labels = repo.labels(list)
            hidden = repo.hidden()
            var d = repo.dock().filter { k -> list.any { it.key == k } }
            if (!repo.dockInitialized()) {
                d = repo.defaultDock(list)
                repo.saveDock(d)
            }
            dock = d
            loading = false
        }
    }

    fun hide(key: String) {
        hidden = hidden + key
        repo.saveHidden(hidden)
        if (key in dock) {
            dock = dock - key
            repo.saveDock(dock)
        }
    }

    fun unhide(key: String) {
        hidden = hidden - key
        repo.saveHidden(hidden)
    }

    fun rename(key: String, label: String?) {
        repo.saveLabel(key, label)
        labels = repo.labels(apps)
    }

    fun toggleDock(key: String) {
        dock = if (key in dock) dock - key else if (dock.size < 4) dock + key else dock
        repo.saveDock(dock)
    }

    fun goHome() {
        _homeEvents.tryEmit(Unit)
    }
}
