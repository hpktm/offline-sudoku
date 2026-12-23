package com.offline.sudoku;

import java.util.ArrayList;
import java.util.List;

/** An arithmetic puzzle in play: digits must not repeat in a row or column. */
final class CageGame extends Game {
    final List<Cage> cages;
    private final Cage[] cageAt;

    CageGame(Level level, int[] puzzle, int[] solution, List<Cage> cages) {
        super(Kind.CALCUDOKU, level, (int) Math.sqrt(puzzle.length), puzzle, solution);
        this.cages = cages;
        cageAt = new Cage[solution.length];
        for (Cage c : cages) for (int cell : c.cells) cageAt[cell] = c;
        for (Cage c : cageAt) if (c == null) throw new IllegalArgumentException("cell without a cage");
    }

    Cage cageAt(int cell) {
        return cageAt[cell];
    }

    @Override
    boolean arePeers(int a, int b) {
        return a / size == b / size || a % size == b % size;
    }

    @Override
    int nextCell(int[] values) {
        return CageSolver.nextCell(size, cages, values);
    }

    /** Also true when the cell's cage is full but does not make its target. */
    @Override
    boolean isConflict(int cell) {
        if (value(cell) == 0) return false;
        if (super.isConflict(cell)) return true;
        Cage cage = cageAt[cell];
        int[] digits = new int[cage.cells.length];
        for (int i = 0; i < digits.length; i++) {
            digits[i] = value(cage.cells[i]);
            if (digits[i] == 0) return false;
        }
        return !cage.accepts(digits);
    }

    @Override
    String save() {
        StringBuilder s = new StringBuilder(super.save()).append('|');
        for (int i = 0; i < cages.size(); i++) {
            Cage c = cages.get(i);
            if (i > 0) s.append(';');
            join(s.append(c.op).append(c.target).append(','), c.cells);
        }
        return s.toString();
    }

    static List<Cage> loadCages(String text) {
        List<Cage> cages = new ArrayList<>();
        for (String part : text.split(";")) {
            int comma = part.indexOf(',');
            cages.add(new Cage(part.charAt(0), Integer.parseInt(part.substring(1, comma)),
                    split(part.substring(comma + 1), -1)));
        }
        return cages;
    }
}
