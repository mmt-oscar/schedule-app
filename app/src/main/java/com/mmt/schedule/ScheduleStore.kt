package com.mmt.schedule

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object ScheduleStore {
    private const val PREFS = "schedule_prefs"
    private const val KEY_BLOCKS = "blocks"
    private const val KEY_NOTIFY = "notify_enabled"
    private const val KEY_SCHED_IDS = "scheduled_ids"

    fun defaults(): List<Block> = listOf(
        Block(1, 6, 30, "تحليل + تداول"),
        Block(2, 9, 0, "نادي رياضة"),
        Block(3, 10, 0, "عمل + تداول + تحليل سريع"),
        Block(4, 19, 0, "نادي رياضة"),
        Block(5, 21, 0, "تحليل + تداول"),
        Block(6, 23, 0, "نوم")
    )

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadBlocks(c: Context): List<Block> {
        val s = prefs(c).getString(KEY_BLOCKS, null) ?: return defaults()
        return try {
            val arr = JSONArray(s)
            val out = ArrayList<Block>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Block(
                        o.getInt("id"),
                        o.getInt("hour"),
                        o.getInt("minute"),
                        o.getString("title"),
                        o.optBoolean("notify", true)
                    )
                )
            }
            out
        } catch (e: Exception) {
            defaults()
        }
    }

    fun saveBlocks(c: Context, blocks: List<Block>) {
        val arr = JSONArray()
        for (b in blocks) {
            val o = JSONObject()
            o.put("id", b.id)
            o.put("hour", b.hour)
            o.put("minute", b.minute)
            o.put("title", b.title)
            o.put("notify", b.notify)
            arr.put(o)
        }
        prefs(c).edit().putString(KEY_BLOCKS, arr.toString()).apply()
    }

    fun isNotifyEnabled(c: Context) = prefs(c).getBoolean(KEY_NOTIFY, true)
    fun setNotifyEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_NOTIFY, v).apply()

    fun loadScheduledIds(c: Context): Set<Int> {
        val s = prefs(c).getString(KEY_SCHED_IDS, "") ?: ""
        return if (s.isEmpty()) emptySet() else s.split(",").mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun saveScheduledIds(c: Context, ids: Set<Int>) =
        prefs(c).edit().putString(KEY_SCHED_IDS, ids.joinToString(",")).apply()
}
