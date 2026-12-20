package com.homedeck.launcher.ui

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.homedeck.launcher.data.AppEntry
import kotlin.math.ceil
import kotlin.math.max

private fun launchApp(context: Context, app: AppEntry) {
    val intent = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)
        .setComponent(ComponentName(app.packageName, app.activityName))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "Can't open this app", Toast.LENGTH_SHORT).show()
    }
}

private fun isDefaultHome(context: Context): Boolean {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val info = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    return info?.activityInfo?.packageName == context.packageName
}

private fun openAppInfo(context: Context, pkg: String) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
        Toast.makeText(context, "Can't open app info", Toast.LENGTH_SHORT).show()
    }
}

private fun uninstall(context: Context, pkg: String) {
    try {
        context.startActivity(
            Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
        Toast.makeText(context, "Can't uninstall this app", Toast.LENGTH_SHORT).show()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: LauncherViewModel) {
    val context = LocalContext.current

    var drawerOpen by remember { mutableStateOf(false) }
    var focusSearch by remember { mutableStateOf(false) }
    var showHidden by remember { mutableStateOf(false) }
    var menuApp by remember { mutableStateOf<AppEntry?>(null) }
    var renameApp by remember { mutableStateOf<AppEntry?>(null) }
    var isDefault by remember { mutableStateOf(isDefaultHome(context)) }
    var bannerDismissed by remember { mutableStateOf(false) }

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isDefault = isDefaultHome(context)
    }

    fun requestDefault() {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val rm = context.getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                    return
                }
            }
            context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { isDefault = isDefaultHome(context) }
    LaunchedEffect(Unit) {
        vm.homeEvents.collect {
            drawerOpen = false
            menuApp = null
            renameApp = null
        }
    }

    BackHandler { drawerOpen = false }

    val labelOf: (AppEntry) -> String = { vm.labels[it.key] ?: it.label }
    val dockApps = vm.dock.mapNotNull { k -> vm.apps.firstOrNull { it.key == k } }
    val gridApps = vm.apps.filter { it.key !in vm.hidden && it.key !in vm.dock }
    val launch: (AppEntry) -> Unit = {
        launchApp(context, it)
        drawerOpen = false
    }
    val openMenu: (AppEntry) -> Unit = { menuApp = it }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (total < -120f) {
                            focusSearch = false
                            drawerOpen = true
                        }
                    },
                    onVerticalDrag = { _, dy -> total += dy },
                )
            }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            ClockWidget(Modifier.padding(top = 12.dp, start = 8.dp))

            if (!isDefault && !bannerDismissed) {
                Row(
                    Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GlassColor)
                        .padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Make HomeDeck your home app",
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { requestDefault() }) { Text("Set", color = Color.White, fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { bannerDismissed = true }) { Text("Later", color = Color.White.copy(alpha = 0.8f)) }
                }
            }

            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val rows = ((maxHeight - 28.dp) / 92.dp).toInt().coerceIn(3, 7)
                val perPage = rows * 4
                val pages = max(1, ceil(gridApps.size / perPage.toFloat()).toInt())
                val pagerState = rememberPagerState(pageCount = { pages })

                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) { page ->
                        AppPage(
                            items = gridApps.drop(page * perPage).take(perPage),
                            rows = rows,
                            labelOf = labelOf,
                            onClick = launch,
                            onLongClick = openMenu,
                        )
                    }
                    PageDots(count = pages, current = pagerState.currentPage)
                }
            }

            SearchPill(
                onClick = {
                    focusSearch = true
                    drawerOpen = true
                },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 8.dp),
            )

            Dock(
                apps = dockApps,
                labelOf = labelOf,
                onClick = launch,
                onLongClick = openMenu,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            AppDrawer(
                apps = vm.apps,
                hiddenKeys = vm.hidden,
                labelOf = labelOf,
                autoFocus = focusSearch,
                showHidden = showHidden,
                onShowHidden = { showHidden = it },
                onClose = { drawerOpen = false },
                onLaunch = launch,
                onLongPress = openMenu,
            )
        }
    }

    menuApp?.let { app ->
        val isHidden = app.key in vm.hidden
        val inDock = app.key in vm.dock
        AppMenu(
            app = app,
            label = labelOf(app),
            isHidden = isHidden,
            inDock = inDock,
            dockFull = vm.dock.size >= 4,
            onOpen = {
                menuApp = null
                launch(app)
            },
            onRename = {
                menuApp = null
                renameApp = app
            },
            onToggleHide = {
                menuApp = null
                if (isHidden) vm.unhide(app.key) else vm.hide(app.key)
            },
            onToggleDock = {
                menuApp = null
                vm.toggleDock(app.key)
            },
            onInfo = {
                menuApp = null
                openAppInfo(context, app.packageName)
            },
            onUninstall = {
                menuApp = null
                uninstall(context, app.packageName)
            },
            onDismiss = { menuApp = null },
        )
    }

    renameApp?.let { app ->
        RenameDialog(
            current = labelOf(app),
            onSave = {
                vm.rename(app.key, it)
                renameApp = null
            },
            onReset = {
                vm.rename(app.key, null)
                renameApp = null
            },
            onDismiss = { renameApp = null },
        )
    }
}

@Composable
private fun AppDrawer(
    apps: List<AppEntry>,
    hiddenKeys: Set<String>,
    labelOf: (AppEntry) -> String,
    autoFocus: Boolean,
    showHidden: Boolean,
    onShowHidden: (Boolean) -> Unit,
    onClose: () -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onLongPress: (AppEntry) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        if (autoFocus) runCatching { focus.requestFocus() }
    }

    val q = query.trim()
    val list = apps.filter {
        (showHidden || it.key !in hiddenKeys) && labelOf(it).contains(q, ignoreCase = true)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xE6101014))
            .systemBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        // drag-down handle
        Box(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = { if (total > 100f) onClose() },
                        onVerticalDrag = { _, dy -> total += dy },
                    )
                }
                .clickable { onClose() },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .width(40.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.5f))
            )
        }

        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = { Text("Search apps", color = Color.White.copy(alpha = 0.6f)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                keyboard?.hide()
                list.firstOrNull()?.let(onLaunch)
            }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.White.copy(alpha = 0.16f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.16f),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = Color.White,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
            ),
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            Text("Show hidden apps", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            Switch(checked = showHidden, onCheckedChange = onShowHidden)
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.weight(1f),
        ) {
            items(list, key = { it.key }) { app ->
                Box(
                    Modifier
                        .height(92.dp)
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    AppIcon(
                        app = app,
                        label = labelOf(app),
                        onClick = { onLaunch(app) },
                        onLongClick = { onLongPress(app) },
                        modifier = Modifier.alpha(if (app.key in hiddenKeys) 0.5f else 1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppMenu(
    app: AppEntry,
    label: String,
    isHidden: Boolean,
    inDock: Boolean,
    dockFull: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onToggleHide: () -> Unit,
    onToggleDock: () -> Unit,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF2C2C2E),
    ) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.foundation.Image(
                    bitmap = app.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Spacer(Modifier.width(14.dp))
                Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            MenuRow("Open", onClick = onOpen)
            MenuRow("Rename", onClick = onRename)
            MenuRow(if (isHidden) "Unhide" else "Hide", onClick = onToggleHide)
            val dockEnabled = inDock || !dockFull
            MenuRow(
                text = if (inDock) "Remove from dock" else if (dockFull) "Add to dock (dock is full)" else "Add to dock",
                enabled = dockEnabled,
                onClick = onToggleDock,
            )
            MenuRow("App info", onClick = onInfo)
            MenuRow("Uninstall", color = Color(0xFFFF6B6B), onClick = onUninstall)
        }
    }
}

@Composable
private fun MenuRow(
    text: String,
    color: Color = Color.White,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        color = if (enabled) color else color.copy(alpha = 0.35f),
        fontSize = 17.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    )
}

@Composable
private fun RenameDialog(
    current: String,
    onSave: (String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename app") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Save") } },
        dismissButton = {
            Row {
                TextButton(onClick = onReset) { Text("Reset") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
