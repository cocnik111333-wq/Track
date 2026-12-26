package com.personal.dailycheck.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.random.Random

/**
 * Local-only persistent storage backed by SharedPreferences + JSON.
 * Uses commit() on writes so home-screen widget broadcasts always read the freshest state.
 */
class TaskRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        if (!prefs.getBoolean(KEY_INITIALIZED, false)) {
            seedStarterTasks()
            prefs.edit().putBoolean(KEY_INITIALIZED, true).commit()
        }
    }

    private fun seedStarterTasks() {
        val today = LocalDate.now().toString()
        val starters = listOf(
            TaskItem(title = "Morning walk / exercise (20 min)", category = "Health", recurrence = RecurrenceType.DAILY, startDate = today),
            TaskItem(title = "Focused study / deep work session", category = "Study", recurrence = RecurrenceType.DAILY, startDate = today),
            TaskItem(title = "Drink 2.5L water", category = "Health", recurrence = RecurrenceType.DAILY, startDate = today),
            TaskItem(title = "Review tomorrow's priorities", category = "Personal", recurrence = RecurrenceType.WEEKDAYS, startDate = today)
        )
        saveTasks(starters)
    }

    fun getTasks(): List<TaskItem> {
        val raw = prefs.getString(KEY_TASKS, "[]") ?: "[]"
        val result = mutableListOf<TaskItem>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val daysArr = o.optJSONArray("customDays")
                val daysSet = mutableSetOf<Int>()
                if (daysArr != null) {
                    for (d in 0 until daysArr.length()) {
                        daysSet.add(daysArr.getInt(d))
                    }
                }
                if (daysSet.isEmpty()) daysSet.addAll(listOf(1, 2, 3, 4, 5, 6, 7))
                val rec = runCatching {
                    RecurrenceType.valueOf(o.optString("recurrence", RecurrenceType.DAILY.name))
                }.getOrDefault(RecurrenceType.DAILY)

                result.add(
                    TaskItem(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        category = o.optString("category", "Personal"),
                        recurrence = rec,
                        customDays = daysSet,
                        intervalDays = o.optInt("intervalDays", 2).coerceAtLeast(1),
                        startDate = o.optString("startDate", LocalDate.now().toString()),
                        isPaused = o.optBoolean("isPaused", false)
                    )
                )
            }
        }
        return result
    }

    fun saveTasks(tasks: List<TaskItem>) {
        val arr = JSONArray()
        tasks.forEach { t ->
            val o = JSONObject()
            o.put("id", t.id)
            o.put("title", t.title)
            o.put("category", t.category)
            o.put("recurrence", t.recurrence.name)
            val daysArr = JSONArray()
            t.customDays.sorted().forEach { daysArr.put(it) }
            o.put("customDays", daysArr)
            o.put("intervalDays", t.intervalDays)
            o.put("startDate", t.startDate)
            o.put("isPaused", t.isPaused)
            arr.put(o)
        }
        prefs.edit().putString(KEY_TASKS, arr.toString()).commit()
    }

    /**
     * Map of date string (yyyy-MM-dd) -> Set of completed task IDs.
     * Any scheduled task NOT present in this set for a date is strictly treated as Not Completed.
     */
    fun getAllCompletions(): Map<String, Set<String>> {
        val raw = prefs.getString(KEY_COMPLETIONS, "{}") ?: "{}"
        val map = mutableMapOf<String, Set<String>>()
        runCatching {
            val root = JSONObject(raw)
            val keys = root.keys()
            while (keys.hasNext()) {
                val dateKey = keys.next()
                val arr = root.optJSONArray(dateKey) ?: continue
                val set = mutableSetOf<String>()
                for (i in 0 until arr.length()) {
                    set.add(arr.getString(i))
                }
                map[dateKey] = set
            }
        }
        return map
    }

    fun saveAllCompletions(map: Map<String, Set<String>>) {
        val root = JSONObject()
        map.forEach { (dateKey, ids) ->
            if (ids.isNotEmpty()) {
                val arr = JSONArray()
                ids.forEach { arr.put(it) }
                root.put(dateKey, arr)
            }
        }
        prefs.edit().putString(KEY_COMPLETIONS, root.toString()).commit()
    }

    fun getCompletedIdsForDate(date: LocalDate): Set<String> {
        return getAllCompletions()[date.toString()] ?: emptySet()
    }

    fun toggleTaskCompletion(taskId: String, date: LocalDate = LocalDate.now()): Boolean {
        val map = getAllCompletions().toMutableMap()
        val key = date.toString()
        val current = (map[key] ?: emptySet()).toMutableSet()
        val nowDone = if (current.contains(taskId)) {
            current.remove(taskId)
            false
        } else {
            current.add(taskId)
            true
        }
        if (current.isEmpty()) map.remove(key) else map[key] = current
        saveAllCompletions(map)
        return nowDone
    }

    fun setTaskCompletion(taskId: String, completed: Boolean, date: LocalDate = LocalDate.now()) {
        val map = getAllCompletions().toMutableMap()
        val key = date.toString()
        val current = (map[key] ?: emptySet()).toMutableSet()
        if (completed) current.add(taskId) else current.remove(taskId)
        if (current.isEmpty()) map.remove(key) else map[key] = current
        saveAllCompletions(map)
    }

    fun getTasksForDate(date: LocalDate = LocalDate.now()): List<TaskItem> {
        return getTasks().filter { it.isScheduledFor(date) }
    }

    fun getSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching {
            val o = JSONObject(raw)
            val catArr = o.optJSONArray("categories")
            val cats = mutableListOf<String>()
            if (catArr != null) {
                for (i in 0 until catArr.length()) cats.add(catArr.getString(i))
            }
            AppSettings(
                themeMode = runCatching { ThemeMode.valueOf(o.optString("themeMode", "DARK")) }.getOrDefault(ThemeMode.DARK),
                accentHex = o.optLong("accentHex", 0xFF6366F1),
                widgetTheme = runCatching { WidgetThemeMode.valueOf(o.optString("widgetTheme", "DARK")) }.getOrDefault(WidgetThemeMode.DARK),
                widgetHideCompleted = o.optBoolean("widgetHideCompleted", false),
                widgetCompactRows = o.optBoolean("widgetCompactRows", false),
                showCheckInBanner = o.optBoolean("showCheckInBanner", true),
                categories = if (cats.isEmpty()) AppSettings().categories else cats
            )
        }.getOrDefault(AppSettings())
    }

    fun saveSettings(settings: AppSettings) {
        val o = JSONObject()
        o.put("themeMode", settings.themeMode.name)
        o.put("accentHex", settings.accentHex)
        o.put("widgetTheme", settings.widgetTheme.name)
        o.put("widgetHideCompleted", settings.widgetHideCompleted)
        o.put("widgetCompactRows", settings.widgetCompactRows)
        o.put("showCheckInBanner", settings.showCheckInBanner)
        val arr = JSONArray()
        settings.categories.forEach { arr.put(it) }
        o.put("categories", arr)
        prefs.edit().putString(KEY_SETTINGS, o.toString()).commit()
    }

    // ---- Analytics & Statistics ----

    fun getDailyStats(days: Int, endDate: LocalDate = LocalDate.now()): List<DayStat> {
        val tasks = getTasks()
        val completions = getAllCompletions()
        val list = mutableListOf<DayStat>()
        for (i in (days - 1) downTo 0) {
            val d = endDate.minusDays(i.toLong())
            val scheduled = tasks.filter { it.isScheduledFor(d) }
            val doneIds = completions[d.toString()] ?: emptySet()
            val doneCount = scheduled.count { doneIds.contains(it.id) }
            list.add(DayStat(date = d, scheduled = scheduled.size, completed = doneCount))
        }
        return list
    }

    fun getOverallStreak(today: LocalDate = LocalDate.now()): Pair<Int, Int> {
        val stats = getDailyStats(180, today)
        var best = 0
        var running = 0
        for (day in stats) {
            if (day.scheduled == 0) continue
            if (day.completed == day.scheduled) {
                running++
                if (running > best) best = running
            } else if (day.date != today) {
                running = 0
            }
        }
        // Current streak ending today (or yesterday if today isn't finished yet)
        var current = 0
        var idx = stats.lastIndex
        if (idx >= 0 && stats[idx].scheduled > 0 && stats[idx].completed < stats[idx].scheduled) {
            idx--
        }
        while (idx >= 0) {
            val d = stats[idx]
            if (d.scheduled == 0) {
                idx--
                continue
            }
            if (d.completed == d.scheduled) {
                current++
                idx--
            } else {
                break
            }
        }
        return current to best
    }

    fun getPerTaskStats(today: LocalDate = LocalDate.now()): List<TaskStats> {
        val tasks = getTasks()
        val completions = getAllCompletions()
        return tasks.map { task ->
            var scheduled30 = 0
            var completed30 = 0
            for (i in 0 until 30) {
                val d = today.minusDays(i.toLong())
                if (task.isScheduledFor(d)) {
                    scheduled30++
                    if (completions[d.toString()]?.contains(task.id) == true) {
                        completed30++
                    }
                }
            }
            // Task streak
            var streak = 0
            var offset = 0
            val doneToday = completions[today.toString()]?.contains(task.id) == true
            if (task.isScheduledFor(today) && !doneToday) {
                offset = 1
            }
            while (offset < 180) {
                val d = today.minusDays(offset.toLong())
                if (!task.isScheduledFor(d)) {
                    offset++
                    continue
                }
                if (completions[d.toString()]?.contains(task.id) == true) {
                    streak++
                    offset++
                } else {
                    break
                }
            }
            TaskStats(task, scheduled30, completed30, streak)
        }
    }

    fun generateDemoHistory() {
        val today = LocalDate.now()
        val start = today.minusDays(45).toString()
        val updatedTasks = getTasks().map { it.copy(startDate = start) }
        saveTasks(updatedTasks)

        val map = getAllCompletions().toMutableMap()
        val rng = Random(42)
        for (i in 1..45) {
            val d = today.minusDays(i.toLong())
            val done = mutableSetOf<String>()
            val baseProb = if (i < 10) 0.82 else 0.65
            updatedTasks.filter { it.isScheduledFor(d) }.forEach { t ->
                if (rng.nextDouble() < baseProb) {
                    done.add(t.id)
                }
            }
            if (done.isNotEmpty()) map[d.toString()] = done
        }
        saveAllCompletions(map)
    }

    fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("tasks", JSONArray(prefs.getString(KEY_TASKS, "[]") ?: "[]"))
        root.put("completions", JSONObject(prefs.getString(KEY_COMPLETIONS, "{}") ?: "{}"))
        root.put("settings", JSONObject(prefs.getString(KEY_SETTINGS, "{}") ?: "{}"))
        return root.toString(2)
    }

    fun clearAllHistory() {
        prefs.edit().remove(KEY_COMPLETIONS).commit()
    }

    companion object {
        private const val PREFS_NAME = "dailycheck_local_store"
        private const val KEY_INITIALIZED = "initialized"
        private const val KEY_TASKS = "tasks_json"
        private const val KEY_COMPLETIONS = "completions_json"
        private const val KEY_SETTINGS = "settings_json"
    }
}
