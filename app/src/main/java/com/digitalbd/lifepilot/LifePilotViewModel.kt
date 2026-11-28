
package com.digitalbd.lifepilot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LifePilotViewModel(
    private val repository: LifePilotRepository
) : ViewModel() {

    // Dashboard
    val allTasks = repository.allTasks.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val taskCount = repository.taskCount.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val completedTaskCount = repository.completedTaskCount.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val allGoals = repository.allGoals.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val allPlannerItems = repository.allPlannerItems.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val allHabits = repository.allHabits.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val allJournalEntries = repository.allJournalEntries.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val allFocusSessions = repository.allFocusSessions.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val profile = repository.profile.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )


    // Tasks
    fun addTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.insertTask(task)
        }
    }

    fun updateTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.updateTask(task)
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
        }
    }


    // Goals
    fun addGoal(goal: GoalEntity) {
        viewModelScope.launch {
            repository.insertGoal(goal)
        }
    }

    fun updateGoal(goal: GoalEntity) {
        viewModelScope.launch {
            repository.updateGoal(goal)
        }
    }

    fun deleteGoal(goal: GoalEntity) {
        viewModelScope.launch {
            repository.deleteGoal(goal)
        }
    }


    // Planner
    fun addPlannerItem(item: PlannerEntity) {
        viewModelScope.launch {
            repository.insertPlannerItem(item)
        }
    }

    fun updatePlannerItem(item: PlannerEntity) {
        viewModelScope.launch {
            repository.updatePlannerItem(item)
        }
    }

    fun deletePlannerItem(item: PlannerEntity) {
        viewModelScope.launch {
            repository.deletePlannerItem(item)
        }
    }


    // Habits
    fun addHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repository.insertHabit(habit)
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repository.updateHabit(habit)
        }
    }

    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repository.deleteHabit(habit)
        }
    }

    fun addHabitLog(log: HabitLogEntity) {
        viewModelScope.launch {
            repository.insertHabitLog(log)
        }
    }

    fun observeHabitLogs(habitId: Int) =
        repository.observeHabitLogs(habitId)


    // Journal
    fun addJournalEntry(entry: JournalEntity) {
        viewModelScope.launch {
            repository.insertJournalEntry(entry)
        }
    }

    fun updateJournalEntry(entry: JournalEntity) {
        viewModelScope.launch {
            repository.updateJournalEntry(entry)
        }
    }

    fun deleteJournalEntry(entry: JournalEntity) {
        viewModelScope.launch {
            repository.deleteJournalEntry(entry)
        }
    }


    // Focus Sessions
    fun addFocusSession(session: FocusSessionEntity) {
        viewModelScope.launch {
            repository.insertFocusSession(session)
        }
    }


    // Profile
    fun saveProfile(profile: ProfileEntity) {
        viewModelScope.launch {
            repository.saveProfile(profile)
        }
    }
}


// ViewModel Factory
class LifePilotViewModelFactory(
    private val repository: LifePilotRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LifePilotViewModel::class.java)) {
            return LifePilotViewModel(repository) as T
        }

        throw IllegalArgumentException(
            "Unknown ViewModel class: ${modelClass.name}"
        )
    }
}
