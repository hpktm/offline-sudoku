package com.offline.sudoku;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/** One puzzle in play. Plain Java so it can be tested without a device. */
abstract class Game {
    final Kind kind;
    final Level level;
    /** Squares per side. */
    final int size;
    long elapsedMs;
    int hints;

    private final int[] puzzle;
    private final int[] solution;
    private final int[] values;
    private final int[] notes;
    private final int[][] peers;
    /** Each move is a flat list of (cell, previous value, previous notes). */
    private final Deque<int[]> undo = new ArrayDeque<>();

    Game(Kind kind, Level level, int size, int[] puzzle, int[] solution) {
        this.kind = kind;
        this.level = level;
        this.size = size;
        this.notes = new int[puzzle.length];
        this.puzzle = puzzle;
        this.solution = solution;
        this.values = puzzle.clone();
        this.peers = new int[puzzle.length][];
        for (int a = 0; a < peers.length; a++) {
            int[] found = new int[peers.length];
            int n = 0;
            for (int b = 0; b < peers.length; b++) if (a != b && arePeers(a, b)) found[n++] = b;
            peers[a] = java.util.Arrays.copyOf(found, n);
        }
    }

    /** True if the two cells may not hold the same digit. */
    abstract boolean arePeers(int a, int b);

    /** The next cell that can be worked out from these values, or -1. */
    abstract int nextCell(int[] values);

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

    /** True if the cell breaks a rule, such as repeating a digit in its row. */
    boolean isConflict(int cell) {
        if (values[cell] == 0) return false;
        for (int p : peers[cell]) if (values[p] == values[cell]) return true;
        return false;
    }

    int remaining(int digit) {
        int n = size;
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
        for (int i = 0; i < values.length; i++) {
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
        for (int p : peers[cell]) if ((notes[p] & bit) != 0) touched.add(p);
        remember(touched);
        values[cell] = digit;
        notes[cell] = 0;
        for (int p : peers[cell]) notes[p] &= ~bit;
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
        for (int i = 0; i < values.length && cell < 0; i++) {
            if (values[i] != 0 && values[i] != solution[i]) cell = i;
        }
        if (cell < 0) cell = nextCell(values);
        for (int i = 0; i < values.length && cell < 0; i++) if (values[i] == 0) cell = i;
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
            // Arithmetic puzzles have one more part, listing their cages.
            boolean cages = p.length > 8;
            int[] puzzle = split(p[3], cages ? -1 : 81);
            int cells = puzzle.length;
            Level level = Level.valueOf(p[0]);
            int[] solution = split(p[4], cells);
            Game g = cages
                    ? new CageGame(level, puzzle, solution, CageGame.loadCages(p[8]))
                    : new SudokuGame(level, puzzle, solution);
            g.elapsedMs = Long.parseLong(p[1]);
            g.hints = Integer.parseInt(p[2]);
            System.arraycopy(split(p[5], cells), 0, g.values, 0, cells);
            System.arraycopy(split(p[6], cells), 0, g.notes, 0, cells);
            if (!p[7].isEmpty()) for (String m : p[7].split(";")) g.undo.push(split(m, -1));
            return g;
        } catch (RuntimeException e) {
            return null;
        }
    }

    static void join(StringBuilder s, int[] a) {
        for (int i = 0; i < a.length; i++) {
            if (i > 0) s.append(',');
            s.append(a[i]);
        }
    }

    static int[] split(String text, int length) {
        String[] parts = text.split(",");
        if (length >= 0 && parts.length != length) throw new IllegalArgumentException("bad length");
        int[] a = new int[parts.length];
        for (int i = 0; i < a.length; i++) a[i] = Integer.parseInt(parts[i]);
        return a;
    }
}
