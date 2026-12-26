package com.personal.dailycheck.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

enum class RecurrenceType(val label: String) {
    DAILY("Every Day"),
    WEEKDAYS("Weekdays (Mon-Fri)"),
    WEEKENDS("Weekends (Sat-Sun)"),
    CUSTOM_DAYS("Specific Days"),
    EVERY_X_DAYS("Every X Days"),
    ONCE("One-Time")
}

data class TaskItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: String = "Personal",
    val recurrence: RecurrenceType = RecurrenceType.DAILY,
    val customDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7), // ISO 1=Mon .. 7=Sun
    val intervalDays: Int = 2,
    val startDate: String = LocalDate.now().toString(), // yyyy-MM-dd
    val isPaused: Boolean = false
) {
    fun isScheduledFor(date: LocalDate): Boolean {
        if (isPaused) return false
        val start = runCatching { LocalDate.parse(startDate) }.getOrDefault(LocalDate.now())
        if (date.isBefore(start)) return false

        return when (recurrence) {
            RecurrenceType.DAILY -> true
            RecurrenceType.WEEKDAYS -> date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
            RecurrenceType.WEEKENDS -> date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
            RecurrenceType.CUSTOM_DAYS -> customDays.contains(date.dayOfWeek.value)
            RecurrenceType.EVERY_X_DAYS -> {
                val interval = intervalDays.coerceAtLeast(1)
                val diff = ChronoUnit.DAYS.between(start, date)
                diff >= 0 && diff % interval == 0L
            }
            RecurrenceType.ONCE -> date == start
        }
    }

    fun recurrenceShortLabel(): String = when (recurrence) {
        RecurrenceType.DAILY -> "Daily"
        RecurrenceType.WEEKDAYS -> "Weekdays"
        RecurrenceType.WEEKENDS -> "Weekends"
        RecurrenceType.CUSTOM_DAYS -> {
            val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            customDays.sorted().mapNotNull { names.getOrNull(it - 1) }.joinToString(", ")
        }
        RecurrenceType.EVERY_X_DAYS -> "Every $intervalDays days"
        RecurrenceType.ONCE -> "Once ($startDate)"
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class WidgetThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    TRANSLUCENT_DARK("Glass Dark"),
    TRANSLUCENT_LIGHT("Glass Light")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentHex: Long = 0xFF6366F1,
    val widgetTheme: WidgetThemeMode = WidgetThemeMode.DARK,
    val widgetHideCompleted: Boolean = false,
    val widgetCompactRows: Boolean = false,
    val showCheckInBanner: Boolean = true,
    val categories: List<String> = listOf("Personal", "Health", "Study", "Work", "Home")
)

data class DayStat(
    val date: LocalDate,
    val scheduled: Int,
    val completed: Int
) {
    val rate: Float
        get() = if (scheduled == 0) 0f else completed.toFloat() / scheduled.toFloat()
}

data class TaskStats(
    val task: TaskItem,
    val scheduledLast30: Int,
    val completedLast30: Int,
    val currentStreak: Int
) {
    val rate: Float
        get() = if (scheduledLast30 == 0) 0f else completedLast30.toFloat() / scheduledLast30.toFloat()
}
