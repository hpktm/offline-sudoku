package com.offline.sudoku;

import java.util.Arrays;
import java.util.List;

/**
 * Solves arithmetic puzzles by forced deductions only, never guessing. As with {@link Solver}, a
 * puzzle this class finishes is guaranteed to have exactly one solution.
 */
final class CageSolver {
    private final int size;
    private final List<Cage> cages;
    private final int[] candidates;
    private final boolean[] placed;
    private int empty;
    private int lastPlaced = -1;

    // Working state while listing the ways to fill one cage.
    private Cage cage;
    private int[] digits;
    private int[] possible;
    /** Digits every way of filling the cage puts in each row (0..size-1) and column (size..). */
    private int[] required;

    CageSolver(int size, List<Cage> cages, int[] values) {
        this.size = size;
        this.cages = cages;
        candidates = new int[size * size];
        placed = new boolean[size * size];
        empty = size * size;
        Arrays.fill(candidates, (1 << size) - 1);
        for (int i = 0; i < values.length; i++) if (values[i] != 0) place(i, values[i]);
    }

    static boolean canSolve(int size, List<Cage> cages, boolean advanced) {
        CageSolver s = new CageSolver(size, cages, new int[size * size]);
        while (s.empty > 0) {
            if (!s.placeSingle() && !s.checkCages(false)
                    && !(advanced && (s.checkCages(true) || s.pairs()))) return false;
        }
        return true;
    }

    /** The cell a player could logically fill next, or -1 if none can be deduced. */
    static int nextCell(int size, List<Cage> cages, int[] values) {
        CageSolver s = new CageSolver(size, cages, values);
        while (s.empty > 0) {
            if (s.placeSingle()) return s.lastPlaced;
            if (!s.checkCages(false) && !s.checkCages(true) && !s.pairs()) return -1;
        }
        return -1;
    }

    /** Cell k of a line; lines are the rows, then the columns. */
    private int cell(int line, int k) {
        return line < size ? line * size + k : k * size + line - size;
    }

    private void place(int cell, int digit) {
        int bit = 1 << (digit - 1);
        for (int k = 0; k < size; k++) {
            candidates[cell(cell / size, k)] &= ~bit;
            candidates[cell(size + cell % size, k)] &= ~bit;
        }
        candidates[cell] = bit;
        placed[cell] = true;
        empty--;
        lastPlaced = cell;
    }

    private boolean placeSingle() {
        for (int i = 0; i < candidates.length; i++) {
            if (!placed[i] && Integer.bitCount(candidates[i]) == 1) {
                place(i, Integer.numberOfTrailingZeros(candidates[i]) + 1);
                return true;
            }
        }
        for (int line = 0; line < 2 * size; line++) {
            for (int d = 0; d < size; d++) {
                int spots = spots(line, d);
                if (Integer.bitCount(spots) != 1) continue;
                int cell = cell(line, Integer.numberOfTrailingZeros(spots));
                if (placed[cell]) continue;
                place(cell, d + 1);
                return true;
            }
        }
        return false;
    }

    private int spots(int line, int digit) {
        int mask = 0;
        for (int k = 0; k < size; k++) if ((candidates[cell(line, k)] >> digit & 1) != 0) mask |= 1 << k;
        return mask;
    }

    /**
     * Drops digits that cannot take part in any way of making a cage's target. With outside set, it
     * instead drops digits a cage is certain to use in a line from the rest of that line.
     */
    private boolean checkCages(boolean outside) {
        for (Cage c : cages) {
            cage = c;
            digits = new int[c.cells.length];
            possible = new int[c.cells.length];
            required = new int[2 * size];
            Arrays.fill(required, -1);
            list(0);
            boolean changed = false;
            if (!outside) {
                for (int i = 0; i < c.cells.length; i++) changed |= keep(c.cells[i], possible[i]);
            } else {
                for (int line = 0; line < 2 * size; line++) {
                    if (required[line] <= 0) continue;
                    for (int k = 0; k < size; k++) {
                        int cell = cell(line, k);
                        if (!inCage(c, cell)) changed |= keep(cell, ~required[line]);
                    }
                }
            }
            if (changed) return true;
        }
        return false;
    }

    private static boolean inCage(Cage c, int cell) {
        for (int i : c.cells) if (i == cell) return true;
        return false;
    }

    private void list(int n) {
        if (n == digits.length) {
            if (!cage.accepts(digits)) return;
            int[] used = new int[2 * size];
            for (int i = 0; i < n; i++) {
                int bit = 1 << (digits[i] - 1);
                possible[i] |= bit;
                used[cage.cells[i] / size] |= bit;
                used[size + cage.cells[i] % size] |= bit;
            }
            for (int i = 0; i < used.length; i++) required[i] &= used[i];
            return;
        }
        int cell = cage.cells[n];
        next:
        for (int d = 1; d <= size; d++) {
            if ((candidates[cell] >> (d - 1) & 1) == 0) continue;
            for (int i = 0; i < n; i++) {
                int other = cage.cells[i];
                if (digits[i] == d && (other / size == cell / size || other % size == cell % size)) continue next;
            }
            digits[n] = d;
            list(n + 1);
        }
    }

    /** Naked and hidden pairs within a row or column. */
    private boolean pairs() {
        for (int line = 0; line < 2 * size; line++) {
            for (int a = 0; a < size - 1; a++) {
                for (int b = a + 1; b < size; b++) {
                    boolean changed = false;
                    int mask = candidates[cell(line, a)];
                    if (Integer.bitCount(mask) == 2 && mask == candidates[cell(line, b)]) {
                        for (int k = 0; k < size; k++) {
                            if (k != a && k != b) changed |= keep(cell(line, k), ~mask);
                        }
                    }
                    int spots = spots(line, a);
                    if (Integer.bitCount(spots) == 2 && spots == spots(line, b)) {
                        for (int k = 0; k < size; k++) {
                            if ((spots >> k & 1) != 0) changed |= keep(cell(line, k), 1 << a | 1 << b);
                        }
                    }
                    if (changed) return true;
                }
            }
        }
        return false;
    }

    private boolean keep(int cell, int mask) {
        int before = candidates[cell];
        candidates[cell] &= mask;
        return candidates[cell] != before;
    }
}
