package com.personal.dailycheck.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.personal.dailycheck.R
import com.personal.dailycheck.data.TaskItem
import com.personal.dailycheck.data.TaskRepository
import com.personal.dailycheck.data.WidgetThemeMode
import java.time.LocalDate

class DailyCheckWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return DailyCheckRemoteViewsFactory(applicationContext)
    }
}

private class DailyCheckRemoteViewsFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<TaskItem> = emptyList()
    private var completedIds: Set<String> = emptySet()
    private var isLightTheme: Boolean = false
    private var compactRows: Boolean = false

    override fun onCreate() {
        loadData()
    }

    override fun onDataSetChanged() {
        loadData()
    }

    private fun loadData() {
        val repo = TaskRepository(context)
        val settings = repo.getSettings()
        val today = LocalDate.now()
        val allToday = repo.getTasksForDate(today)
        completedIds = repo.getCompletedIdsForDate(today)
        isLightTheme = settings.widgetTheme == WidgetThemeMode.LIGHT ||
            settings.widgetTheme == WidgetThemeMode.TRANSLUCENT_LIGHT
        compactRows = settings.widgetCompactRows

        val filtered = if (settings.widgetHideCompleted) {
            allToday.filter { !completedIds.contains(it.id) }
        } else {
            // Put uncompleted tasks first so you always see what's left right away
            allToday.sortedBy { completedIds.contains(it.id) }
        }
        items = filtered
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_task_item)
        if (position !in items.indices) return rv

        val task = items[position]
        val isDone = completedIds.contains(task.id)

        rv.setTextViewText(R.id.widget_item_title, task.title)
        rv.setTextViewText(R.id.widget_item_meta, "${task.category} • ${task.recurrenceShortLabel()}")
        rv.setViewVisibility(R.id.widget_item_meta, if (compactRows) View.GONE else View.VISIBLE)

        // Checkbox icon
        rv.setImageViewResource(
            R.id.widget_item_checkbox,
            if (isDone) R.drawable.ic_widget_check_done else R.drawable.ic_widget_check_todo
        )

        // Text color & strikethrough
        val activeText = if (isLightTheme) Color.parseColor("#0F172A") else Color.parseColor("#F8FAFC")
        val mutedText = if (isLightTheme) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")
        val metaText = if (isLightTheme) Color.parseColor("#64748B") else Color.parseColor("#94A3B8")

        rv.setTextColor(R.id.widget_item_title, if (isDone) mutedText else activeText)
        rv.setTextColor(R.id.widget_item_meta, metaText)
        rv.setInt(
            R.id.widget_item_title,
            "setPaintFlags",
            if (isDone) Paint.STRIKE_THRU_TEXT_FLAG or Paint.ANTI_ALIAS_FLAG else Paint.ANTI_ALIAS_FLAG
        )

        rv.setTextViewText(R.id.widget_item_status, if (isDone) "DONE" else "TODO")
        rv.setTextColor(
            R.id.widget_item_status,
            if (isDone) Color.parseColor("#10B981") else mutedText
        )

        // Fill-in intent for one-tap completion straight on the home screen
        val fillInIntent = Intent().apply {
            putExtra(DailyCheckWidgetProvider.EXTRA_TASK_ID, task.id)
        }
        rv.setOnClickFillInIntent(R.id.widget_item_row, fillInIntent)

        return rv
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long {
        return items.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()
    }

    override fun hasStableIds(): Boolean = true
}
