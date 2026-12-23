package com.offline.sudoku;

import java.util.Random;

/** Creates new puzzles on the device. There is no puzzle list, so the supply never runs out. */
final class Generator {
    private final Random random;

    Generator(Random random) {
        this.random = random;
    }

    Game create(Level level) {
        while (true) {
            int[] solution = new int[81];
            fill(solution, new int[27], 0);
            int[] puzzle = dig(solution, level);
            if (puzzle != null) return new SudokuGame(level, puzzle, solution);
        }
    }

    /** Removes clues in random order while the puzzle stays solvable by logic at this level. */
    private int[] dig(int[] solution, Level level) {
        int[] puzzle = solution.clone();
        int clues = 81;
        for (int cell : shuffled(81)) {
            if (clues == level.targetClues) break;
            puzzle[cell] = 0;
            if (Solver.canSolve(puzzle, level.advanced)) clues--;
            else puzzle[cell] = solution[cell];
        }
        // A few clues of slack keeps generation fast without noticeably changing the level.
        if (clues > level.targetClues + 2) return null;
        // A hard puzzle must really need more than singles.
        if (level.advanced && Solver.canSolve(puzzle, false)) return null;
        return puzzle;
    }

    private boolean fill(int[] grid, int[] used, int filled) {
        if (filled == 81) return true;
        int best = -1, bestMask = 0, bestCount = 10;
        for (int i = 0; i < 81; i++) {
            if (grid[i] != 0) continue;
            int mask = Solver.ALL & ~(used[i / 9] | used[9 + i % 9] | used[18 + box(i)]);
            int count = Integer.bitCount(mask);
            if (count < bestCount) {
                best = i;
                bestMask = mask;
                bestCount = count;
            }
        }
        for (int d : shuffled(9)) {
            int bit = 1 << d;
            if ((bestMask & bit) == 0) continue;
            grid[best] = d + 1;
            toggle(used, best, bit);
            if (fill(grid, used, filled + 1)) return true;
            toggle(used, best, bit);
            grid[best] = 0;
        }
        return false;
    }

    private static void toggle(int[] used, int cell, int bit) {
        used[cell / 9] ^= bit;
        used[9 + cell % 9] ^= bit;
        used[18 + box(cell)] ^= bit;
    }

    private static int box(int cell) {
        return cell / 27 * 3 + cell % 9 / 3;
    }

    private int[] shuffled(int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            int j = random.nextInt(i + 1);
            a[i] = a[j];
            a[j] = i;
        }
        return a;
    }
}
