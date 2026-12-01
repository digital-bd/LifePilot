package com.digitalbd.lifepilot

import android.content.Context
import com.digitalbd.lifepilot.learning.*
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

    val allTasks: Flow<List<TaskEntity>> = dao.observeTasks()
    val taskCount: Flow<Int> = dao.observeTaskCount()
    val completedTaskCount: Flow<Int> = dao.observeCompletedTaskCount()
    fun completedTasksBetween(fromTime: Long, toTime: Long) = dao.observeCompletedTasksBetween(fromTime, toTime)
    fun completedHabitDaysBetween(fromTime: Long, toTime: Long) = dao.observeCompletedHabitDaysBetween(fromTime, toTime)
    fun focusSecondsBetween(fromTime: Long, toTime: Long) = dao.observeFocusSecondsBetween(fromTime, toTime)
    suspend fun insertTask(item: TaskEntity) = dao.insertTask(item).also { scheduleCloudBackupSoon() }
    suspend fun updateTask(item: TaskEntity) = dao.updateTask(item).also { scheduleCloudBackupSoon() }
    suspend fun deleteTask(item: TaskEntity) = dao.deleteTask(item).also { scheduleCloudBackupSoon() }

    val allGoals = dao.observeGoals()
    suspend fun insertGoal(item: GoalEntity) = dao.insertGoal(item).also { scheduleCloudBackupSoon() }
    suspend fun updateGoal(item: GoalEntity) = dao.updateGoal(item).also { scheduleCloudBackupSoon() }
    suspend fun deleteGoal(item: GoalEntity) { dao.deleteMilestonesForGoal(item.id); dao.deleteGoal(item); scheduleCloudBackupSoon() }

    val allPlannerItems = dao.observePlannerItems()
    suspend fun insertPlannerItem(item: PlannerEntity) = dao.insertPlannerItem(item).also { scheduleCloudBackupSoon() }
    suspend fun updatePlannerItem(item: PlannerEntity) = dao.updatePlannerItem(item).also { scheduleCloudBackupSoon() }
    suspend fun deletePlannerItem(item: PlannerEntity) = dao.deletePlannerItem(item).also { scheduleCloudBackupSoon() }
    suspend fun getPlannerItem(id: Int) = dao.getPlannerItem(id)

    val allHabits = dao.observeHabits()
    suspend fun insertHabit(item: HabitEntity) = dao.insertHabit(item).also { scheduleCloudBackupSoon() }
    suspend fun updateHabit(item: HabitEntity) = dao.updateHabit(item).also { scheduleCloudBackupSoon() }
    suspend fun deleteHabit(item: HabitEntity) { dao.deleteHabitLogsForHabit(item.id); dao.deleteHabit(item); scheduleCloudBackupSoon() }
    suspend fun insertHabitLog(item: HabitLogEntity) = dao.insertHabitLog(item).also { scheduleCloudBackupSoon() }
    fun observeHabitLogs(id: Int) = dao.observeHabitLogs(id)
    suspend fun getHabitLogForDay(id: Int, start: Long, end: Long) = dao.getHabitLogForDay(id, start, end)

    val allJournalEntries = dao.observeJournalEntries()
    suspend fun insertJournalEntry(item: JournalEntity) = dao.insertJournalEntry(item).also { scheduleCloudBackupSoon() }
    suspend fun updateJournalEntry(item: JournalEntity) = dao.updateJournalEntry(item).also { scheduleCloudBackupSoon() }
    suspend fun deleteJournalEntry(item: JournalEntity) = dao.deleteJournalEntry(item).also { scheduleCloudBackupSoon() }

    val allFocusSessions = dao.observeFocusSessions()
    suspend fun insertFocusSession(item: FocusSessionEntity) = dao.insertFocusSession(item).also { scheduleCloudBackupSoon() }

    suspend fun insertMilestone(item: MilestoneEntity) = dao.insertMilestone(item).also { scheduleCloudBackupSoon() }
    suspend fun updateMilestone(item: MilestoneEntity) = dao.updateMilestone(item).also { scheduleCloudBackupSoon() }
    suspend fun deleteMilestone(item: MilestoneEntity) = dao.deleteMilestone(item).also { scheduleCloudBackupSoon() }
    fun observeMilestones(goalId: Int) = dao.observeMilestones(goalId)

    val allRoutines = dao.observeRoutines()
    suspend fun insertRoutine(item: RoutineEntity) = dao.insertRoutine(item).also { scheduleCloudBackupSoon() }
    suspend fun getRoutine(id: Int) = dao.getRoutine(id)
    suspend fun updateRoutine(item: RoutineEntity) = dao.updateRoutine(item).also { scheduleCloudBackupSoon() }
    suspend fun deleteRoutine(item: RoutineEntity) { dao.deleteRoutineLogsForRoutine(item.id); dao.deleteRoutine(item); scheduleCloudBackupSoon() }
    suspend fun saveRoutineLog(item: RoutineLogEntity) = dao.saveRoutineLog(item).also { scheduleCloudBackupSoon() }
    fun observeRoutineLogs(id: Int) = dao.observeRoutineLogs(id)
    suspend fun getRoutineLog(id: Int, date: String) = dao.getRoutineLog(id, date)
    fun observeRoutineCompletionCount(id: Int) = dao.observeRoutineCompletionCount(id)
    suspend fun countRoutineCompletions(id: Int, from: String, to: String) = dao.countRoutineCompletions(id, from, to)

    val allReminders = dao.observeReminders()
    suspend fun insertReminder(item: ReminderEntity) = dao.insertReminder(item).also { scheduleCloudBackupSoon() }
    suspend fun updateReminder(item: ReminderEntity) = dao.updateReminder(item).also { scheduleCloudBackupSoon() }
    suspend fun deleteReminder(item: ReminderEntity) = dao.deleteReminder(item).also { scheduleCloudBackupSoon() }
    suspend fun getReminder(id: Int) = dao.getReminder(id)

    val allDailyReviews = dao.observeDailyReviews()
    suspend fun saveDailyReview(item: DailyReviewEntity) = dao.saveDailyReview(item).also { scheduleCloudBackupSoon() }
    suspend fun getDailyReview(date: String) = dao.getDailyReview(date)
    val appSettings = dao.observeAppSettings()
    suspend fun saveAppSettings(item: AppSettingsEntity) = dao.saveAppSettings(item).also { scheduleCloudBackupSoon() }
    suspend fun countPersonalRecords() = dao.countPersonalRecords()

    val profile = dao.observeProfile()
    suspend fun saveProfile(item: ProfileEntity) = dao.saveProfile(item).also { scheduleCloudBackupSoon() }

    // Offline-first learning progress. Only compact personal progress is synced; catalogue content remains remote.
    val lessonProgress = dao.observeLessonProgress()
    suspend fun saveLessonProgress(item: LessonProgressEntity) = dao.saveLessonProgress(item).also { scheduleCloudBackupSoon() }
    suspend fun getLessonProgress(lessonId: String) = dao.getLessonProgress(lessonId)
    val studyBookmarks = dao.observeStudyBookmarks()
    suspend fun saveStudyBookmark(item: StudyBookmarkEntity) = dao.saveStudyBookmark(item).also { scheduleCloudBackupSoon() }
    suspend fun deleteStudyBookmark(contentId: String) = dao.deleteStudyBookmark(contentId).also { scheduleCloudBackupSoon() }
    val studyNotes = dao.observeStudyNotes()
    fun observeNotesForContent(contentId: String) = dao.observeNotesForContent(contentId)
    suspend fun saveStudyNote(item: StudyNoteEntity) = dao.saveStudyNote(item).also { scheduleCloudBackupSoon() }
    suspend fun updateStudyNote(item: StudyNoteEntity) = dao.updateStudyNote(item).also { scheduleCloudBackupSoon() }
    suspend fun deleteStudyNote(item: StudyNoteEntity) = dao.deleteStudyNote(item).also { scheduleCloudBackupSoon() }
    val questionAttempts = dao.observeQuestionAttempts()
    suspend fun saveQuestionAttempt(item: QuestionAttemptEntity) = dao.saveQuestionAttempt(item).also { scheduleCloudBackupSoon() }
    fun observeAttemptsForQuestion(questionId: String) = dao.observeAttemptsForQuestion(questionId)
}
