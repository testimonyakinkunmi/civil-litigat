package com.example.data

import java.util.Random

object QuestionShuffler {

    /**
     * Shuffles the answer options of a [VerbatimQuiz] and remaps [VerbatimQuiz.correctIndex]
     * to point to the exact same correct answer text in its new position.
     * Eliminates the Option B bias across the bundled question bank.
     */
    fun shuffleOptions(quiz: VerbatimQuiz, random: Random = Random()): VerbatimQuiz {
        if (quiz.options.size < 2 || quiz.correctIndex !in quiz.options.indices) {
            return quiz
        }
        val indexed = quiz.options.mapIndexed { idx, text -> idx to text }.toMutableList()
        // Fisher-Yates shuffle using the provided Random (supports deterministic seeding)
        for (i in indexed.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = indexed[i]
            indexed[i] = indexed[j]
            indexed[j] = tmp
        }
        val newOptions = indexed.map { it.second }
        val newCorrectIndex = indexed.indexOfFirst { it.first == quiz.correctIndex }
        return quiz.copy(
            options = newOptions,
            correctIndex = if (newCorrectIndex >= 0) newCorrectIndex else quiz.correctIndex
        )
    }

    fun shuffleAllOptions(quizzes: List<VerbatimQuiz>, random: Random = Random()): List<VerbatimQuiz> {
        return quizzes.map { shuffleOptions(it, random) }
    }

    /**
     * Deterministically selects [count] questions from [topics] matching [course] (or "all" / "mixed")
     * and shuffles both question order and option order using [seed].
     * Guarantees byte-for-byte identical rounds across devices without any server.
     */
    fun buildSeededMatchQuestions(
        topics: List<TopicBundle>,
        course: String,
        count: Int,
        seed: Long
    ): List<VerbatimQuiz> {
        val pool = if (course.equals("all", ignoreCase = true) || course.equals("mixed", ignoreCase = true)) {
            topics.flatMap { it.quizzes }
        } else {
            topics
                .filter { it.category.equals(course, ignoreCase = true) }
                .flatMap { it.quizzes }
        }
        if (pool.isEmpty()) return emptyList()

        val rng = Random(seed)
        val mutablePool = pool.toMutableList()
        for (i in mutablePool.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = mutablePool[i]
            mutablePool[i] = mutablePool[j]
            mutablePool[j] = tmp
        }
        return mutablePool
            .take(minOf(count, mutablePool.size))
            .map { shuffleOptions(it, rng) }
    }
}
