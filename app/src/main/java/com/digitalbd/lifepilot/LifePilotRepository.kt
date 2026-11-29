
package com.digitalbd.lifepilot

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.Flow

class LifePilotRepository(
    private val dao: LifePilotDao,
    private val appContext: Context? = null
) {
    private fun scheduleCloudBackupSoon() {
        val context = appContext ?: return
        val user = FirebaseAuth.getInstance().currentUser ?: return
        if (user.isEmailVerified) FirebaseCloudBackupScheduler.scheduleSoon(context, user.uid)
    }


    // Tasks
    val allTasks: Flow<List<TaskEntity>> = dao.observeTasks()
    val taskCount: Flow<Int> = dao.observeTaskCount()
    val completedTaskCount: Flow<Int> = dao.observeCompletedTaskCount()
    fun completedTasksBetween(fromTime: Long, toTime: Long): Flow<Int> = dao.observeCompletedTasksBetween(fromTime, toTime)
    fun completedHabitDaysBetween(fromTime: Long, toTime: Long): Flow<Int> = dao.observeCompletedHabitDaysBetween(fromTime, toTime)
    fun focusSecondsBetween(fromTime: Long, toTime: Long): Flow<Long> = dao.observeFocusSecondsBetween(fromTime, toTime)

    suspend fun insertTask(task: TaskEntity) =
        dao.insertTask(task).also { scheduleCloudBackupSoon() }

    suspend fun updateTask(task: TaskEntity) =
        dao.updateTask(task).also { scheduleCloudBackupSoon() }

    suspend fun deleteTask(task: TaskEntity) =
        dao.deleteTask(task).also { scheduleCloudBackupSoon() }


    // Goals
    val allGoals: Flow<List<GoalEntity>> = dao.observeGoals()

    suspend fun insertGoal(goal: GoalEntity) =
        dao.insertGoal(goal).also { scheduleCloudBackupSoon() }

    suspend fun updateGoal(goal: GoalEntity) =
        dao.updateGoal(goal).also { scheduleCloudBackupSoon() }

    suspend fun deleteGoal(goal: GoalEntity) {
        dao.deleteMilestonesForGoal(goal.id)
        dao.deleteGoal(goal)
        scheduleCloudBackupSoon()
    }


    // Planner
    val allPlannerItems: Flow<List<PlannerEntity>> =
        dao.observePlannerItems()

    suspend fun insertPlannerItem(item: PlannerEntity) =
        dao.insertPlannerItem(item).also { scheduleCloudBackupSoon() }

    suspend fun updatePlannerItem(item: PlannerEntity) =
        dao.updatePlannerItem(item).also { scheduleCloudBackupSoon() }

    suspend fun deletePlannerItem(item: PlannerEntity) =
        dao.deletePlannerItem(item).also { scheduleCloudBackupSoon() }

    suspend fun getPlannerItem(id: Int): PlannerEntity? = dao.getPlannerItem(id)


    // Habits
    val allHabits: Flow<List<HabitEntity>> =
        dao.observeHabits()

    suspend fun insertHabit(habit: HabitEntity) =
        dao.insertHabit(habit).also { scheduleCloudBackupSoon() }

    suspend fun updateHabit(habit: HabitEntity) =
        dao.updateHabit(habit).also { scheduleCloudBackupSoon() }

    suspend fun deleteHabit(habit: HabitEntity) {
        dao.deleteHabitLogsForHabit(habit.id)
        dao.deleteHabit(habit)
        scheduleCloudBackupSoon()
    }


    // Habit Logs
    suspend fun insertHabitLog(log: HabitLogEntity) =
        dao.insertHabitLog(log).also { scheduleCloudBackupSoon() }

    fun observeHabitLogs(habitId: Int): Flow<List<HabitLogEntity>> =
        dao.observeHabitLogs(habitId)

    suspend fun getHabitLogForDay(habitId: Int, dayStart: Long, dayEnd: Long): HabitLogEntity? =
        dao.getHabitLogForDay(habitId, dayStart, dayEnd)


    // Journal
    val allJournalEntries: Flow<List<JournalEntity>> =
        dao.observeJournalEntries()

    suspend fun insertJournalEntry(entry: JournalEntity) =
        dao.insertJournalEntry(entry).also { scheduleCloudBackupSoon() }

    suspend fun updateJournalEntry(entry: JournalEntity) =
        dao.updateJournalEntry(entry).also { scheduleCloudBackupSoon() }

    suspend fun deleteJournalEntry(entry: JournalEntity) =
        dao.deleteJournalEntry(entry).also { scheduleCloudBackupSoon() }


    // Focus Sessions
    val allFocusSessions: Flow<List<FocusSessionEntity>> =
        dao.observeFocusSessions()

    suspend fun insertFocusSession(session: FocusSessionEntity) =
        dao.insertFocusSession(session).also { scheduleCloudBackupSoon() }


    // Milestones
    suspend fun insertMilestone(item: MilestoneEntity) = dao.insertMilestone(item).also { scheduleCloudBackupSoon() }
    suspend fun updateMilestone(item: MilestoneEntity) = dao.updateMilestone(item).also { scheduleCloudBackupSoon() }
    suspend fun deleteMilestone(item: MilestoneEntity) = dao.deleteMilestone(item).also { scheduleCloudBackupSoon() }
    fun observeMilestones(goalId: Int): Flow<List<MilestoneEntity>> = dao.observeMilestones(goalId)

    // Routines
    val allRoutines: Flow<List<RoutineEntity>> = dao.observeRoutines()
    suspend fun insertRoutine(item: RoutineEntity) = dao.insertRoutine(item).also { scheduleCloudBackupSoon() }
    suspend fun getRoutine(id: Int): RoutineEntity? = dao.getRoutine(id)
    suspend fun updateRoutine(item: RoutineEntity) = dao.updateRoutine(item).also { scheduleCloudBackupSoon() }
    suspend fun deleteRoutine(item: RoutineEntity) {
        dao.deleteRoutineLogsForRoutine(item.id)
        dao.deleteRoutine(item)
        scheduleCloudBackupSoon()
    }
    suspend fun saveRoutineLog(item: RoutineLogEntity) = dao.saveRoutineLog(item).also { scheduleCloudBackupSoon() }
    fun observeRoutineLogs(routineId: Int): Flow<List<RoutineLogEntity>> = dao.observeRoutineLogs(routineId)
    suspend fun getRoutineLog(routineId: Int, localDate: String): RoutineLogEntity? = dao.getRoutineLog(routineId, localDate)
    fun observeRoutineCompletionCount(routineId: Int): Flow<Int> = dao.observeRoutineCompletionCount(routineId)
    suspend fun countRoutineCompletions(routineId: Int, fromDate: String, toDate: String): Int =
        dao.countRoutineCompletions(routineId, fromDate, toDate)

    // Reminders
    val allReminders: Flow<List<ReminderEntity>> = dao.observeReminders()
    suspend fun insertReminder(item: ReminderEntity) = dao.insertReminder(item).also { scheduleCloudBackupSoon() }
    suspend fun updateReminder(item: ReminderEntity) = dao.updateReminder(item).also { scheduleCloudBackupSoon() }
    suspend fun deleteReminder(item: ReminderEntity) = dao.deleteReminder(item).also { scheduleCloudBackupSoon() }
    suspend fun getReminder(id: Int): ReminderEntity? = dao.getReminder(id)

    // Daily reviews
    val allDailyReviews: Flow<List<DailyReviewEntity>> = dao.observeDailyReviews()
    suspend fun saveDailyReview(item: DailyReviewEntity) = dao.saveDailyReview(item).also { scheduleCloudBackupSoon() }
    suspend fun getDailyReview(localDate: String): DailyReviewEntity? = dao.getDailyReview(localDate)

    // App settings
    val appSettings: Flow<AppSettingsEntity?> = dao.observeAppSettings()
    suspend fun saveAppSettings(settings: AppSettingsEntity) = dao.saveAppSettings(settings).also { scheduleCloudBackupSoon() }

    suspend fun countPersonalRecords(): Int = dao.countPersonalRecords()

    // Profile
    val profile: Flow<ProfileEntity?> =
        dao.observeProfile()

    suspend fun saveProfile(profile: ProfileEntity) =
        dao.saveProfile(profile).also { scheduleCloudBackupSoon() }
}
