package com.offline.sudoku;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** One puzzle in play. Plain Java so it can be tested without a device. */
final class Game {
    final Level level;
    long elapsedMs;
    int hints;

    private final int[] puzzle;
    private final int[] solution;
    private final int[] values;
    private final int[] notes = new int[81];
    /** Each move is a flat list of (cell, previous value, previous notes). */
    private final Deque<int[]> undo = new ArrayDeque<>();

    Game(Level level, int[] puzzle, int[] solution) {
        this.level = level;
        this.puzzle = puzzle;
        this.solution = solution;
        this.values = puzzle.clone();
    }

    boolean isClue(int cell) {
        return puzzle[cell] != 0;
    }

    int value(int cell) {
        return values[cell];
    }

    boolean hasNote(int cell, int digit) {
        return (notes[cell] >> (digit - 1) & 1) != 0;
    }

    boolean hasNotes(int cell) {
        return notes[cell] != 0;
    }

    int solutionAt(int cell) {
        return solution[cell];
    }

    /** True if the same digit appears again in this cell's row, column or box. */
    boolean isConflict(int cell) {
        if (values[cell] == 0) return false;
        for (int p : Solver.PEERS[cell]) if (values[p] == values[cell]) return true;
        return false;
    }

    /** True if the player's entry is not the digit that belongs here. */
    boolean isWrong(int cell) {
        return values[cell] != 0 && values[cell] != solution[cell];
    }

    /** The cells of every correctly completed row, column and box that this cell is in. */
    Set<Integer> completedAround(int cell) {
        Set<Integer> done = new HashSet<>();
        for (int[] unit : Solver.UNITS) {
            boolean here = false, correct = true;
            for (int c : unit) {
                here |= c == cell;
                correct &= values[c] == solution[c];
            }
            if (here && correct) for (int c : unit) done.add(c);
        }
        return done;
    }

    int remaining(int digit) {
        int n = 9;
        for (int v : values) if (v == digit) n--;
        return Math.max(0, n);
    }

    boolean isSolved() {
        return java.util.Arrays.equals(values, solution);
    }

    boolean isStarted() {
        return !undo.isEmpty();
    }

    int percentDone() {
        int blanks = 0, filled = 0;
        for (int i = 0; i < 81; i++) {
            if (isClue(i)) continue;
            blanks++;
            if (values[i] != 0) filled++;
        }
        return blanks == 0 ? 100 : filled * 100 / blanks;
    }

    /** Enters a digit; entering the same digit again clears the cell. */
    boolean enter(int cell, int digit) {
        if (isClue(cell)) return false;
        if (values[cell] == digit) return erase(cell);
        put(cell, digit);
        return true;
    }

    private void put(int cell, int digit) {
        int bit = 1 << (digit - 1);
        List<Integer> touched = new ArrayList<>();
        touched.add(cell);
        for (int p : Solver.PEERS[cell]) if ((notes[p] & bit) != 0) touched.add(p);
        remember(touched);
        values[cell] = digit;
        notes[cell] = 0;
        for (int p : Solver.PEERS[cell]) notes[p] &= ~bit;
    }

    boolean toggleNote(int cell, int digit) {
        if (isClue(cell) || values[cell] != 0) return false;
        remember(Collections.singletonList(cell));
        notes[cell] ^= 1 << (digit - 1);
        return true;
    }

    boolean erase(int cell) {
        if (isClue(cell) || (values[cell] == 0 && notes[cell] == 0)) return false;
        remember(Collections.singletonList(cell));
        values[cell] = 0;
        notes[cell] = 0;
        return true;
    }

    boolean undo() {
        if (undo.isEmpty()) return false;
        int[] move = undo.pop();
        for (int i = 0; i < move.length; i += 3) {
            values[move[i]] = move[i + 1];
            notes[move[i]] = move[i + 2];
        }
        return true;
    }

    /**
     * Puts the right digit in the selected cell if it still needs one, otherwise fixes a wrong entry
     * or fills the next cell that logic can reach. Returns the cell, or -1 if nothing is left to do.
     */
    int hint(int selected) {
        int cell = selected >= 0 && values[selected] != solution[selected] ? selected : -1;
        for (int i = 0; i < 81 && cell < 0; i++) {
            if (values[i] != 0 && values[i] != solution[i]) cell = i;
        }
        if (cell < 0) cell = Solver.nextCell(values);
        for (int i = 0; i < 81 && cell < 0; i++) if (values[i] == 0) cell = i;
        if (cell < 0) return -1;
        put(cell, solution[cell]);
        hints++;
        return cell;
    }

    private void remember(List<Integer> cells) {
        int[] move = new int[cells.size() * 3];
        int n = 0;
        for (int c : cells) {
            move[n++] = c;
            move[n++] = values[c];
            move[n++] = notes[c];
        }
        undo.push(move);
    }

    String save() {
        StringBuilder s = new StringBuilder();
        s.append(level.name()).append('|').append(elapsedMs).append('|').append(hints);
        for (int[] a : new int[][] {puzzle, solution, values, notes}) join(s.append('|'), a);
        s.append('|');
        for (Iterator<int[]> it = undo.descendingIterator(); it.hasNext(); ) {
            join(s, it.next());
            if (it.hasNext()) s.append(';');
        }
        return s.toString();
    }

    /** Restores a saved game, or returns null if the text is missing or damaged. */
    static Game load(String text) {
        if (text == null) return null;
        try {
            String[] p = text.split("\\|", -1);
            Game g = new Game(Level.valueOf(p[0]), split(p[3], 81), split(p[4], 81));
            g.elapsedMs = Long.parseLong(p[1]);
            g.hints = Integer.parseInt(p[2]);
            System.arraycopy(split(p[5], 81), 0, g.values, 0, 81);
            System.arraycopy(split(p[6], 81), 0, g.notes, 0, 81);
            if (!p[7].isEmpty()) for (String m : p[7].split(";")) g.undo.push(split(m, -1));
            return g;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static void join(StringBuilder s, int[] a) {
        for (int i = 0; i < a.length; i++) {
            if (i > 0) s.append(',');
            s.append(a[i]);
        }
    }

    private static int[] split(String text, int length) {
        String[] parts = text.split(",");
        if (length >= 0 && parts.length != length) throw new IllegalArgumentException("bad length");
        int[] a = new int[parts.length];
        for (int i = 0; i < a.length; i++) a[i] = Integer.parseInt(parts[i]);
        return a;
    }
}
