package com.personal.dailycheck

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.dailycheck.data.*
import com.personal.dailycheck.ui.AccentPresets
import com.personal.dailycheck.ui.DailyCheckTheme
import com.personal.dailycheck.ui.StatsScreen
import com.personal.dailycheck.widget.DailyCheckWidgetProvider
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DailyCheckApp(refreshTrigger = resumeTick.intValue)
        }
    }

    override fun onResume() {
        super.onResume()
        // Reload fresh state whenever returning to the app (e.g. after checking off tasks on the widget)
        resumeTick.intValue++
    }
}

private enum class NavTab(val label: String) {
    TODAY("Today"),
    TASKS("Tasks"),
    STATS("Stats"),
    CUSTOMIZE("Customize")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyCheckApp(refreshTrigger: Int) {
    val context = LocalContext.current
    val repo = remember { TaskRepository(context) }

    var tasks by remember { mutableStateOf(repo.getTasks()) }
    var completions by remember { mutableStateOf(repo.getAllCompletions()) }
    var settings by remember { mutableStateOf(repo.getSettings()) }
    var currentTab by remember { mutableStateOf(NavTab.TODAY) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    fun reloadFromStorage() {
        tasks = repo.getTasks()
        completions = repo.getAllCompletions()
        settings = repo.getSettings()
    }

    fun syncWidget() {
        DailyCheckWidgetProvider.refreshAllWidgets(context)
    }

    LaunchedEffect(refreshTrigger) {
        reloadFromStorage()
        syncWidget()
    }

    val today = LocalDate.now()
    val todayKey = today.toString()
    val todayTasks = remember(tasks, todayKey) { tasks.filter { it.isScheduledFor(today) } }
    val todayDoneIds = completions[todayKey] ?: emptySet()

    DailyCheckTheme(themeMode = settings.themeMode, accentHex = settings.accentHex) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = when (currentTab) {
                                    NavTab.TODAY -> "DailyCheck"
                                    NavTab.TASKS -> "All Tasks & Repeats"
                                    NavTab.STATS -> "Tracking & Charts"
                                    NavTab.CUSTOMIZE -> "Customize & Widget"
                                },
                                fontWeight = FontWeight.Bold
                            )
                            if (currentTab == NavTab.TODAY) {
                                Text(
                                    text = today.format(DateTimeFormatter.ofPattern("EEEE, MMM d")),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            syncWidget()
                            Toast.makeText(context, "Home screen widget synced", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Rounded.Widgets, contentDescription = "Sync widget")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            floatingActionButton = {
                if (currentTab == NavTab.TODAY || currentTab == NavTab.TASKS) {
                    FloatingActionButton(
                        onClick = {
                            editingTask = null
                            showAddDialog = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add Task")
                    }
                }
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = currentTab == NavTab.TODAY,
                        onClick = { currentTab = NavTab.TODAY },
                        icon = { Icon(Icons.Rounded.Today, contentDescription = null) },
                        label = { Text("Today") }
                    )
                    NavigationBarItem(
                        selected = currentTab == NavTab.TASKS,
                        onClick = { currentTab = NavTab.TASKS },
                        icon = { Icon(Icons.Rounded.Checklist, contentDescription = null) },
                        label = { Text("Tasks") }
                    )
                    NavigationBarItem(
                        selected = currentTab == NavTab.STATS,
                        onClick = { currentTab = NavTab.STATS },
                        icon = { Icon(Icons.Rounded.BarChart, contentDescription = null) },
                        label = { Text("Stats") }
                    )
                    NavigationBarItem(
                        selected = currentTab == NavTab.CUSTOMIZE,
                        onClick = { currentTab = NavTab.CUSTOMIZE },
                        icon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                        label = { Text("Customize") }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (currentTab) {
                    NavTab.TODAY -> TodayScreen(
                        todayTasks = todayTasks,
                        completedIds = todayDoneIds,
                        showCheckInBanner = settings.showCheckInBanner,
                        onToggle = { taskId ->
                            repo.toggleTaskCompletion(taskId, today)
                            reloadFromStorage()
                            syncWidget()
                        },
                        onMarkDone = { taskId ->
                            repo.setTaskCompletion(taskId, true, today)
                            reloadFromStorage()
                            syncWidget()
                        }
                    )

                    NavTab.TASKS -> TasksManageScreen(
                        tasks = tasks,
                        onEdit = {
                            editingTask = it
                            showAddDialog = true
                        },
                        onTogglePause = { t ->
                            val updated = tasks.map { if (it.id == t.id) it.copy(isPaused = !it.isPaused) else it }
                            repo.saveTasks(updated)
                            reloadFromStorage()
                            syncWidget()
                        },
                        onDelete = { t ->
                            val updated = tasks.filterNot { it.id == t.id }
                            repo.saveTasks(updated)
                            reloadFromStorage()
                            syncWidget()
                        }
                    )

                    NavTab.STATS -> {
                        val stats7 = remember(tasks, completions) { repo.getDailyStats(7, today) }
                        val stats14 = remember(tasks, completions) { repo.getDailyStats(14, today) }
                        val stats30 = remember(tasks, completions) { repo.getDailyStats(30, today) }
                        val stats84 = remember(tasks, completions) { repo.getDailyStats(84, today) }
                        val streaks = remember(tasks, completions) { repo.getOverallStreak(today) }
                        val perTask = remember(tasks, completions) { repo.getPerTaskStats(today) }

                        StatsScreen(
                            stats7 = stats7,
                            stats14 = stats14,
                            stats30 = stats30,
                            stats84 = stats84,
                            currentStreak = streaks.first,
                            bestStreak = streaks.second,
                            perTaskStats = perTask,
                            onGenerateDemo = {
                                repo.generateDemoHistory()
                                reloadFromStorage()
                                syncWidget()
                                Toast.makeText(context, "Loaded 45 days of sample history", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }

                    NavTab.CUSTOMIZE -> CustomizeScreen(
                        settings = settings,
                        onUpdateSettings = { newSettings ->
                            repo.saveSettings(newSettings)
                            reloadFromStorage()
                            syncWidget()
                        },
                        onCopyBackup = {
                            val json = repo.exportBackupJson()
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("DailyCheck Backup", json))
                            Toast.makeText(context, "JSON backup copied to clipboard", Toast.LENGTH_SHORT).show()
                        },
                        onClearHistory = {
                            repo.clearAllHistory()
                            reloadFromStorage()
                            syncWidget()
                            Toast.makeText(context, "Completion history cleared", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }

        if (showAddDialog) {
            TaskEditorDialog(
                initial = editingTask,
                categories = settings.categories,
                onDismiss = { showAddDialog = false },
                onSave = { saved ->
                    val updated = if (editingTask == null) {
                        tasks + saved
                    } else {
                        tasks.map { if (it.id == saved.id) saved else it }
                    }
                    repo.saveTasks(updated)
                    reloadFromStorage()
                    syncWidget()
                    showAddDialog = false
                }
            )
        }
    }
}

@Composable
private fun TodayScreen(
    todayTasks: List<TaskItem>,
    completedIds: Set<String>,
    showCheckInBanner: Boolean,
    onToggle: (String) -> Unit,
    onMarkDone: (String) -> Unit
) {
    val doneCount = todayTasks.count { completedIds.contains(it.id) }
    val total = todayTasks.size
    val progress = if (total == 0) 0f else doneCount.toFloat() / total.toFloat()
    val pendingTasks = todayTasks.filter { !completedIds.contains(it.id) }
    var dismissedPrompt by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
    ) {
        // Progress Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (total > 0 && doneCount == total) "All tasks completed!" else "Today's Progress",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$doneCount of $total completed • Unchecked stays Not Completed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = "${(progress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Daily Check-In Prompt Banner (asks about pending tasks one-by-one)
        if (showCheckInBanner && !dismissedPrompt && pendingTasks.isNotEmpty()) {
            val nextPending = pendingTasks.first()
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Daily Check-In (${pendingTasks.size} left)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(
                                onClick = { dismissedPrompt = true },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Did you complete "${nextPending.title}"?",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onMarkDone(nextPending.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Yes, Done")
                            }
                            OutlinedButton(
                                onClick = { dismissedPrompt = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Not Yet")
                            }
                        }
                    }
                }
            }
        }

        if (todayTasks.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No tasks scheduled for today",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap + below to add a repeating daily task. It will automatically appear on your Home Screen widget.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            val ordered = todayTasks.sortedBy { completedIds.contains(it.id) }
            items(ordered, key = { it.id }) { task ->
                val isDone = completedIds.contains(task.id)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle(task.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (isDone) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${task.category} • ${task.recurrenceShortLabel()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isDone) Color(0xFF10B981).copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = if (isDone) "DONE" else "TODO",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDone) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TasksManageScreen(
    tasks: List<TaskItem>,
    onEdit: (TaskItem) -> Unit,
    onTogglePause: (TaskItem) -> Unit,
    onDelete: (TaskItem) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
    ) {
        item {
            Text(
                text = "Tasks repeat automatically according to their schedule without asking. Pause or edit any task below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        items(tasks, key = { it.id }) { task ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (task.isPaused) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Repeat,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${task.recurrenceShortLabel()} • ${task.category}" +
                                    if (task.isPaused) " • PAUSED" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { onTogglePause(task) }) {
                        Icon(
                            imageVector = if (task.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = "Pause or Resume"
                        )
                    }
                    IconButton(onClick = { onEdit(task) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = { onDelete(task) }) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Delete",
                            tint = Color(0xFFF43F5E)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomizeScreen(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onCopyBackup: () -> Unit,
    onClearHistory: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
    ) {
        // Home Screen Widget Customization
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Home Screen Widget Style",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Long-press your phone Home Screen → Widgets → DailyCheck Tasks to add it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(WidgetThemeMode.entries) { mode ->
                            FilterChip(
                                selected = settings.widgetTheme == mode,
                                onClick = { onUpdateSettings(settings.copy(widgetTheme = mode)) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SettingSwitchRow(
                        title = "Hide completed tasks on widget",
                        subtitle = "Keep only remaining tasks visible on home screen",
                        checked = settings.widgetHideCompleted,
                        onCheckedChange = { onUpdateSettings(settings.copy(widgetHideCompleted = it)) }
                    )
                    SettingSwitchRow(
                        title = "Compact widget rows",
                        subtitle = "Fit more tasks at once without scrolling",
                        checked = settings.widgetCompactRows,
                        onCheckedChange = { onUpdateSettings(settings.copy(widgetCompactRows = it)) }
                    )
                }
            }
        }

        // App Appearance
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "App Theme & Accent Color",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateSettings(settings.copy(themeMode = mode)) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AccentPresets.forEach { (_, hex) ->
                            val selected = settings.accentHex == hex
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { onUpdateSettings(settings.copy(accentHex = hex)) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    SettingSwitchRow(
                        title = "Daily Check-In Prompt Banner",
                        subtitle = "Ask about pending tasks at the top of the Today tab",
                        checked = settings.showCheckInBanner,
                        onCheckedChange = { onUpdateSettings(settings.copy(showCheckInBanner = it)) }
                    )
                }
            }
        }

        // Backup & Reset
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Local Data & Backup",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "All tasks and tracking history stay 100% locally on your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onCopyBackup, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy JSON")
                        }
                        OutlinedButton(onClick = onClearHistory, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear Stats")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TaskEditorDialog(
    initial: TaskItem?,
    categories: List<String>,
    onDismiss: () -> Unit,
    onSave: (TaskItem) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: categories.firstOrNull() ?: "Personal") }
    var recurrence by remember { mutableStateOf(initial?.recurrence ?: RecurrenceType.DAILY) }
    var customDays by remember { mutableStateOf(initial?.customDays ?: setOf(1, 2, 3, 4, 5)) }
    var intervalText by remember { mutableStateOf((initial?.intervalDays ?: 2).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Daily Task" else "Edit Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                Text("Auto-Repeat Schedule", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RecurrenceType.entries) { rec ->
                        FilterChip(
                            selected = recurrence == rec,
                            onClick = { recurrence = rec },
                            label = { Text(rec.label) }
                        )
                    }
                }

                if (recurrence == RecurrenceType.CUSTOM_DAYS) {
                    val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        dayLabels.forEachIndexed { idx, lbl ->
                            val isoDay = idx + 1
                            val active = customDays.contains(isoDay)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable {
                                        customDays = if (active && customDays.size > 1) {
                                            customDays - isoDay
                                        } else {
                                            customDays + isoDay
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                if (recurrence == RecurrenceType.EVERY_X_DAYS) {
                    OutlinedTextField(
                        value = intervalText,
                        onValueChange = { intervalText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Repeat every X days") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.trim().isNotEmpty(),
                onClick = {
                    val item = (initial ?: TaskItem(title = title.trim())).copy(
                        title = title.trim(),
                        category = category,
                        recurrence = recurrence,
                        customDays = customDays,
                        intervalDays = intervalText.toIntOrNull()?.coerceAtLeast(1) ?: 2
                    )
                    onSave(item)
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
