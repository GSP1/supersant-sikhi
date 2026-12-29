package com.supersantsikhi.app.game

/**
 * [cloth] is the level's fabric colour, [deep] its shadow, [skip] the thread that would vanish into it.
 * [seconds] is 0 for no clock. [chances] is how many wrong answers are forgiven in a solo game.
 */
enum class Level(
    val title: String, val blurb: String, val cloth: Long, val deep: Long, val skip: Int,
    val seconds: Int, val chances: Int,
) {
    BEGINNER("Beginner", "First steps. No clock, three second chances", 0xFF1C7A4B, 0xFF115536, 3, 0, 3),
    EASY("Easy", "Gurus, Gurdwaras and stories. Two second chances", 0xFF0E6E86, 0xFF084B5D, 5, 60, 2),
    MEDIUM("Medium", "For Punjabi school stars. One second chance", 0xFFB01E5B, 0xFF7C1040, 2, 45, 1),
    HARD("Hard", "Deep into history and Gurbani", 0xFF8E2A1C, 0xFF611A10, 4, 40, 0),
    EXPERT("Expert", "Can you out-quiz the Granthi?", 0xFF24296B, 0xFF161A48, -1, 35, 0),
    CLIMB("The Big Climb", "Starts at Beginner, ends at Expert", 0xFFB2450A, 0xFF7E2E03, 4, 45, 1);

    /** The question level for place [index] of fifteen. */
    fun at(index: Int): Int = if (this == CLIMB) (index / 3).coerceIn(0, 4) else ordinal

    companion object {
        /** The levels a team can choose; the climb is a solo game. */
        val single = entries.filter { it != CLIMB }
    }
}
