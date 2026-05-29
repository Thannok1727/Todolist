package com.example.data

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.Flow

class ZenRepository(private val context: Context) {

    private val database: AppDatabase by lazy {
        Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "zen_focus_database"
        )
        .fallbackToDestructiveMigration()
        .build()
    }

    private val taskDao by lazy { database.taskDao() }
    private val habitDao by lazy { database.habitDao() }
    private val ideaNoteDao by lazy { database.ideaNoteDao() }

    // Tasks API
    fun getTasks(): Flow<List<Task>> = taskDao.getAllTasksFlow()
    suspend fun getTask(id: Int): Task? = taskDao.getTaskById(id)
    suspend fun saveTask(task: Task) = taskDao.insertTask(task)
    suspend fun updateTask(task: Task) = taskDao.updateTask(task)
    suspend fun deleteTask(task: Task) = taskDao.deleteTask(task)
    suspend fun deleteTaskById(id: Int) = taskDao.deleteTaskById(id)

    // Habits API
    fun getHabits(): Flow<List<Habit>> = habitDao.getAllHabitsFlow()
    suspend fun saveHabit(habit: Habit) = habitDao.insertHabit(habit)
    suspend fun updateHabit(habit: Habit) = habitDao.updateHabit(habit)
    suspend fun deleteHabit(habit: Habit) = habitDao.deleteHabit(habit)

    // Notes API
    fun getNotes(): Flow<List<IdeaNote>> = ideaNoteDao.getAllIdeaNotesFlow()
    suspend fun saveNote(note: IdeaNote) = ideaNoteDao.insertNote(note)
    suspend fun updateNote(note: IdeaNote) = ideaNoteDao.updateNote(note)
    suspend fun deleteNote(note: IdeaNote) = ideaNoteDao.deleteNote(note)
}
