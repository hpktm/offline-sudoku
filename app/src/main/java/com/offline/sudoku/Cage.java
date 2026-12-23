package com.offline.sudoku;

/** An outlined group of squares whose digits must make the target using one operation. */
final class Cage {
    static final char ADD = '+', SUBTRACT = '-', MULTIPLY = '*', DIVIDE = '/', GIVEN = '=';

    final char op;
    final int target;
    /** In reading order; the clue is written in the first cell. */
    final int[] cells;

    Cage(char op, int target, int[] cells) {
        if ("+-*/=".indexOf(op) < 0) throw new IllegalArgumentException("bad operation");
        this.op = op;
        this.target = target;
        this.cells = cells;
    }

    /** Order does not matter: 2 and 6 make both 4− and 3÷. */
    boolean accepts(int[] digits) {
        return result(op, digits) == target;
    }

    /** The value the digits make, or -1 if the operation does not apply to them. */
    static int result(char op, int[] digits) {
        int sum = 0, product = 1;
        for (int d : digits) {
            sum += d;
            product *= d;
        }
        switch (op) {
            case ADD: return sum;
            case MULTIPLY: return product;
            case GIVEN: return digits.length == 1 ? digits[0] : -1;
            default:
                if (digits.length != 2) return -1;
                int high = Math.max(digits[0], digits[1]), low = Math.min(digits[0], digits[1]);
                if (op == SUBTRACT) return high - low;
                return low > 0 && high % low == 0 ? high / low : -1;
        }
    }

    /** The clue as printed on the board, such as "12×". */
    String label() {
        switch (op) {
            case ADD: return target + "+";
            case SUBTRACT: return target + "−";
            case MULTIPLY: return target + "×";
            case DIVIDE: return target + "÷";
            default: return String.valueOf(target);
        }
    }
}
