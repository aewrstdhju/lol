package com.example.checklist

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = TaskRepository(app)

    /** Сегодняшняя дата по календарю телефона. */
    var today by mutableStateOf(LocalDate.now())
        private set

    var selected by mutableStateOf(LocalDate.now())

    var tasks by mutableStateOf<List<Task>>(emptyList())
        private set

    init {
        refresh()
    }

    /** Сверка с календарём: новая дата, новый месяц (старые заметки стираются). */
    fun refresh() {
        repo.cleanupOldMonths()
        val now = LocalDate.now()
        if (YearMonth.from(selected) != YearMonth.from(now)) selected = now
        today = now
        tasks = repo.load()
    }

    private fun commit(list: List<Task>) {
        tasks = list
        repo.save(list)
    }

    private fun nextId(): Long = (tasks.maxOfOrNull { it.id } ?: 0L) + 1L

    /** @return false, если день — воскресенье или текст пустой. */
    fun add(text: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty() || selected.dayOfWeek == DayOfWeek.SUNDAY) return false
        commit(tasks + Task(nextId(), selected, clean, false))
        return true
    }

    fun toggle(id: Long) {
        commit(tasks.map { if (it.id == id) it.copy(done = !it.done) else it })
    }

    fun delete(id: Long) {
        commit(tasks.filterNot { it.id == id })
    }

    /**
     * Дублирует задачу на выбранные дни недели: каждый такой день текущего месяца,
     * начиная с сегодняшнего. Воскресенья пропускаются, одинаковые задачи не повторяются.
     * @return сколько задач добавлено
     */
    fun duplicate(task: Task, weekdays: Set<DayOfWeek>): Int {
        val end = YearMonth.from(today).atEndOfMonth()
        var id = nextId()
        val added = mutableListOf<Task>()
        var d = today
        while (!d.isAfter(end)) {
            val allowed = d.dayOfWeek in weekdays && d.dayOfWeek != DayOfWeek.SUNDAY
            val exists = (tasks + added).any { it.date == d && it.text == task.text }
            if (allowed && !exists) {
                added += Task(id++, d, task.text, false)
            }
            d = d.plusDays(1)
        }
        if (added.isNotEmpty()) commit(tasks + added)
        return added.size
    }
}
