package com.homedeck.app

import android.content.Context
import android.content.Intent
import android.Manifest
import android.app.ActivityOptions
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Switch
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

fun launchApp(ctx: Context, e: AppEntry) {
    val intent = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)
        .setComponent(e.component)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    try {
        val zoom = if (Prefs(ctx).popIn) {
            ActivityOptions.makeCustomAnimation(ctx, R.anim.hex_open, R.anim.hex_stay).toBundle()
        } else {
            null
        }
        ctx.startActivity(intent, zoom)
    } catch (ex: Exception) {
        // app disappeared or is not launchable; ignore
    }
}

fun openAppInfo(ctx: Context, pkg: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        ctx.startActivity(intent)
    } catch (ex: Exception) {
    }
}

fun uninstallApp(ctx: Context, pkg: String) {
    val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", pkg, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        ctx.startActivity(intent)
    } catch (ex: Exception) {
    }
}

@Composable
fun HomeScreen(
    reload: Int,
    resetTick: Int,
    isDefault: Boolean,
    onSetDefault: () -> Unit,
    widgets: WidgetController,
) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    val hidden = remember { mutableStateListOf<String>().apply { addAll(prefs.loadHidden()) } }
    val names = remember { mutableStateMapOf<String, String>().apply { putAll(prefs.loadNames()) } }
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("All") }
    val groups = remember { mutableStateMapOf<String, String>().apply { putAll(prefs.loadGroups()) } }
    val dock = remember { mutableStateListOf<String>().apply { addAll(prefs.loadDock()) } }
    var moveFor by remember { mutableStateOf<AppEntry?>(null) }
    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    var renameFor by remember { mutableStateOf<AppEntry?>(null) }
    val listState = rememberLazyListState()

    var sizeIdx by remember { mutableIntStateOf(prefs.hexSize) }
    var themeIdx by remember { mutableIntStateOf(prefs.themeIndex) }
    var swipeDown by remember { mutableStateOf(prefs.swipeDown) }
    var showInfo by remember { mutableStateOf(prefs.showInfo) }
    var showSettings by remember { mutableStateOf(false) }
    val paused = remember { mutableStateListOf<String>().apply { addAll(prefs.loadPaused()) } }
    var pauseSeconds by remember { mutableIntStateOf(prefs.pauseSeconds) }
    var pauseFor by remember { mutableStateOf<AppEntry?>(null) }
    val openApp: (AppEntry) -> Unit = { entry ->
        if (entry.key in paused) pauseFor = entry else launchApp(ctx, entry)
    }
    var chargeAnim by remember { mutableStateOf(prefs.chargeAnim) }
    var groupRail by remember { mutableStateOf(prefs.groupRail) }
    var popIn by remember { mutableStateOf(prefs.popIn) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var letter by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var startupAnim by remember { mutableStateOf(prefs.startupAnim) }
    var showSplash by remember { mutableStateOf(prefs.startupAnim && !StartupState.splashShown) }
    var showOnboarding by remember { mutableStateOf(!prefs.onboarded) }
    LaunchedEffect(Unit) { StartupState.splashShown = true }
    val charge = rememberChargeState()
    var showCharge by remember { mutableStateOf(false) }
    LaunchedEffect(charge.plugEvent) {
        if (charge.plugEvent > 0 && chargeAnim) {
            showCharge = true
            delay(2500)
            showCharge = false
        }
    }
    var calTick by remember { mutableIntStateOf(0) }

    val calLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        calTick++
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(prefs.exportJson().toByteArray()) }
                Toast.makeText(ctx, "Backup saved", Toast.LENGTH_SHORT).show()
            } catch (ex: Exception) {
                Toast.makeText(ctx, "Backup failed", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = try {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            } catch (ex: Exception) {
                null
            }
            if (text != null && prefs.importJson(text)) {
                hidden.clear()
                hidden.addAll(prefs.loadHidden())
                names.clear()
                names.putAll(prefs.loadNames())
                groups.clear()
                groups.putAll(prefs.loadGroups())
                dock.clear()
                dock.addAll(prefs.loadDock())
                sizeIdx = prefs.hexSize
                themeIdx = prefs.themeIndex
                Palette.accent = ThemeColors[themeIdx.coerceIn(0, ThemeColors.lastIndex)]
                swipeDown = prefs.swipeDown
                showInfo = prefs.showInfo
                chargeAnim = prefs.chargeAnim
                startupAnim = prefs.startupAnim
                groupRail = prefs.groupRail
                popIn = prefs.popIn
                pauseSeconds = prefs.pauseSeconds
                paused.clear()
                paused.addAll(prefs.loadPaused())
                Toast.makeText(ctx, "Backup restored", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(ctx, "That is not a HomeDeck backup", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val swipeState = rememberUpdatedState(swipeDown)
    val pullConnection = remember {
        object : NestedScrollConnection {
            var pulled = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f) pulled = 0f
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    pulled += available.y
                    if (pulled > 220f) {
                        pulled = 0f
                        if (swipeState.value) expandNotifications(ctx)
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                pulled = 0f
                return Velocity.Zero
            }
        }
    }

    LaunchedEffect(reload) {
        letter = null
        val fresh = loadApps(ctx)
        if (fresh.isNotEmpty() || apps.isEmpty()) apps = fresh
        loaded = true
    }
    LaunchedEffect(resetTick) {
        if (resetTick > 0) {
            query = ""
            group = "All"
            menuFor = null
            renameFor = null
            moveFor = null
            pauseFor = null
            letter = null
            listState.scrollToItem(0)
        }
    }

    val nameOf: (AppEntry) -> String = { names[it.key] ?: it.label }
    val groupOf: (AppEntry) -> String = { groups[it.key] ?: it.group }
    val hiddenCount = apps.count { it.key in hidden }
    LaunchedEffect(hiddenCount) {
        if (group == "Hidden" && hiddenCount == 0) group = "All"
    }
    BackHandler(enabled = query.isNotEmpty() || group != "All" || letter != null) {
        letter = null
        query = ""
        group = "All"
    }

    val q = query.trim()
    val visible = apps.filter { it.key !in hidden }
    val sections: List<Pair<String, List<AppEntry>>> = when {
        q.isNotEmpty() -> listOf(
            "Results" to visible.filter { nameOf(it).contains(q, ignoreCase = true) }
                .sortedBy { nameOf(it).lowercase() }
        )
        letter != null -> listOf(
            (letter ?: "") to visible.filter { initialOf(nameOf(it)) == letter }
                .sortedBy { nameOf(it).lowercase() }
        )
        group == "Hidden" -> listOf(
            "Hidden" to apps.filter { it.key in hidden }.sortedBy { nameOf(it).lowercase() }
        )
        group == "All" -> GROUP_ORDER.mapNotNull { g ->
            val inGroup = visible.filter { groupOf(it) == g }
            if (inGroup.isEmpty()) null else g to inGroup.sortedBy { nameOf(it).lowercase() }
        }
        else -> listOf(
            group to visible.filter { groupOf(it) == group }.sortedBy { nameOf(it).lowercase() }
        )
    }
    val dockApps = dock.mapNotNull { k -> visible.firstOrNull { it.key == k } }
    val firstHit: AppEntry? = if (q.isNotEmpty()) sections.firstOrNull()?.second?.firstOrNull() else null

    val chips = ArrayList<Pair<String, Int>>()
    chips.add("All" to visible.size)
    for (g in GROUP_ORDER) {
        val n = visible.count { groupOf(it) == g }
        if (n > 0) chips.add(g to n)
    }
    if (hiddenCount > 0) chips.add("Hidden" to hiddenCount)
    chips.add("Settings" to -1)

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0x99090806), Color(0xD9090806))))
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val targetW = when (sizeIdx) {
                0 -> 76f
                2 -> 108f
                else -> 88f
            }
            val cols = maxOf(3, (maxWidth.value / targetW).toInt())
            val showWidgets = group == "All" && q.isEmpty() && letter == null
            val widgetIds = if (showWidgets) widgets.ids.toList() else emptyList()
            val railLetters = listOf(RAIL_ALL) +
                visible.map { initialOf(nameOf(it)) }.distinct().sorted()
            val showRail = groupRail && q.isEmpty() && visible.isNotEmpty()
            val endPad = if (showRail) 34.dp else 12.dp
            val cellW = (maxWidth - 12.dp - endPad) / (cols + 0.5f) - 0.2.dp
            val cellH = cellW * 1.1547f

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(pullConnection),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = endPad,
                    bottom = if (dockApps.isEmpty()) 24.dp else 120.dp,
                ),
            ) {
                if (letter == null) {
                item(key = "clock") { ClockCard(charge.percent, charge.charging) }
                if (showInfo) {
                    item(key = "info") {
                        InfoLine(
                            calTick = calTick,
                            percent = charge.percent,
                            charging = charge.charging,
                            onRequestCalendar = { calLauncher.launch(Manifest.permission.READ_CALENDAR) },
                        )
                    }
                }
                items(widgetIds.size, key = { "w-${widgetIds[it]}" }) { i ->
                    WidgetCard(widgets, widgetIds[i])
                }
                if (!isDefault) {
                    item(key = "banner") { SetDefaultBanner(onSetDefault) }
                }
                item(key = "search") {
                    SearchPill(
                        query = query,
                        onChange = { query = it },
                        onSubmit = {
                            firstHit?.let {
                                openApp(it)
                                query = ""
                            }
                        },
                    )
                }
                item(key = "chips") {
                    ChipsRow(
                        chips = chips,
                        selected = if (q.isNotEmpty()) "" else group,
                        onSelect = {
                            if (it == "Settings") {
                                showSettings = true
                            } else {
                                group = it
                                query = ""
                            }
                        },
                    )
                }

                } else {
                    item(key = "letter-space") { Spacer(Modifier.height(150.dp)) }
                }

                if (!loaded) {
                    item(key = "loading") {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            HexLoader(Modifier.size(72.dp))
                        }
                    }
                } else if (sections.all { it.second.isEmpty() }) {
                    item(key = "empty") {
                        InfoText(if (q.isNotEmpty()) "No apps match $q" else "No apps here yet")
                    }
                }

                sections.forEach { (name, list) ->
                    if (list.isNotEmpty()) {
                        item(key = "h-$name") { SectionHeader(name, list.size) }
                        val rows = list.chunked(cols)
                        items(rows.size, key = { "r-$name-$it" }) { i ->
                            Column {
                                Row(Modifier.padding(start = if (i % 2 == 1) cellW / 2f else 0.dp)) {
                                    rows[i].forEachIndexed { column, e ->
                                        HexCell(
                                            entry = e,
                                            label = nameOf(e),
                                            cellWidth = cellW,
                                            onClick = { openApp(e) },
                                            onLongClick = { menuFor = e },
                                            popDelay = if (popIn) column * 40 else -1,
                                        )
                                    }
                                }
                                if (i == rows.lastIndex) {
                                    Spacer(Modifier.height(cellH * 0.25f + 6.dp))
                                }
                            }
                        }
                    }
                }
            }

            if (showRail) {
                WaveRail(
                    letters = railLetters,
                    onPick = { picked ->
                        group = "All"
                        letter = if (picked == RAIL_ALL) null else picked
                        scope.launch { listState.scrollToItem(0) }
                    },
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }

            if (dockApps.isNotEmpty()) {
                DockBar(
                    apps = dockApps,
                    onClick = { openApp(it) },
                    onLongClick = { menuFor = it },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }

        if (showCharge) {
            ChargeOverlay(charge.percent)
        }

        if (showWidgetPicker) {
            WidgetPicker(widgets) { showWidgetPicker = false }
        }

        pauseFor?.let { entry ->
            PauseOverlay(
                entry = entry,
                name = nameOf(entry),
                seconds = pauseSeconds,
                onOpen = {
                    pauseFor = null
                    launchApp(ctx, entry)
                },
                onCancel = { pauseFor = null },
            )
        }

        if (showOnboarding && loaded && !showSplash) {
            Onboarding(
                apps = apps,
                initialSelected = dock.toList(),
                isDefault = isDefault,
                onSetDefault = onSetDefault,
                onFinish = { keys ->
                    dock.clear()
                    dock.addAll(keys)
                    prefs.saveDock(dock.toList())
                    prefs.onboarded = true
                    showOnboarding = false
                },
            )
        }

        if (showSplash) {
            StartupSplash(onFinished = { showSplash = false })
        }
    }

    if (showSettings) {
        SettingsDialog(
            sizeIdx = sizeIdx,
            themeIdx = themeIdx,
            swipeDown = swipeDown,
            showInfo = showInfo,
            chargeAnim = chargeAnim,
            startupAnim = startupAnim,
            pauseSeconds = pauseSeconds,
            widgets = widgets,
            groupRail = groupRail,
            popIn = popIn,
            onGroupRail = {
                groupRail = it
                prefs.groupRail = it
            },
            onPopIn = {
                popIn = it
                prefs.popIn = it
            },
            onAddWidget = {
                showSettings = false
                showWidgetPicker = true
            },
            onPauseSeconds = {
                pauseSeconds = it
                prefs.pauseSeconds = it
            },
            onSize = {
                sizeIdx = it
                prefs.hexSize = it
            },
            onTheme = {
                themeIdx = it
                Palette.accent = ThemeColors[it]
                prefs.themeIndex = it
            },
            onSwipe = {
                swipeDown = it
                prefs.swipeDown = it
            },
            onInfo = {
                showInfo = it
                prefs.showInfo = it
            },
            onChargeAnim = {
                chargeAnim = it
                prefs.chargeAnim = it
            },
            onStartupAnim = {
                startupAnim = it
                prefs.startupAnim = it
            },
            onReplay = {
                showSettings = false
                showOnboarding = true
            },
            onBackup = { exportLauncher.launch("homedeck-backup.json") },
            onRestore = { importLauncher.launch(arrayOf("*/*")) },
            onWallpaper = { openWallpaper(ctx) },
            onClose = { showSettings = false },
        )
    }

    menuFor?.let { e ->
        val isHidden = e.key in hidden
        val inDock = e.key in dock
        AlertDialog(
            onDismissRequest = { menuFor = null },
            containerColor = Panel,
            title = { Text(nameOf(e), color = Cream) },
            text = {
                Column {
                    MenuRow("Open") {
                        menuFor = null
                        openApp(e)
                    }
                    MenuRow("Rename") {
                        menuFor = null
                        renameFor = e
                    }
                    MenuRow(if (inDock) "Remove from dock" else "Add to dock") {
                        menuFor = null
                        if (inDock) {
                            dock.remove(e.key)
                        } else if (dock.size >= 5) {
                            Toast.makeText(ctx, "Dock is full (5 apps)", Toast.LENGTH_SHORT).show()
                        } else {
                            dock.add(e.key)
                        }
                        prefs.saveDock(dock.toList())
                    }
                    MenuRow(if (e.key in paused) "Remove launch pause" else "Add launch pause") {
                        menuFor = null
                        if (e.key in paused) paused.remove(e.key) else paused.add(e.key)
                        prefs.savePaused(paused.toSet())
                    }
                    MenuRow("Move to group") {
                        menuFor = null
                        moveFor = e
                    }
                    MenuRow(if (isHidden) "Unhide" else "Hide") {
                        menuFor = null
                        if (isHidden) hidden.remove(e.key) else hidden.add(e.key)
                        prefs.saveHidden(hidden.toSet())
                    }
                    MenuRow("App info") {
                        menuFor = null
                        openAppInfo(ctx, e.pkg)
                    }
                    MenuRow("Uninstall", Color(0xFFFF8A65)) {
                        menuFor = null
                        uninstallApp(ctx, e.pkg)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { menuFor = null }) { Text("Close", color = Amber) }
            },
        )
    }

    moveFor?.let { e ->
        AlertDialog(
            onDismissRequest = { moveFor = null },
            containerColor = Panel,
            title = { Text("Move ${nameOf(e)} to", color = Cream) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    GROUP_ORDER.forEach { g ->
                        MenuRow(if (groupOf(e) == g) "$g (current)" else g) {
                            groups[e.key] = g
                            prefs.setGroup(e.key, g)
                            moveFor = null
                        }
                    }
                    if (groups.containsKey(e.key)) {
                        MenuRow("Reset to automatic", Amber) {
                            groups.remove(e.key)
                            prefs.setGroup(e.key, null)
                            moveFor = null
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveFor = null }) { Text("Cancel", color = Amber) }
            },
        )
    }

    renameFor?.let { e ->
        var text by remember(e.key) { mutableStateOf(names[e.key] ?: e.label) }
        AlertDialog(
            onDismissRequest = { renameFor = null },
            containerColor = Panel,
            title = { Text("Rename app", color = Cream) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Cream,
                        unfocusedTextColor = Cream,
                        focusedBorderColor = Amber,
                        unfocusedBorderColor = Amber.copy(alpha = 0.5f),
                        cursorColor = Amber,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val t = text.trim()
                    if (t.isEmpty() || t == e.label) {
                        names.remove(e.key)
                        prefs.setName(e.key, null)
                    } else {
                        names[e.key] = t
                        prefs.setName(e.key, t)
                    }
                    renameFor = null
                }) { Text("Save", color = Amber) }
            },
            dismissButton = {
                TextButton(onClick = { renameFor = null }) { Text("Cancel", color = Cream) }
            },
        )
    }
}

@Composable
private fun DockBar(
    apps: List<AppEntry>,
    onClick: (AppEntry) -> Unit,
    onLongClick: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pill = RoundedCornerShape(32.dp)
    Row(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(pill)
            .background(Color(0xB3090806))
            .border(1.dp, Amber.copy(alpha = 0.35f), pill)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        apps.forEach { e ->
            DockHex(e, 52.dp, { onClick(e) }, { onLongClick(e) })
        }
    }
}

@Composable
private fun MenuRow(text: String, color: Color = Cream, onClick: () -> Unit) {
    Text(
        text = text,
        color = color,
        fontSize = 16.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
    )
}

@Composable
private fun InfoText(text: String) {
    Text(
        text = text,
        color = Color(0xB3FFF3D6),
        fontSize = 14.sp,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 24.dp),
    )
}

@Composable
private fun SectionHeader(name: String, count: Int) {
    Text(
        text = "${name.uppercase()}  ·  $count",
        color = Amber,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp,
        modifier = Modifier.padding(start = 8.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun ChipsRow(chips: List<Pair<String, Int>>, selected: String, onSelect: (String) -> Unit) {
    LazyRow(
        modifier = Modifier.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(chips, key = { it.first }) { chip ->
            val sel = chip.first == selected
            Text(
                text = if (chip.second < 0) chip.first else "${chip.first} ${chip.second}",
                color = if (sel) Hive else Cream,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (sel) Amber else Color(0x33FFFFFF))
                    .clickable { onSelect(chip.first) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun SearchPill(query: String, onChange: (String) -> Unit, onSubmit: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0x33FFFFFF))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text("Search apps", color = Color(0x99FFF3D6), fontSize = 15.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = Cream, fontSize = 15.sp),
                cursorBrush = SolidColor(Amber),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Text(
                text = "×",
                color = Cream,
                fontSize = 22.sp,
                modifier = Modifier
                    .clickable { onChange("") }
                    .padding(start = 12.dp),
            )
        }
    }
}

@Composable
private fun SetDefaultBanner(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Amber.copy(alpha = 0.2f))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Make HomeDeck your home app",
            color = Cream,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f),
        )
        Text("SET", color = Amber, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ClockCard(percent: Int, charging: Boolean) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(5_000)
        }
    }
    val time = now.format(DateTimeFormatter.ofPattern("h:mm"))
    val ampm = now.format(DateTimeFormatter.ofPattern("a"))
    val date = now.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, top = 20.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(time, color = Cream, fontSize = 64.sp, fontWeight = FontWeight.Light)
                Text(
                    ampm,
                    color = Amber,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(start = 6.dp, bottom = 12.dp),
                )
            }
            Text(date, color = Amber, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        HoneyGauge(percent, charging)
    }
}

@Composable
private fun PickChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        color = if (selected) Hive else Cream,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Amber else Color(0x33FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun ToggleRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = Cream, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingsLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = Amber,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsDialog(
    sizeIdx: Int,
    themeIdx: Int,
    swipeDown: Boolean,
    showInfo: Boolean,
    chargeAnim: Boolean,
    startupAnim: Boolean,
    widgets: WidgetController,
    groupRail: Boolean,
    popIn: Boolean,
    onGroupRail: (Boolean) -> Unit,
    onPopIn: (Boolean) -> Unit,
    onAddWidget: () -> Unit,
    pauseSeconds: Int,
    onPauseSeconds: (Int) -> Unit,
    onSize: (Int) -> Unit,
    onTheme: (Int) -> Unit,
    onSwipe: (Boolean) -> Unit,
    onInfo: (Boolean) -> Unit,
    onChargeAnim: (Boolean) -> Unit,
    onStartupAnim: (Boolean) -> Unit,
    onReplay: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onWallpaper: () -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val version = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
    } catch (ex: Exception) {
        ""
    }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Panel,
        title = {
            Column {
                Text("HomeDeck settings", color = Cream)
                Text("Version $version", color = Color(0xB3FFF3D6), fontSize = 13.sp)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SettingsLabel("Hex size")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Small", "Medium", "Large").forEachIndexed { i, n ->
                        PickChip(n, sizeIdx == i) { onSize(i) }
                    }
                }

                SettingsLabel("Color")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ThemeColors.forEachIndexed { i, c ->
                        val ring = if (themeIdx == i) Modifier.border(3.dp, Cream, CircleShape) else Modifier
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(ring)
                                .clickable { onTheme(i) }
                        )
                    }
                }

                SettingsLabel("Gestures")
                ToggleRow("Swipe down for notifications", swipeDown, onSwipe)
                Text(
                    text = "Pull down at the top of the list. Works on most phones.",
                    color = Color(0xB3FFF3D6),
                    fontSize = 12.sp,
                )

                SettingsLabel("Home info")
                ToggleRow("Show battery and next event", showInfo, onInfo)
                ToggleRow("Charging animation", chargeAnim, onChargeAnim)
                ToggleRow("Startup animation", startupAnim, onStartupAnim)
                TextButton(onClick = onReplay) { Text("Replay welcome", color = Amber) }

                SettingsLabel("Widgets")
                widgets.ids.toList().forEach { id ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = widgets.info(id)?.let { widgets.label(it) } ?: "Widget",
                            color = Cream,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { widgets.remove(id) }) { Text("Remove", color = Amber) }
                    }
                }
                TextButton(onClick = onAddWidget) { Text("Add widget", color = Amber) }

                SettingsLabel("Layout")
                ToggleRow("A to Z wave rail", groupRail, onGroupRail)
                ToggleRow("Hex pop-in animation", popIn, onPopIn)

                SettingsLabel("Launch pause")
                Text(
                    text = "Long-press an app and choose Add launch pause. A short breather shows before it opens.",
                    color = Color(0xB3FFF3D6),
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 5, 10).forEach { sec ->
                        PickChip("$sec sec", pauseSeconds == sec) { onPauseSeconds(sec) }
                    }
                }

                SettingsLabel("Backup")
                Row {
                    TextButton(onClick = onBackup) { Text("Save backup", color = Amber) }
                    TextButton(onClick = onRestore) { Text("Restore", color = Amber) }
                }

                SettingsLabel("Wallpaper")
                TextButton(onClick = onWallpaper) { Text("Change wallpaper", color = Amber) }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) { Text("Done", color = Amber) }
        },
    )
}

@Composable
private fun InfoPill(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val base = modifier
        .clip(RoundedCornerShape(50))
        .background(Amber.copy(alpha = 0.18f))
    Text(
        text = text,
        color = Cream,
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = (if (onClick != null) base.clickable(onClick = onClick) else base)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun InfoLine(
    calTick: Int,
    percent: Int,
    charging: Boolean,
    onRequestCalendar: () -> Unit,
) {
    val ctx = LocalContext.current
    val battery = if (percent >= 0) BatteryInfo(percent, charging) else null
    var event by remember { mutableStateOf<NextEvent?>(null) }
    val hasCal = hasCalendarPermission(ctx)

    LaunchedEffect(calTick) {
        while (true) {
            event = withContext(Dispatchers.IO) { readNextEvent(ctx) }
            delay(30_000)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        battery?.let {
            InfoPill(if (it.charging) "${it.percent}% charging" else "${it.percent}% battery")
        }
        val ev = event
        if (!hasCal) {
            InfoPill("Show next event", onClick = onRequestCalendar)
        } else if (ev != null) {
            val time = DateTimeFormatter.ofPattern("h:mm a")
                .withZone(ZoneId.systemDefault())
                .format(Instant.ofEpochMilli(ev.begin))
            InfoPill("$time  ${ev.title}", modifier = Modifier.weight(1f, fill = false))
        } else {
            InfoPill("No events soon")
        }
    }
}
