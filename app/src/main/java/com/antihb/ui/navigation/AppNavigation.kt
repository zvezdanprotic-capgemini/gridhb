package com.antihb.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.antihb.R
import com.antihb.domain.*
import com.antihb.ui.AppViewModel
import com.antihb.ui.backup.BackupScreen
import com.antihb.ui.dashboard.DailyChart
import com.antihb.ui.dashboard.DayView
import com.antihb.ui.entry.EntryDetails
import com.antihb.ui.entry.EntryForm
import com.antihb.ui.home.HomeScreen
import java.time.LocalDate

@Composable
fun AppNavigation(vm: AppViewModel = viewModel()) {
    val entries by vm.entries.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var time by remember { mutableStateOf(CalendarRules.now(vm.container.clock) to vm.container.timeZone()) }
    LaunchedEffect(vm, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            vm.container.timeChanges.collect {
                time = CalendarRules.now(vm.container.clock) to vm.container.timeZone()
            }
        }
    }
    val now = time.first
    val zone = time.second
    val today = now.atZone(zone).toLocalDate()
    var screen by rememberSaveable { mutableStateOf("home") }
    var kind by rememberSaveable { mutableStateOf(EntryKind.FOOD) }
    var entryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var endNow by rememberSaveable { mutableStateOf(false) }
    var day by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var hybrid by rememberSaveable { mutableStateOf(false) }
    val selected = entries.find { it.id == entryId }
    val range = remember(entries, today, zone) { DashboardData.range(entries, today, zone) }
    fun back() {
        if (!busy) screen = when (screen) {
            "add", "dashboard", "backup" -> "home"
            "chart" -> "dashboard"
            "day" -> "chart"
            "details" -> "day"
            else -> "home"
        }
    }
    BackHandler(enabled = screen != "home" && screen != "form") { back() }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
            Text("AntiHB", Modifier.padding(horizontal = 20.dp, vertical = 10.dp), style = MaterialTheme.typography.titleLarge)
            HorizontalDivider()
            if (!loaded) {
                Column(Modifier.padding(24.dp)) {
                    CircularProgressIndicator()
                    Text("Loading your journal...")
                }
            } else when (screen) {
                "home" -> HomeScreen(
                    onAdd = { screen = "add" },
                    onDashboard = { screen = "dashboard" },
                    onBackup = { screen = "backup" },
                    onEndHeartburn = OngoingAttackRule.active(entries, now)?.let { attack ->
                        { entryId = attack.id; kind = EntryKind.HEARTBURN; endNow = true; screen = "form" }
                    },
                )
                "add" -> Menu {
                    Button(onClick = { kind = EntryKind.FOOD; entryId = null; endNow = false; screen = "form" }) { Text(stringResource(R.string.add_food)) }
                    Button(onClick = { kind = EntryKind.DRINK; entryId = null; endNow = false; screen = "form" }) { Text(stringResource(R.string.add_drinks)) }
                    Button(onClick = { kind = EntryKind.HEARTBURN; entryId = null; endNow = false; screen = "form" }) { Text(stringResource(R.string.add_heartburn)) }
                    OutlinedButton(onClick = { back() }) { Text(stringResource(R.string.back)) }
                }
                "form" -> key(entryId, kind) {
                    EntryForm(vm, kind, selected, endNow,
                        onSaved = { screen = if (entryId == null) "home" else "details" },
                        onBack = { screen = if (entryId == null) "add" else "details" },
                    )
                }
                "dashboard" -> Menu {
                    Text("Dashboard", style = MaterialTheme.typography.headlineSmall)
                    Button(onClick = { hybrid = false; screen = "chart" }) { Text("Heartburn cadence") }
                    Button(onClick = { hybrid = true; screen = "chart" }) { Text("Hybrid cadence") }
                    OutlinedButton(onClick = { back() }) { Text("Back") }
                }
                "chart" -> Menu {
                    Text(if (hybrid) "Hybrid cadence" else "Heartburn cadence", style = MaterialTheme.typography.headlineSmall)
                    if (range == null) {
                        Text("No data yet. Add food, drinks or heartburn to see your dashboard.")
                        Button(onClick = { screen = "add" }) { Text("Add data") }
                    } else DailyChart(entries, range, today, zone, hybrid) { day = it.toEpochDay(); screen = "day" }
                    OutlinedButton(onClick = { back() }) { Text("Back") }
                }
                "day" -> DayView(entries, LocalDate.ofEpochDay(day), zone, now, range,
                    onDay = { day = it.toEpochDay() },
                    onEntry = { entryId = it.id; screen = "details" },
                    onBack = { back() },
                )
                "details" -> if (selected == null) {
                    Menu { Text("The entry is no longer available."); OutlinedButton(onClick = { screen = "day" }) { Text("Back") } }
                } else EntryDetails(selected, vm,
                    onEdit = { kind = selected.kind; endNow = false; screen = "form" },
                    onDeleted = { entryId = null; screen = "day" },
                    onBack = { back() },
                )
                "backup" -> BackupScreen(vm) { back() }
            }
        }
        if (message != null) AlertDialog(
            onDismissRequest = { vm.clearMessage() },
            title = { Text("Journal update") },
            text = { Text(message.orEmpty()) },
            confirmButton = { TextButton(onClick = { vm.clearMessage() }) { Text("OK") } },
        )
    }
}

@Composable
private fun Menu(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}
