package com.homedeck.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
        ctx.startActivity(intent)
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

    LaunchedEffect(reload) {
        apps = loadApps(ctx)
        loaded = true
    }
    LaunchedEffect(resetTick) {
        if (resetTick > 0) {
            query = ""
            group = "All"
            menuFor = null
            renameFor = null
            moveFor = null
            listState.scrollToItem(0)
        }
    }

    val nameOf: (AppEntry) -> String = { names[it.key] ?: it.label }
    val groupOf: (AppEntry) -> String = { groups[it.key] ?: it.group }
    val hiddenCount = apps.count { it.key in hidden }
    LaunchedEffect(hiddenCount) {
        if (group == "Hidden" && hiddenCount == 0) group = "All"
    }
    BackHandler(enabled = query.isNotEmpty() || group != "All") {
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

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0x990D0800), Color(0xD90D0800))))
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val cols = maxOf(4, (maxWidth.value / 88f).toInt())
            val cellW = (maxWidth - 24.dp) / (cols + 0.5f) - 0.2.dp
            val cellH = cellW * 1.1547f

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    bottom = if (dockApps.isEmpty()) 24.dp else 120.dp,
                ),
            ) {
                item(key = "clock") { ClockCard() }
                if (!isDefault) {
                    item(key = "banner") { SetDefaultBanner(onSetDefault) }
                }
                item(key = "search") {
                    SearchPill(
                        query = query,
                        onChange = { query = it },
                        onSubmit = {
                            firstHit?.let {
                                launchApp(ctx, it)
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
                            group = it
                            query = ""
                        },
                    )
                }

                if (!loaded) {
                    item(key = "loading") { InfoText("Loading apps…") }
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
                                    rows[i].forEach { e ->
                                        HexCell(
                                            entry = e,
                                            label = nameOf(e),
                                            cellWidth = cellW,
                                            onClick = { launchApp(ctx, e) },
                                            onLongClick = { menuFor = e },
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

            if (dockApps.isNotEmpty()) {
                DockBar(
                    apps = dockApps,
                    onClick = { launchApp(ctx, it) },
                    onLongClick = { menuFor = it },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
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
                        launchApp(ctx, e)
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
                        unfocusedBorderColor = Color(0x80FFC107),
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
            .background(Color(0xB30D0800))
            .border(1.dp, Color(0x55FFC107), pill)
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
                text = "${chip.first} ${chip.second}",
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
            .background(Color(0x33FFB300))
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
private fun ClockCard() {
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
        HiveDecor()
    }
}

@Composable
private fun HiveDecor() {
    val w = 26.dp
    val h = 30.dp
    val line = Amber.copy(alpha = 0.7f)
    Box(Modifier.size(52.dp, 53.dp)) {
        Box(Modifier.offset(0.dp, 0.dp).size(w, h).border(1.5.dp, line, HexShape))
        Box(Modifier.offset(26.dp, 0.dp).size(w, h).border(1.5.dp, line, HexShape))
        Box(
            Modifier
                .offset(13.dp, 22.5.dp)
                .size(w, h)
                .clip(HexShape)
                .background(Amber.copy(alpha = 0.55f))
        )
    }
}
