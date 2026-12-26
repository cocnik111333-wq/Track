package com.personal.dailycheck.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.personal.dailycheck.MainActivity
import com.personal.dailycheck.R
import com.personal.dailycheck.data.TaskRepository
import com.personal.dailycheck.data.WidgetThemeMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class DailyCheckWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE_TASK -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                if (!taskId.isNullOrBlank()) {
                    val repo = TaskRepository(context)
                    repo.toggleTaskCompletion(taskId, LocalDate.now())
                    refreshAllWidgets(context)
                }
            }
            ACTION_REFRESH,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_BOOT_COMPLETED -> {
                refreshAllWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_TASK = "com.personal.dailycheck.ACTION_TOGGLE_TASK"
        const val ACTION_REFRESH = "com.personal.dailycheck.ACTION_REFRESH"
        const val EXTRA_TASK_ID = "extra_task_id"

        fun refreshAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, DailyCheckWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            for (id in ids) {
                updateSingleWidget(context, manager, id)
            }
            manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_task_list)
        }

        fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val repo = TaskRepository(context)
            val settings = repo.getSettings()
            val today = LocalDate.now()
            val todayTasks = repo.getTasksForDate(today)
            val completedIds = repo.getCompletedIdsForDate(today)
            val doneCount = todayTasks.count { completedIds.contains(it.id) }
            val totalCount = todayTasks.size

            val views = RemoteViews(context.packageName, R.layout.widget_daily_check)

            // Apply widget theme background & header colors
            val isLight = settings.widgetTheme == WidgetThemeMode.LIGHT ||
                settings.widgetTheme == WidgetThemeMode.TRANSLUCENT_LIGHT
            val bgRes = when (settings.widgetTheme) {
                WidgetThemeMode.DARK -> R.drawable.widget_bg_dark
                WidgetThemeMode.LIGHT -> R.drawable.widget_bg_light
                WidgetThemeMode.TRANSLUCENT_DARK -> R.drawable.widget_bg_dark_translucent
                WidgetThemeMode.TRANSLUCENT_LIGHT -> R.drawable.widget_bg_light_translucent
            }
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)

            val titleColor = if (isLight) Color.parseColor("#0F172A") else Color.parseColor("#F8FAFC")
            val subColor = if (isLight) Color.parseColor("#475569") else Color.parseColor("#94A3B8")
            val accentColor = settings.accentHex.toInt()

            views.setTextColor(R.id.widget_title, titleColor)
            views.setTextColor(R.id.widget_date, subColor)
            views.setTextColor(R.id.widget_progress, accentColor)
            views.setTextColor(R.id.widget_empty_view, subColor)

            // Header date & completion badge
            val dateText = today.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
            views.setTextViewText(R.id.widget_date, dateText)
            val badgeText = if (totalCount == 0) "No tasks" else "$doneCount/$totalCount Done"
            views.setTextViewText(R.id.widget_progress, badgeText)

            // Show empty message when no visible tasks
            val visibleCount = if (settings.widgetHideCompleted) {
                todayTasks.count { !completedIds.contains(it.id) }
            } else {
                totalCount
            }
            views.setViewVisibility(
                R.id.widget_empty_view,
                if (visibleCount == 0) View.VISIBLE else View.GONE
            )
            if (totalCount > 0 && visibleCount == 0) {
                views.setTextViewText(R.id.widget_empty_view, "All $totalCount tasks completed today!")
            } else {
                views.setTextViewText(R.id.widget_empty_view, context.getString(R.string.widget_empty))
            }

            // Bind RemoteViewsService for scrollable list
            val serviceIntent = Intent(context, DailyCheckWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                // Unique URI prevents Android from reusing stale extras
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widget_task_list, serviceIntent)
            views.setEmptyView(R.id.widget_task_list, R.id.widget_empty_view)

            // Click template for each task row (EXPLICIT intent + FLAG_MUTABLE required on Android 14+)
            val toggleIntent = Intent(context, DailyCheckWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_TASK
            }
            val togglePendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.widget_task_list, togglePendingIntent)

            // Refresh button
            val refreshIntent = Intent(context, DailyCheckWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId + 1000,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_refresh, refreshPendingIntent)

            // Open main app / stats button & header click
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId + 2000,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_open, openPendingIntent)
            views.setOnClickPendingIntent(R.id.widget_title_group, openPendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
