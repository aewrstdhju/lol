package com.example.checklist

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate

private val MONTHS = listOf(
    "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
    "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь",
)
private val MONTHS_GEN = listOf(
    "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря",
)
private val DOW_SHORT = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
private val DOW_FULL = listOf(
    "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье",
)

private fun LocalDate.dowIndex() = dayOfWeek.value - 1

@Composable
fun App(vm: MainViewModel) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(0) }
    var duplicating by remember { mutableStateOf<Task?>(null) }

    val today = vm.today
    val total = vm.tasks.size
    val done = vm.tasks.count { it.done }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            "${MONTHS[today.monthValue - 1]} ${today.year}",
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            "Выполнено $done из $total",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else done.toFloat() / total },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))

        var reminder by remember { mutableStateOf(Reminders.getTime(context)) }
        TextButton(
            onClick = {
                android.app.TimePickerDialog(
                    context,
                    { _, h, m ->
                        Reminders.setTime(context, h, m)
                        reminder = h to m
                    },
                    reminder.first,
                    reminder.second,
                    true,
                ).show()
            },
        ) {
            Text("🔔 Уведомление в %02d:%02d (изменить)".format(reminder.first, reminder.second))
        }
        Spacer(Modifier.height(4.dp))

        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Месяц") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Неделя") })
        }
        Spacer(Modifier.height(12.dp))

        if (tab == 0) MonthGrid(vm) else WeekStrip(vm)

        Spacer(Modifier.height(16.dp))
        DayPanel(vm, onDuplicate = { duplicating = it })
    }

    duplicating?.let { task ->
        DuplicateDialog(
            task = task,
            onDismiss = { duplicating = null },
            onConfirm = { days ->
                val n = vm.duplicate(task, days)
                Toast.makeText(context, "Добавлено задач: $n", Toast.LENGTH_SHORT).show()
                duplicating = null
            },
        )
    }
}

@Composable
private fun MonthGrid(vm: MainViewModel) {
    val today = vm.today
    val first = today.withDayOfMonth(1)
    val offset = first.dowIndex()
    val length = today.lengthOfMonth()
    val rows = (offset + length + 6) / 7

    Row(Modifier.fillMaxWidth()) {
        DOW_SHORT.forEachIndexed { i, name ->
            Text(
                name,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = if (i == 6) Color.Gray else MaterialTheme.colorScheme.onBackground,
            )
        }
    }
    Spacer(Modifier.height(4.dp))
    for (r in 0 until rows) {
        Row(Modifier.fillMaxWidth()) {
            for (c in 0..6) {
                val day = r * 7 + c - offset + 1
                if (day in 1..length) {
                    DayCell(vm, first.withDayOfMonth(day), showDow = false)
                } else {
                    Spacer(Modifier.weight(1f).aspectRatio(1f))
                }
            }
        }
    }
}

@Composable
private fun WeekStrip(vm: MainViewModel) {
    val start = vm.today.minusDays(vm.today.dowIndex().toLong())
    Row(Modifier.fillMaxWidth()) {
        for (i in 0..6) {
            val date = start.plusDays(i.toLong())
            if (date.month == vm.today.month) {
                DayCell(vm, date, showDow = true)
            } else {
                // день соседнего месяца: заметки там не хранятся
                Spacer(Modifier.weight(1f).aspectRatio(0.7f))
            }
        }
    }
}

@Composable
private fun RowScope.DayCell(vm: MainViewModel, date: LocalDate, showDow: Boolean) {
    val isSelected = date == vm.selected
    val isToday = date == vm.today
    val isSunday = date.dayOfWeek == DayOfWeek.SUNDAY
    val dayTasks = vm.tasks.filter { it.date == date }
    val allDone = dayTasks.isNotEmpty() && dayTasks.all { it.done }

    var modifier = Modifier
        .weight(1f)
        .aspectRatio(if (showDow) 0.7f else 1f)
        .padding(2.dp)
        .clip(RoundedCornerShape(8.dp))
    if (isSelected) modifier = modifier.background(MaterialTheme.colorScheme.primaryContainer)
    if (isToday) {
        modifier = modifier.border(
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
            RoundedCornerShape(8.dp),
        )
    }

    Column(
        modifier = modifier.clickable { vm.selected = date },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (showDow) {
            Text(DOW_SHORT[date.dowIndex()], style = MaterialTheme.typography.labelSmall)
        }
        Text(
            date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyLarge,
            color = if (isSunday) Color.Gray else MaterialTheme.colorScheme.onBackground,
        )
        if (dayTasks.isNotEmpty()) {
            Box(
                Modifier
                    .padding(top = 2.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (allDone) Color(0xFF2E7D32) else Color(0xFFE65100)),
            )
        }
    }
}

@Composable
private fun DayPanel(vm: MainViewModel, onDuplicate: (Task) -> Unit) {
    val date = vm.selected
    Text(
        "${DOW_FULL[date.dowIndex()]}, ${date.dayOfMonth} ${MONTHS_GEN[date.monthValue - 1]}",
        style = MaterialTheme.typography.titleLarge,
    )
    Spacer(Modifier.height(8.dp))

    if (date.dayOfWeek == DayOfWeek.SUNDAY) {
        Text(
            "Воскресенье — выходной. Задачи на этот день ставить нельзя.",
            color = Color.Gray,
        )
        return
    }

    var text by remember(date) { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text("Новая задача") },
            singleLine = true,
        )
        Spacer(Modifier.width(8.dp))
        Button(onClick = { if (vm.add(text)) text = "" }) { Text("+") }
    }
    Spacer(Modifier.height(8.dp))

    val list = vm.tasks.filter { it.date == date }.sortedBy { it.id }
    if (list.isEmpty()) {
        Text("На этот день задач нет.", color = Color.Gray)
    }
    list.forEach { task ->
        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = task.done, onCheckedChange = { vm.toggle(task.id) })
                    Text(
                        task.text,
                        modifier = Modifier.weight(1f),
                        textDecoration = if (task.done) TextDecoration.LineThrough else null,
                        color = if (task.done) Color.Gray else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onDuplicate(task) }) { Text("Дублировать") }
                    TextButton(onClick = { vm.delete(task.id) }) { Text("Удалить") }
                }
            }
        }
    }
}

@Composable
private fun DuplicateDialog(
    task: Task,
    onDismiss: () -> Unit,
    onConfirm: (Set<DayOfWeek>) -> Unit,
) {
    var chosen by remember { mutableStateOf(setOf<DayOfWeek>()) }
    val days = DayOfWeek.values().filter { it != DayOfWeek.SUNDAY }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Дублировать задачу") },
        text = {
            Column {
                Text("«${task.text}»", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Выберите дни недели — задача появится в каждый такой день до конца месяца, начиная с сегодня:",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                days.forEach { day ->
                    val checked = day in chosen
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { chosen = if (checked) chosen - day else chosen + day },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { chosen = if (checked) chosen - day else chosen + day },
                        )
                        Text(DOW_FULL[day.value - 1])
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = chosen.isNotEmpty(), onClick = { onConfirm(chosen) }) {
                Text("Дублировать")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}
