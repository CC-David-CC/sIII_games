package com.ksu.phonegames.sudoku;


/** Digits are zero based. Only -1 denotes a blank. */
public final class Puzzle {
    public static final String SYMBOLS = "0123456789ABCDEF";
    public static final int PER_LEVEL = 30, COUNT = 9 * PER_LEVEL;
    public final int id, size, rows, cols, mask, blanks;
    private final int[] given, answer;
    private final int[][] units;

    public static int sizeFor(int id) {
        if (id < 0 || id >= COUNT) throw new IllegalArgumentException("Puzzle ID");
        int group = id / (3 * PER_LEVEL);
        return group == 0 ? 6 : group == 1 ? 10 : 16;
    }

    public Puzzle(int id, String text) {
        this.id = id;
        size = sizeFor(id);
        rows = size == 16 ? 4 : 2;
        cols = size / rows;
        mask = (1 << size) - 1;
        if (text.length() != size * size) throw new IllegalArgumentException("Grid size");
        given = new int[text.length()];
        units = new int[3 * size][size];
        int spaces = 0;
        for (int i = 0; i < given.length; i++) {
            int r = i / size, c = i % size;
            units[r][c] = units[size + c][r] = units[2*size + box(i)][(r%rows)*cols+c%cols] = i;
            char ch = text.charAt(i);
            int digit = SYMBOLS.indexOf(ch);
            if ((digit < 0 && ch != '.') || digit >= size) throw new IllegalArgumentException("Symbol");
            if (digit < 0) spaces++;
            given[i] = digit;
        }
        blanks = spaces;
        // The deduction sequence is also a uniqueness certificate. Never guess.
        answer = given.clone();
        for (int k = 0; k < blanks; k++) {
            Step step = step(answer);
            if (step == null) throw new IllegalArgumentException("No forced move " + id);
            answer[step.cell] = step.digit;
        }
        for (int[] unit : units) {
            int seen = 0;
            for (int cell : unit) seen |= 1 << answer[cell];
            if (seen != mask) throw new IllegalArgumentException("Invalid grid " + id);
        }
    }

    public int given(int i) { return given[i]; }
    public int solution(int i) { return answer[i]; }
    public int[] start() { return given.clone(); }
    public int box(int i) { return (i / size / rows) * rows + (i % size / cols); }
    public int cellInBox(int b, int position) { return units[2*size + b][position]; }
    public boolean peers(int a, int b) {
        return a/size == b/size || a%size == b%size || box(a) == box(b);
    }

    int available(int[] grid, int i) {
        int used = 0;
        for (int k = 0; k < size; k++) {
            int a = units[i/size][k], b = units[size+i%size][k], c = units[2*size+box(i)][k];
            if (a != i && grid[a] >= 0) used |= 1 << grid[a];
            if (b != i && grid[b] >= 0) used |= 1 << grid[b];
            if (c != i && grid[c] >= 0) used |= 1 << grid[c];
        }
        return mask & ~used;
    }

    public static final class Step {
        public final int cell, digit;
        public final String reason;
        Step(int i, int d, String reason) {
            this.cell = i;
            this.digit = d;
            this.reason = reason;
        }
    }

    public Step step(int[] grid) {
        int[] options = new int[grid.length];
        for (int i = 0; i < grid.length; i++) if (grid[i] < 0) {
            int bits = options[i] = available(grid, i);
            if (bits == 0) return null;
            if ((bits & (bits - 1)) == 0) return new Step(i, Integer.numberOfTrailingZeros(bits), "cell");
        }
        for (int u = 0; u < units.length; u++) {
            int seen = 0, repeated = 0;
            for (int i : units[u]) {
                repeated |= seen & options[i];
                seen |= options[i];
            }
            int unique = seen & ~repeated;
            if (unique == 0) continue;
            int digit = Integer.numberOfTrailingZeros(unique);
            for (int i : units[u]) if ((options[i] & (1 << digit)) != 0)
                return new Step(i, digit, u < size ? "row" : u < 2*size ? "column" : "box");
        }
        return null;
    }
}
