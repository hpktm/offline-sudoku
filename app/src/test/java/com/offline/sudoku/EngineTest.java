package com.offline.sudoku;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.Test;

public class EngineTest {
    private static final int RUNS = 200;

    private static int[] values(Game g) {
        int[] v = new int[81];
        for (int i = 0; i < 81; i++) v[i] = g.value(i);
        return v;
    }

    /** Independent brute-force count of solutions, stopping at 2. */
    private static int countSolutions(int[] g) {
        int best = -1, bestMask = 0, bestCount = 10;
        for (int i = 0; i < 81; i++) {
            if (g[i] != 0) continue;
            int mask = 0x3FE;
            for (int j = 0; j < 81; j++) {
                boolean sees = i / 9 == j / 9 || i % 9 == j % 9
                        || (i / 27 == j / 27 && i % 9 / 3 == j % 9 / 3);
                if (sees) mask &= ~(1 << g[j]);
            }
            if (Integer.bitCount(mask) < bestCount) {
                best = i;
                bestMask = mask;
                bestCount = Integer.bitCount(mask);
            }
        }
        if (best < 0) return 1;
        int total = 0;
        for (int d = 1; d <= 9 && total < 2; d++) {
            if ((bestMask >> d & 1) == 0) continue;
            g[best] = d;
            total += countSolutions(g);
            g[best] = 0;
        }
        return total;
    }

    private void checkLevel(Level level) {
        Generator generator = new Generator(new Random(42));
        Set<String> seen = new HashSet<>();
        int min = 81, max = 0;
        long worst = 0, start = System.nanoTime();
        for (int n = 0; n < RUNS; n++) {
            long t = System.nanoTime();
            Game g = generator.create(level);
            worst = Math.max(worst, System.nanoTime() - t);
            int[] v = values(g);
            int clues = (int) Arrays.stream(v).filter(x -> x != 0).count();
            min = Math.min(min, clues);
            max = Math.max(max, clues);
            assertTrue("clues " + clues, clues >= level.targetClues && clues <= level.targetClues + 2);
            assertEquals("solvable with singles only", level != Level.HARD, Solver.canSolve(v, false));
            assertTrue("solvable without guessing", Solver.canSolve(v, true));
            assertEquals("solutions", 1, countSolutions(v.clone()));
            assertTrue("repeated puzzle", seen.add(Arrays.toString(v)));
            for (int i = 0; i < 81; i++) if (v[i] != 0) assertEquals(g.solutionAt(i), v[i]);
        }
        System.out.printf("%s: clues %d-%d, avg %.1f ms (incl. checks), worst generate %.1f ms%n",
                level, min, max, (System.nanoTime() - start) / 1e6 / RUNS, worst / 1e6);
    }

    @Test public void easyPuzzles() { checkLevel(Level.EASY); }
    @Test public void mediumPuzzles() { checkLevel(Level.MEDIUM); }
    @Test public void hardPuzzles() { checkLevel(Level.HARD); }

    @Test public void hintsAloneFinishThePuzzle() {
        for (Level level : Level.values()) {
            Game g = new Generator(new Random(7)).create(level);
            while (!g.isSolved()) assertTrue(g.hint(-1) >= 0);
            assertEquals(-1, g.hint(-1));
            assertEquals(100, g.percentDone());
        }
    }

    @Test public void hintRepairsAWrongEntry() {
        Game g = new Generator(new Random(7)).create(Level.HARD);
        int cell = blank(g, 0);
        g.enter(cell, g.solutionAt(cell) % 9 + 1);
        assertEquals(cell, g.hint(-1));
        assertEquals(g.solutionAt(cell), g.value(cell));
    }

    @Test public void cluesCannotChange() {
        Game g = new Generator(new Random(1)).create(Level.EASY);
        int clue = 0;
        while (!g.isClue(clue)) clue++;
        int before = g.value(clue);
        assertFalse(g.enter(clue, before % 9 + 1));
        assertFalse(g.erase(clue));
        assertFalse(g.toggleNote(clue, 1));
        assertEquals(before, g.value(clue));
    }

    @Test public void conflictsAreFlagged() {
        Game g = new Generator(new Random(1)).create(Level.EASY);
        int cell = blank(g, 0);
        for (int p : Solver.PEERS[cell]) {
            if (g.isClue(p)) {
                g.enter(cell, g.value(p));
                assertTrue(g.isConflict(cell));
                assertTrue(g.isConflict(p));
                return;
            }
        }
        fail();
    }

    @Test public void wrongEntriesAreFlaggedEvenWithoutARepeat() {
        Game g = new Generator(new Random(1)).create(Level.HARD);
        for (int cell = 0; cell < 81; cell++) {
            assertFalse(g.isWrong(cell));
            if (g.isClue(cell)) continue;
            for (int d = 1; d <= 9; d++) {
                g.enter(cell, d);
                assertEquals(d != g.solutionAt(cell), g.isWrong(cell));
            }
            g.erase(cell);
        }
    }

    @Test public void onlyCorrectlyFilledUnitsAreComplete() {
        Game g = new Generator(new Random(1)).create(Level.HARD);
        int last = -1;
        for (int c = 0; c < 9; c++) {
            if (g.isClue(c)) continue;
            g.enter(c, g.solutionAt(c));
            last = c;
        }
        Set<Integer> row = new HashSet<>();
        for (int c = 0; c < 9; c++) row.add(c);
        assertEquals(row, g.completedAround(last));
        g.enter(last, g.solutionAt(last) % 9 + 1);
        assertTrue(g.completedAround(last).isEmpty());
        while (!g.isSolved()) g.hint(-1);
        assertEquals(21, g.completedAround(last).size());
    }

    @Test public void everyMoveCanBeUndoneEvenAfterSaving() {
        Random r = new Random(3);
        Game g = new Generator(r).create(Level.MEDIUM);
        String original = g.save();
        for (int i = 0; i < 1000; i++) {
            int cell = r.nextInt(81), digit = 1 + r.nextInt(9);
            switch (r.nextInt(3)) {
                case 0: g.enter(cell, digit); break;
                case 1: g.toggleNote(cell, digit); break;
                default: g.erase(cell);
            }
        }
        Game loaded = Game.load(g.save());
        assertEquals(g.save(), loaded.save());
        while (loaded.undo()) { }
        assertEquals(original, loaded.save());
    }

    @Test public void placingADigitClearsMatchingNotes() {
        Game g = new Generator(new Random(5)).create(Level.HARD);
        int a = blank(g, 0), b = blank(g, a + 1);
        while (!Solver.arePeers(a, b)) b = blank(g, b + 1);
        g.toggleNote(b, 4);
        g.enter(a, 4);
        assertFalse(g.hasNote(b, 4));
        g.undo();
        assertTrue(g.hasNote(b, 4));
    }

    @Test public void damagedSavesAreIgnored() {
        assertNull(Game.load(null));
        assertNull(Game.load(""));
        assertNull(Game.load("EASY|1|0|1,2|3||"));
    }

    private static int blank(Game g, int from) {
        while (g.isClue(from)) from++;
        return from;
    }
}
