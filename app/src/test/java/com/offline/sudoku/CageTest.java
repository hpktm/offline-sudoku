package com.offline.sudoku;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.Test;

public class CageTest {
    private static final int RUNS = 200;

    /** Independent brute force: counts solutions, stopping at 2. */
    private static int countSolutions(CageGame g, int[] v, int cell) {
        int n = g.size;
        if (cell == v.length) return 1;
        int total = 0;
        next:
        for (int d = 1; d <= n && total < 2; d++) {
            for (int i = 0; i < cell; i++) {
                if (v[i] == d && (i / n == cell / n || i % n == cell % n)) continue next;
            }
            v[cell] = d;
            Cage cage = g.cageAt(cell);
            if (cage.cells[cage.cells.length - 1] == cell) {
                int sum = 0, product = 1, high = 0;
                for (int c : cage.cells) {
                    sum += v[c];
                    product *= v[c];
                    high = Math.max(high, v[c]);
                }
                int low = product / high;
                boolean ok = cage.op == '+' ? sum == cage.target
                        : cage.op == '*' ? product == cage.target
                        : cage.op == '-' ? high - low == cage.target
                        : cage.op == '/' ? low * cage.target == high
                        : d == cage.target;
                if (!ok) continue;
            }
            total += countSolutions(g, v, cell + 1);
        }
        v[cell] = 0;
        return total;
    }

    private void checkLevel(Level level) {
        CageGenerator generator = new CageGenerator(new Random(42));
        Set<String> seen = new HashSet<>();
        long total = 0, worst = 0;
        for (int n = 0; n < RUNS; n++) {
            long t = System.nanoTime();
            CageGame g = generator.create(level);
            t = System.nanoTime() - t;
            total += t;
            worst = Math.max(worst, t);
            assertEquals(4 + level.ordinal(), g.size);
            assertEquals("solutions", 1, countSolutions(g, new int[g.size * g.size], 0));
            assertEquals("needs harder deductions", level == Level.HARD,
                    !CageSolver.canSolve(g.size, g.cages, false));
            assertTrue("repeated puzzle", seen.add(g.save()));
            StringBuilder ops = new StringBuilder();
            int cells = 0;
            for (Cage c : g.cages) {
                ops.append(c.op);
                cells += c.cells.length;
            }
            assertEquals("cages cover the grid once", g.size * g.size, cells);
            for (String op : "+ - * /".split(" ")) assertTrue(op, ops.indexOf(op) >= 0);
        }
        System.out.printf("%s: avg generate %.1f ms, worst %.1f ms%n", level, total / 1e6 / RUNS, worst / 1e6);
    }

    @Test public void easyPuzzles() { checkLevel(Level.EASY); }
    @Test public void mediumPuzzles() { checkLevel(Level.MEDIUM); }
    @Test public void hardPuzzles() { checkLevel(Level.HARD); }

    @Test public void arithmeticIgnoresOrder() {
        assertTrue(new Cage('-', 4, new int[2]).accepts(new int[] {2, 6}));
        assertTrue(new Cage('/', 3, new int[2]).accepts(new int[] {2, 6}));
        assertFalse(new Cage('/', 2, new int[2]).accepts(new int[] {2, 5}));
        assertTrue(new Cage('*', 24, new int[3]).accepts(new int[] {2, 3, 4}));
        assertTrue(new Cage('+', 9, new int[3]).accepts(new int[] {2, 3, 4}));
    }

    @Test public void hintsAloneFinishThePuzzle() {
        for (Level level : Level.values()) {
            Game g = new CageGenerator(new Random(7)).create(level);
            while (!g.isSolved()) {
                int cell = g.hint(-1);
                assertTrue(cell >= 0);
                assertFalse(g.isConflict(cell));
            }
            assertEquals(-1, g.hint(-1));
        }
    }

    @Test public void aFullCageWithTheWrongResultIsFlagged() {
        CageGame g = new CageGenerator(new Random(1)).create(Level.EASY);
        for (Cage cage : g.cages) {
            if (cage.op != Cage.DIVIDE) continue;
            int a = cage.cells[0], b = cage.cells[1];
            for (int x = 1; x <= 4; x++) {
                for (int y = 1; y <= 4; y++) {
                    if (x == y || cage.accepts(new int[] {x, y})) continue;
                    g.enter(a, x);
                    assertFalse("not full yet", g.isConflict(a));
                    g.enter(b, y);
                    assertTrue(g.isConflict(a) && g.isConflict(b));
                    return;
                }
            }
        }
        fail();
    }

    @Test public void savesRoundTripWithUndo() {
        Random r = new Random(3);
        Game g = new CageGenerator(r).create(Level.HARD);
        String original = g.save();
        for (int i = 0; i < 300; i++) {
            if (r.nextBoolean()) g.enter(r.nextInt(36), 1 + r.nextInt(6));
            else g.toggleNote(r.nextInt(36), 1 + r.nextInt(6));
        }
        Game loaded = Game.load(g.save());
        assertEquals(Kind.CALCUDOKU, loaded.kind);
        assertEquals(g.save(), loaded.save());
        while (loaded.undo()) { }
        assertEquals(original, loaded.save());
    }

    /** Saves written by version 1.0 must keep working after the update. */
    @Test public void sudokuSaveFormatIsUnchanged() {
        int[] solution = new int[81];
        for (int i = 0; i < 81; i++) solution[i] = (i / 9 * 3 + i / 27 + i % 9) % 9 + 1;
        String grid = Arrays.toString(solution).replaceAll("[\\[\\] ]", "");
        String zeros = Arrays.toString(new int[81]).replaceAll("[\\[\\] ]", "");
        String v1 = "HARD|5000|2|" + zeros + "|" + grid + "|" + zeros + "|" + zeros + "|3,0,0;4,0,0,5,0,1";
        Game g = Game.load(v1);
        assertEquals(Kind.SUDOKU, g.kind);
        assertEquals(v1, g.save());
    }
}
