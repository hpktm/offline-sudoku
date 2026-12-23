package com.offline.sudoku;

/** The three difficulty levels. Difficulty is about the reasoning needed, not only the clue count. */
public enum Level {
    /** Many clues; every step is a single. */
    EASY(40, false),
    /** Few clues; every step is still a single, but they are harder to spot. */
    MEDIUM(30, false),
    /** Fewest clues; singles alone get stuck, so pairs or locked candidates are needed. */
    HARD(25, true);

    final int targetClues;
    final boolean advanced;

    Level(int targetClues, boolean advanced) {
        this.targetClues = targetClues;
        this.advanced = advanced;
    }
}
