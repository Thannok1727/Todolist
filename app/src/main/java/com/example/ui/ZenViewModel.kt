package com.example.ui

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.Habit
import com.example.data.IdeaNote
import com.example.data.Task
import com.example.data.ZenRepository
import com.example.receiver.AlarmReceiver
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ZenViewModel(private val repository: ZenRepository) : ViewModel() {

    // Tasks flow from Database
    val tasks: StateFlow<List<Task>> = repository.getTasks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Habits flow from Database
    val habits: StateFlow<List<Habit>> = repository.getHabits()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Notes flow from Database
    val notes: StateFlow<List<IdeaNote>> = repository.getNotes()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Countdown Timer State (Active Timer)
    private val _activeTaskId = MutableStateFlow<Int?>(null)
    val activeTaskId = _activeTaskId.asStateFlow()

    private val _timerRemaining = MutableStateFlow<Int>(0)
    val timerRemaining = _timerRemaining.asStateFlow()

    private val _timerIsRunning = MutableStateFlow<Boolean>(false)
    val timerIsRunning = _timerIsRunning.asStateFlow()

    private var timerJob: Job? = null

    // Add Task
    fun addTask(title: String, description: String, category: String, durationMin: Int) {
        viewModelScope.launch {
            val durationSec = durationMin * 60
            val newTask = Task(
                title = title,
                description = description,
                category = category,
                timerDurationSec = durationSec,
                timerRemainingSec = durationSec
            )
            repository.saveTask(newTask)
        }
    }

    // Toggle Task completion
    fun toggleTaskCompletion(task: Task) {
        viewModelScope.launch {
            val updated = task.copy(isCompleted = !task.isCompleted)
            repository.updateTask(updated)
            // If completed, cancel any timers running for this specific task
            if (updated.isCompleted && _activeTaskId.value == task.id) {
                stopTimerInternal()
            }
        }
    }

    // Delete Task
    fun deleteTask(task: Task, context: Context) {
        viewModelScope.launch {
            cancelAlarmForTask(task, context)
            if (_activeTaskId.value == task.id) {
                stopTimerInternal()
            }
            repository.deleteTask(task)
        }
    }

    // Alarm management
    fun setAlarmForTask(task: Task, triggerTimeMs: Long, context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("TASK_TITLE", task.title)
            putExtra("TASK_ID", task.id)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            task.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerTimeMs,
                        pendingIntent
                    )
                } else {
                    alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        triggerTimeMs,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTimeMs,
                    pendingIntent
                )
            }

            viewModelScope.launch {
                repository.updateTask(task.copy(alarmTimestamp = triggerTimeMs, isAlarmSet = true))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun cancelAlarmForTask(task: Task, context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            task.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.cancel(pendingIntent)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        viewModelScope.launch {
            repository.updateTask(task.copy(alarmTimestamp = null, isAlarmSet = false))
        }
    }

    // Timer controls
    fun selectTaskForTimer(task: Task) {
        stopTimerInternal()
        _activeTaskId.value = task.id
        _timerRemaining.value = task.timerRemainingSec
        _timerIsRunning.value = false
    }

    fun toggleTimer(task: Task) {
        if (_activeTaskId.value != task.id) {
            selectTaskForTimer(task)
        }

        if (_timerIsRunning.value) {
            pauseTimer(task)
        } else {
            startTimer(task)
        }
    }

    private fun startTimer(task: Task) {
        _timerIsRunning.value = true
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_timerRemaining.value > 0 && _timerIsRunning.value) {
                delay(1000)
                _timerRemaining.value -= 1
                repository.updateTask(task.copy(timerRemainingSec = _timerRemaining.value, isTimerActive = true))
            }
            if (_timerRemaining.value == 0) {
                _timerIsRunning.value = false
                _activeTaskId.value = null
                // Mark completed when countdown ends
                repository.updateTask(task.copy(timerRemainingSec = 0, isTimerActive = false, isCompleted = true))
            }
        }
    }

    private fun pauseTimer(task: Task) {
        _timerIsRunning.value = false
        timerJob?.cancel()
        viewModelScope.launch {
            repository.updateTask(task.copy(timerRemainingSec = _timerRemaining.value, isTimerActive = false))
        }
    }

    fun resetTimer(task: Task) {
        _timerIsRunning.value = false
        timerJob?.cancel()
        _timerRemaining.value = task.timerDurationSec
        viewModelScope.launch {
            repository.updateTask(task.copy(timerRemainingSec = task.timerDurationSec, isTimerActive = false))
        }
    }

    private fun stopTimerInternal() {
        _timerIsRunning.value = false
        timerJob?.cancel()
        _activeTaskId.value = null
        _timerRemaining.value = 0
    }

    // Habits Section
    fun addHabit(name: String, description: String = "", category: String = "Routine") {
        viewModelScope.launch {
            val newHabit = Habit(
                name = name,
                description = description,
                category = category
            )
            repository.saveHabit(newHabit)
        }
    }

    fun toggleHabitCompletion(habit: Habit) {
        viewModelScope.launch {
            val currentMillis = System.currentTimeMillis()
            val wasCompletedToday = habit.isCompletedToday
            val newStreak: Int
            val lastCompleted: Long

            if (!wasCompletedToday) {
                // Check if last completed was yesterday to keep streak, or brand new
                val isYesterday = isYesterday(habit.lastCompletedTimestamp, currentMillis)
                newStreak = if (habit.lastCompletedTimestamp == 0L || isYesterday) {
                    habit.streak + 1
                } else {
                    1 // Reset to 1 if we missed a day
                }
                lastCompleted = currentMillis
            } else {
                newStreak = (habit.streak - 1).coerceAtLeast(0)
                lastCompleted = 0L // clear last completed timestamp if toggled off
            }

            val updated = habit.copy(
                isCompletedToday = !wasCompletedToday,
                streak = newStreak,
                lastCompletedTimestamp = lastCompleted
            )
            repository.updateHabit(updated)
        }
    }

    fun updateHabitNoteAndIdeas(habit: Habit, newNote: String) {
        viewModelScope.launch {
            repository.updateHabit(habit.copy(note = newNote))
        }
    }

    fun deleteHabit(habit: Habit) {
        viewModelScope.launch {
            repository.deleteHabit(habit)
        }
    }

    // Floating Idea Notes Section
    fun addNote(title: String, content: String, tag: String = "Idea") {
        viewModelScope.launch {
            val newNote = IdeaNote(
                title = title,
                content = content,
                tag = tag
            )
            repository.saveNote(newNote)
        }
    }

    fun deleteNote(note: IdeaNote) {
        viewModelScope.launch {
            repository.deleteNote(note)
        }
    }

    // Helper functions
    private fun isYesterday(lastTime: Long, currentTime: Long): Boolean {
        if (lastTime == 0L) return false
        val diff = currentTime - lastTime
        val oneDayMs = 24 * 60 * 60 * 1000L
        return diff in oneDayMs..(oneDayMs * 2)
    }
}

class ZenViewModelFactory(private val repository: ZenRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ZenViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ZenViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
