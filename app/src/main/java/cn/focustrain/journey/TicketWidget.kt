package cn.focustrain.journey

import android.appwidget.*
import android.content.*
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews

class TicketWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        refresh(context, Store.get(context))

    companion object {
        fun refresh(context: Context, s: Store) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TicketWidget::class.java))
            if (ids.isEmpty()) return
            val t = s.active
            val left = t?.remaining(System.currentTimeMillis()) ?: 0
            val ticking = left > 0 && t?.paused == false
            val v = RemoteViews(context.packageName, R.layout.ticket)
            v.setTextViewText(R.id.route, s.route.label)
            v.setViewVisibility(R.id.timer, if (ticking) View.VISIBLE else View.GONE)
            v.setChronometerCountDown(R.id.timer, true)
            v.setChronometer(R.id.timer, SystemClock.elapsedRealtime() + left, null, ticking)
            v.setTextViewText(
                R.id.status,
                when {
                    t == null ->
                        Progress(s.history, java.time.LocalDate.now(), s.goals).let {
                            "今日 ${it.done} / ${it.goal} 分钟  ·  点击出发"
                        }
                    t.paused -> "已暂停  ·  " + clock(left)
                    left == 0L -> "已到站  ·  查看纪念票"
                    else -> t.route.vehicle.title + "  ·  " + t.route.number
                },
            )
            v.setOnClickPendingIntent(R.id.widget, s.open)
            manager.updateAppWidget(ids, v)
        }
    }
}
