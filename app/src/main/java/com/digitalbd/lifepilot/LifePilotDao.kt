package com.digitalbd.lifepilot

import androidx.room.*
import com.digitalbd.lifepilot.learning.*
import kotlinx.coroutines.flow.Flow

@Dao
interface LifePilotDao {
    @Insert suspend fun insertTask(task: TaskEntity): Long
    @Update suspend fun updateTask(task: TaskEntity)
    @Delete suspend fun deleteTask(task: TaskEntity)
    @Query("SELECT * FROM tasks ORDER BY createdAt DESC") fun observeTasks(): Flow<List<TaskEntity>>
    @Query("SELECT COUNT(*) FROM tasks") fun observeTaskCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 1") fun observeCompletedTaskCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 1 AND completedAt >= :fromTime AND completedAt < :toTime") fun observeCompletedTasksBetween(fromTime: Long, toTime: Long): Flow<Int>
    @Query("SELECT COUNT(*) FROM habit_logs WHERE isCompleted = 1 AND date >= :fromTime AND date < :toTime") fun observeCompletedHabitDaysBetween(fromTime: Long, toTime: Long): Flow<Int>
    @Query("SELECT COALESCE(SUM(actualDurationSeconds), 0) FROM focus_sessions WHERE isCompleted = 1 AND completedAt >= :fromTime AND completedAt < :toTime") fun observeFocusSecondsBetween(fromTime: Long, toTime: Long): Flow<Long>

    @Insert suspend fun insertGoal(goal: GoalEntity): Long
    @Update suspend fun updateGoal(goal: GoalEntity)
    @Delete suspend fun deleteGoal(goal: GoalEntity)
    @Query("DELETE FROM milestones WHERE goalId = :goalId") suspend fun deleteMilestonesForGoal(goalId: Int)
    @Query("SELECT * FROM goals ORDER BY createdAt DESC") fun observeGoals(): Flow<List<GoalEntity>>

    @Insert suspend fun insertPlannerItem(item: PlannerEntity): Long
    @Update suspend fun updatePlannerItem(item: PlannerEntity)
    @Delete suspend fun deletePlannerItem(item: PlannerEntity)
    @Query("SELECT * FROM planner_items ORDER BY startAt ASC") fun observePlannerItems(): Flow<List<PlannerEntity>>
    @Query("SELECT * FROM planner_items WHERE id = :id LIMIT 1") suspend fun getPlannerItem(id: Int): PlannerEntity?

    @Insert suspend fun insertHabit(habit: HabitEntity): Long
    @Update suspend fun updateHabit(habit: HabitEntity)
    @Delete suspend fun deleteHabit(habit: HabitEntity)
    @Query("DELETE FROM habit_logs WHERE habitId = :habitId") suspend fun deleteHabitLogsForHabit(habitId: Int)
    @Query("SELECT * FROM habits ORDER BY createdAt DESC") fun observeHabits(): Flow<List<HabitEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertHabitLog(log: HabitLogEntity): Long
    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId ORDER BY date DESC") fun observeHabitLogs(habitId: Int): Flow<List<HabitLogEntity>>
    @Query("SELECT * FROM habit_logs WHERE date >= :dayStart AND date < :dayEnd ORDER BY updatedAt DESC") fun observeHabitLogsForDay(dayStart: Long, dayEnd: Long): Flow<List<HabitLogEntity>>
    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND date >= :dayStart AND date < :dayEnd LIMIT 1") suspend fun getHabitLogForDay(habitId: Int, dayStart: Long, dayEnd: Long): HabitLogEntity?

    @Insert suspend fun insertJournalEntry(entry: JournalEntity): Long
    @Update suspend fun updateJournalEntry(entry: JournalEntity)
    @Delete suspend fun deleteJournalEntry(entry: JournalEntity)
    @Query("SELECT * FROM journal_entries ORDER BY entryDate DESC") fun observeJournalEntries(): Flow<List<JournalEntity>>
    @Insert suspend fun insertFocusSession(session: FocusSessionEntity): Long
    @Query("SELECT * FROM focus_sessions ORDER BY startedAt DESC") fun observeFocusSessions(): Flow<List<FocusSessionEntity>>

    @Insert suspend fun insertMilestone(item: MilestoneEntity): Long
    @Update suspend fun updateMilestone(item: MilestoneEntity)
    @Delete suspend fun deleteMilestone(item: MilestoneEntity)
    @Query("SELECT * FROM milestones WHERE goalId = :goalId ORDER BY sortOrder ASC, id ASC") fun observeMilestones(goalId: Int): Flow<List<MilestoneEntity>>

    @Insert suspend fun insertRoutine(item: RoutineEntity): Long
    @Update suspend fun updateRoutine(item: RoutineEntity)
    @Delete suspend fun deleteRoutine(item: RoutineEntity)
    @Query("DELETE FROM routine_logs WHERE routineId = :routineId") suspend fun deleteRoutineLogsForRoutine(routineId: Int)
    @Query("SELECT * FROM routines ORDER BY isActive DESC, createdAt DESC") fun observeRoutines(): Flow<List<RoutineEntity>>
    @Query("SELECT * FROM routines WHERE id = :id LIMIT 1") suspend fun getRoutine(id: Int): RoutineEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveRoutineLog(log: RoutineLogEntity): Long
    @Query("SELECT * FROM routine_logs WHERE routineId = :routineId ORDER BY localDate DESC") fun observeRoutineLogs(routineId: Int): Flow<List<RoutineLogEntity>>
    @Query("SELECT * FROM routine_logs WHERE routineId = :routineId AND localDate = :localDate LIMIT 1") suspend fun getRoutineLog(routineId: Int, localDate: String): RoutineLogEntity?
    @Query("SELECT COUNT(*) FROM routine_logs WHERE routineId = :routineId") fun observeRoutineCompletionCount(routineId: Int): Flow<Int>
    @Query("SELECT COUNT(*) FROM routine_logs WHERE routineId = :routineId AND localDate >= :fromDate AND localDate <= :toDate") suspend fun countRoutineCompletions(routineId: Int, fromDate: String, toDate: String): Int

    @Insert suspend fun insertReminder(item: ReminderEntity): Long
    @Update suspend fun updateReminder(item: ReminderEntity)
    @Delete suspend fun deleteReminder(item: ReminderEntity)
    @Query("SELECT * FROM reminders ORDER BY triggerAt ASC") fun observeReminders(): Flow<List<ReminderEntity>>
    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1") suspend fun getReminder(id: Int): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveDailyReview(item: DailyReviewEntity): Long
    @Query("SELECT * FROM daily_reviews ORDER BY localDate DESC") fun observeDailyReviews(): Flow<List<DailyReviewEntity>>
    @Query("SELECT * FROM daily_reviews WHERE localDate = :localDate LIMIT 1") suspend fun getDailyReview(localDate: String): DailyReviewEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveAppSettings(settings: AppSettingsEntity)
    @Query("SELECT * FROM app_settings WHERE id = 1") fun observeAppSettings(): Flow<AppSettingsEntity?>

    @Query("""SELECT (SELECT COUNT(*) FROM tasks) + (SELECT COUNT(*) FROM goals) + (SELECT COUNT(*) FROM planner_items) + (SELECT COUNT(*) FROM habits) + (SELECT COUNT(*) FROM habit_logs) + (SELECT COUNT(*) FROM journal_entries) + (SELECT COUNT(*) FROM focus_sessions) + (SELECT COUNT(*) FROM milestones) + (SELECT COUNT(*) FROM routines) + (SELECT COUNT(*) FROM routine_logs) + (SELECT COUNT(*) FROM reminders) + (SELECT COUNT(*) FROM daily_reviews) + (SELECT COUNT(*) FROM lesson_progress) + (SELECT COUNT(*) FROM study_bookmarks) + (SELECT COUNT(*) FROM study_notes) + (SELECT COUNT(*) FROM question_attempts)""")
    suspend fun countPersonalRecords(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveProfile(profile: ProfileEntity)
    @Query("SELECT * FROM user_profile WHERE id = 1") fun observeProfile(): Flow<ProfileEntity?>

    // Offline-first learning progress: only user progress is local, never the remote content catalogue.
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveLessonProgress(item: LessonProgressEntity)
    @Query("SELECT * FROM lesson_progress ORDER BY updatedAt DESC") fun observeLessonProgress(): Flow<List<LessonProgressEntity>>
    @Query("SELECT * FROM lesson_progress WHERE lessonId = :lessonId LIMIT 1") suspend fun getLessonProgress(lessonId: String): LessonProgressEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveStudyBookmark(item: StudyBookmarkEntity)
    @Query("SELECT * FROM study_bookmarks ORDER BY createdAt DESC") fun observeStudyBookmarks(): Flow<List<StudyBookmarkEntity>>
    @Query("DELETE FROM study_bookmarks WHERE contentId = :contentId") suspend fun deleteStudyBookmark(contentId: String)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveStudyNote(item: StudyNoteEntity): Long
    @Update suspend fun updateStudyNote(item: StudyNoteEntity)
    @Delete suspend fun deleteStudyNote(item: StudyNoteEntity)
    @Query("SELECT * FROM study_notes ORDER BY updatedAt DESC") fun observeStudyNotes(): Flow<List<StudyNoteEntity>>
    @Query("SELECT * FROM study_notes WHERE contentId = :contentId ORDER BY updatedAt DESC") fun observeNotesForContent(contentId: String): Flow<List<StudyNoteEntity>>
    @Insert suspend fun saveQuestionAttempt(item: QuestionAttemptEntity): Long
    @Query("SELECT * FROM question_attempts ORDER BY attemptedAt DESC") fun observeQuestionAttempts(): Flow<List<QuestionAttemptEntity>>
    @Query("SELECT * FROM question_attempts WHERE questionId = :questionId ORDER BY attemptedAt DESC") fun observeAttemptsForQuestion(questionId: String): Flow<List<QuestionAttemptEntity>>
}
