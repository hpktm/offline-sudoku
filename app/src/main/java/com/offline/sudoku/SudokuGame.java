package com.offline.sudoku;

/** A classic 9x9 sudoku in play. */
final class SudokuGame extends Game {
    SudokuGame(Level level, int[] puzzle, int[] solution) {
        super(Kind.SUDOKU, level, 9, puzzle, solution);
    }

    @Override
    boolean arePeers(int a, int b) {
        return Solver.arePeers(a, b);
    }

    @Override
    int nextCell(int[] values) {
        return Solver.nextCell(values);
    }
}
