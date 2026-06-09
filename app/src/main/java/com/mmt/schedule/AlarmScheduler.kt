package com.mmt.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object AlarmScheduler {

    fun nextTrigger(hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= now.timeInMillis) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    private fun pendingIntent(c: Context, b: Block): PendingIntent {
        val i = Intent(c, AlarmReceiver::class.java).apply {
            putExtra("id", b.id)
            putExtra("hour", b.hour)
            putExtra("minute", b.minute)
            putExtra("title", b.title)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(c, b.id, i, flags)
    }

    fun scheduleOne(c: Context, b: Block) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val t = nextTrigger(b.hour, b.minute)
        val pi = pendingIntent(c, b)
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
        }
    }

    fun cancelOne(c: Context, id: Int) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val i = Intent(c, AlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            c, id, i,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            am.cancel(pi)
            pi.cancel()
        }
    }

    fun rescheduleAll(c: Context) {
        for (id in ScheduleStore.loadScheduledIds(c)) cancelOne(c, id)
        if (!ScheduleStore.isNotifyEnabled(c)) {
            ScheduleStore.saveScheduledIds(c, emptySet())
            return
        }
        val blocks = ScheduleStore.loadBlocks(c).filter { it.notify }
        for (b in blocks) scheduleOne(c, b)
        ScheduleStore.saveScheduledIds(c, blocks.map { it.id }.toSet())
    }
}
