package com.offline.sudoku;

/**
 * Solves the way a person does, never guessing. Every step is a forced deduction, so a puzzle this
 * class finishes is guaranteed to have exactly one solution.
 */
final class Solver {
    static final int ALL = 0x1FF;
    /** 9 rows, 9 columns, 9 boxes. */
    static final int[][] UNITS = new int[27][9];
    static final int[][] PEERS = new int[81][20];
    private static final boolean[][] IN_UNIT = new boolean[27][81];

    static {
        for (int i = 0; i < 9; i++) {
            for (int j = 0; j < 9; j++) {
                UNITS[i][j] = i * 9 + j;
                UNITS[9 + i][j] = j * 9 + i;
                UNITS[18 + i][j] = (i / 3 * 3 + j / 3) * 9 + i % 3 * 3 + j % 3;
            }
        }
        for (int u = 0; u < 27; u++) for (int cell : UNITS[u]) IN_UNIT[u][cell] = true;
        for (int a = 0; a < 81; a++) {
            int n = 0;
            for (int b = 0; b < 81; b++) if (a != b && arePeers(a, b)) PEERS[a][n++] = b;
        }
    }

    private final int[] values = new int[81];
    private final int[] candidates = new int[81];
    private int empty = 81;
    private int lastPlaced = -1;

    Solver(int[] puzzle) {
        java.util.Arrays.fill(candidates, ALL);
        for (int i = 0; i < 81; i++) if (puzzle[i] != 0) place(i, puzzle[i]);
        lastPlaced = -1;
    }

    static boolean arePeers(int a, int b) {
        return a / 9 == b / 9 || a % 9 == b % 9
                || (a / 27 == b / 27 && a % 9 / 3 == b % 9 / 3);
    }

    static boolean canSolve(int[] puzzle, boolean advanced) {
        Solver s = new Solver(puzzle);
        while (s.empty > 0) {
            if (!s.placeSingle() && !(advanced && s.eliminate())) return false;
        }
        return true;
    }

    /** The cell a player could logically fill next, or -1 if none can be deduced. */
    static int nextCell(int[] board) {
        Solver s = new Solver(board);
        while (s.empty > 0) {
            if (s.placeSingle()) return s.lastPlaced;
            if (!s.eliminate()) return -1;
        }
        return -1;
    }

    private void place(int cell, int digit) {
        values[cell] = digit;
        candidates[cell] = 0;
        empty--;
        lastPlaced = cell;
        for (int p : PEERS[cell]) candidates[p] &= ~(1 << (digit - 1));
    }

    private boolean placeSingle() {
        // Hidden singles: a digit with only one possible place in a unit. Boxes are easiest to see.
        for (int u = 26; u >= 0; u--) {
            for (int d = 0; d < 9; d++) {
                int spots = spots(u, d);
                if (Integer.bitCount(spots) == 1) {
                    place(UNITS[u][Integer.numberOfTrailingZeros(spots)], d + 1);
                    return true;
                }
            }
        }
        // Naked singles: a cell with only one possible digit.
        for (int i = 0; i < 81; i++) {
            if (Integer.bitCount(candidates[i]) == 1) {
                place(i, Integer.numberOfTrailingZeros(candidates[i]) + 1);
                return true;
            }
        }
        return false;
    }

    /** Positions (bits 0-8) within the unit that can still hold the digit. */
    private int spots(int unit, int digit) {
        int mask = 0;
        for (int k = 0; k < 9; k++) if ((candidates[UNITS[unit][k]] >> digit & 1) != 0) mask |= 1 << k;
        return mask;
    }

    /** Rules out candidates using locked candidates, naked pairs and hidden pairs. */
    private boolean eliminate() {
        for (int u = 0; u < 27; u++) {
            int[] unit = UNITS[u];
            int[] spots = new int[9];
            for (int d = 0; d < 9; d++) spots[d] = spots(u, d);

            for (int d = 0; d < 9; d++) {
                if (spots[d] == 0) continue;
                for (int other = 0; other < 27; other++) {
                    if (other == u || !allInside(unit, spots[d], other)) continue;
                    boolean changed = false;
                    for (int cell : UNITS[other]) if (!IN_UNIT[u][cell]) changed |= keep(cell, ~(1 << d));
                    if (changed) return true;
                }
            }
            for (int a = 0; a < 8; a++) {
                for (int b = a + 1; b < 9; b++) {
                    int mask = candidates[unit[a]];
                    boolean changed = false;
                    if (Integer.bitCount(mask) == 2 && mask == candidates[unit[b]]) {
                        for (int k = 0; k < 9; k++) if (k != a && k != b) changed |= keep(unit[k], ~mask);
                    }
                    if (Integer.bitCount(spots[a]) == 2 && spots[a] == spots[b]) {
                        for (int k = 0; k < 9; k++) {
                            if ((spots[a] >> k & 1) != 0) changed |= keep(unit[k], 1 << a | 1 << b);
                        }
                    }
                    if (changed) return true;
                }
            }
        }
        return false;
    }

    private static boolean allInside(int[] unit, int spots, int other) {
        for (int k = 0; k < 9; k++) if ((spots >> k & 1) != 0 && !IN_UNIT[other][unit[k]]) return false;
        return true;
    }

    private boolean keep(int cell, int mask) {
        int before = candidates[cell];
        candidates[cell] &= mask;
        return candidates[cell] != before;
    }
}
