package com.offline.sudoku;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Creates new arithmetic puzzles on the device: 4x4 for easy, 5x5 for medium, 6x6 for hard. */
final class CageGenerator {
    private final Random random;

    CageGenerator(Random random) {
        this.random = random;
    }

    static int size(Level level) {
        return 4 + level.ordinal();
    }

    CageGame create(Level level) {
        int size = size(level);
        while (true) {
            int[] solution = new int[size * size];
            fill(solution, size, 0);
            List<Cage> cages = cages(solution, size, level);
            if (cages == null || !CageSolver.canSolve(size, cages, level.advanced)) continue;
            // A hard puzzle must really need the harder deductions.
            if (level.advanced && CageSolver.canSolve(size, cages, false)) continue;
            return new CageGame(level, new int[size * size], solution, cages);
        }
    }

    private boolean fill(int[] grid, int size, int cell) {
        if (cell == grid.length) return true;
        next:
        for (int d : shuffled(size)) {
            for (int i = 0; i < cell; i++) {
                if (grid[i] == d + 1 && (i / size == cell / size || i % size == cell % size)) continue next;
            }
            grid[cell] = d + 1;
            if (fill(grid, size, cell + 1)) return true;
        }
        grid[cell] = 0;
        return false;
    }

    /** Splits the grid into random cages, or returns null if the mix is not interesting enough. */
    private List<Cage> cages(int[] solution, int size, Level level) {
        List<Cage> cages = new ArrayList<>();
        boolean[] used = new boolean[solution.length];
        int singles = 0;
        String ops = "";
        for (int start : shuffled(solution.length)) {
            if (used[start]) continue;
            int want = 2 + random.nextInt(level == Level.EASY ? 2 : 3);
            List<Integer> cells = new ArrayList<>();
            cells.add(start);
            used[start] = true;
            while (cells.size() < want) {
                List<Integer> edge = new ArrayList<>();
                for (int c : cells) {
                    if (c % size > 0 && !used[c - 1]) edge.add(c - 1);
                    if (c % size < size - 1 && !used[c + 1]) edge.add(c + 1);
                    if (c >= size && !used[c - size]) edge.add(c - size);
                    if (c + size < used.length && !used[c + size]) edge.add(c + size);
                }
                if (edge.isEmpty()) break;
                int pick = edge.get(random.nextInt(edge.size()));
                used[pick] = true;
                cells.add(pick);
            }
            if (cells.size() == 1 && ++singles > 2) return null;
            int[] sorted = new int[cells.size()];
            for (int i = 0; i < sorted.length; i++) sorted[i] = cells.get(i);
            Arrays.sort(sorted);
            int[] digits = new int[sorted.length];
            for (int i = 0; i < digits.length; i++) digits[i] = solution[sorted[i]];
            char op = operation(digits);
            ops += op;
            cages.add(new Cage(op, Cage.result(op, digits), sorted));
        }
        for (char op : new char[] {Cage.ADD, Cage.SUBTRACT, Cage.MULTIPLY, Cage.DIVIDE}) {
            if (ops.indexOf(op) < 0) return null;
        }
        return cages;
    }

    private char operation(int[] digits) {
        if (digits.length == 1) return Cage.GIVEN;
        if (digits.length == 2) {
            // Division rarely fits, so favour it when it does.
            if (Cage.result(Cage.DIVIDE, digits) > 0 && random.nextBoolean()) return Cage.DIVIDE;
            if (random.nextInt(2) == 0) return Cage.SUBTRACT;
        }
        return random.nextBoolean() ? Cage.ADD : Cage.MULTIPLY;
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
