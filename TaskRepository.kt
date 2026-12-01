package com.example.checklist

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

data class Task(
    val id: Long,
    val date: LocalDate,
    val text: String,
    val done: Boolean,
)

/** Хранит задачи в SharedPreferences (JSON). Задачи прошлых месяцев удаляются. */
class TaskRepository(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("checklist", Context.MODE_PRIVATE)

    fun load(): List<Task> = synchronized(LOCK) {
        val raw = prefs.getString(KEY, "[]") ?: "[]"
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Task(
                id = o.getLong("id"),
                date = LocalDate.parse(o.getString("date")),
                text = o.getString("text"),
                done = o.getBoolean("done"),
            )
        }
    }

    fun save(tasks: List<Task>) = synchronized(LOCK) {
        val arr = JSONArray()
        tasks.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("date", t.date.toString())
                    .put("text", t.text)
                    .put("done", t.done)
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    /** Каждый новый месяц старые заметки стираются: оставляем только текущий месяц. */
    fun cleanupOldMonths() {
        val current = YearMonth.now()
        val all = load()
        val kept = all.filter { YearMonth.from(it.date) == current }
        if (kept.size != all.size) save(kept)
    }

    private companion object {
        val LOCK = Any()
        const val KEY = "tasks"
    }
}
