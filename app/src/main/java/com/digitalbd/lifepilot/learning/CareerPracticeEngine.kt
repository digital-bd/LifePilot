package com.digitalbd.lifepilot.learning

/** Pure scoring logic shared by the practice UI and tests. */
object CareerPracticeEngine {
    fun score(questions: List<CareerQuestion>, attempts: List<QuestionAttempt>): PracticeResult {
        require(questions.all(CareerQuestion::isWellFormed)) { "Practice set contains an invalid question." }
        require(questions.map(CareerQuestion::id).distinct().size == questions.size) { "Duplicate question IDs." }
        require(attempts.map(QuestionAttempt::questionId).distinct().size == attempts.size) { "Duplicate answers." }
        val questionById = questions.associateBy(CareerQuestion::id)
        require(attempts.all { it.questionId in questionById }) { "Answer refers to an unknown question." }
        require(attempts.all { a -> a.selectedOptionIndex == null || a.selectedOptionIndex in questionById.getValue(a.questionId).options.indices }) {
            "Answer contains an invalid option index."
        }
        val answerById = attempts.associateBy(QuestionAttempt::questionId)
        val correct = questions.count { q -> answerById[q.id]?.selectedOptionIndex == q.correctOptionIndex }
        val answered = attempts.count { it.selectedOptionIndex != null }
        return PracticeResult(questions.size, answered, correct, answered - correct, questions.size - answered)
    }
}
