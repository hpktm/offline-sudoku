package com.offline.sudoku;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/** The grid for either game. Each square is its own view, so TalkBack can read and select it. */
public final class BoardView extends ViewGroup {
    interface OnSelect {
        void onSelect(int cell);
    }

    private CellView[] cells = {};
    private OnSelect listener;
    private int n = 9;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density = getResources().getDisplayMetrics().density;
    private Game game;
    private int selected = -1;
    private int size;

    public BoardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        build(n);
    }

    void setOnSelect(OnSelect listener) {
        this.listener = listener;
    }

    private void build(int n) {
        this.n = n;
        removeAllViews();
        cells = new CellView[n * n];
        for (int i = 0; i < cells.length; i++) {
            int cell = i;
            cells[i] = new CellView(getContext(), i);
            cells[i].setOnClickListener(v -> {
                if (listener != null) listener.onSelect(cell);
            });
            addView(cells[i]);
        }
    }

    void show(Game game, int selected) {
        this.game = game;
        this.selected = selected;
        if (game.size != n) build(game.size);
        for (CellView c : cells) c.refresh();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        size = MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED ? w : Math.min(w, h);
        for (int i = 0; i < cells.length; i++) {
            cells[i].measure(exactly(edge(i % n + 1) - edge(i % n)), exactly(edge(i / n + 1) - edge(i / n)));
        }
        setMeasuredDimension(resolveSize(size, widthSpec), resolveSize(size, heightSpec));
    }

    private static int exactly(int px) {
        return MeasureSpec.makeMeasureSpec(px, MeasureSpec.EXACTLY);
    }

    private int edge(int line) {
        return size * line / n;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int x = (getWidth() - size) / 2, y = (getHeight() - size) / 2;
        for (int i = 0; i < cells.length; i++) {
            int col = i % n, row = i / n;
            cells[i].layout(x + edge(col), y + edge(row), x + edge(col + 1), y + edge(row + 1));
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        int x = (getWidth() - size) / 2, y = (getHeight() - size) / 2;
        for (int pass = 0; pass < 2; pass++) {
            boolean thick = pass == 1;
            float width = (thick ? 2 : 1) * density;
            paint.setColor(getContext().getColor(thick ? R.color.line_thick : R.color.line_thin));
            for (int line = 0; line <= n; line++) {
                // Keep the outer lines fully inside the board.
                float at = Math.max(0, Math.min(size - width, edge(line) - width / 2));
                for (int k = 0; k < n; k++) {
                    // Overlap slightly so that corners join.
                    float from = Math.max(0, edge(k) - width / 2);
                    float to = Math.min(size, edge(k + 1) + width / 2);
                    if (isBorder(line, (line - 1) * n + k, line * n + k) == thick) {
                        canvas.drawRect(x + from, y + at, x + to, y + at + width, paint);
                    }
                    if (isBorder(line, k * n + line - 1, k * n + line) == thick) {
                        canvas.drawRect(x + at, y + from, x + at + width, y + to, paint);
                    }
                }
            }
        }
    }

    /** Whether the line between two neighbouring cells separates boxes or cages. */
    private boolean isBorder(int line, int before, int after) {
        if (line == 0 || line == n) return true;
        if (!(game instanceof CageGame)) return line % 3 == 0;
        CageGame g = (CageGame) game;
        return g.cageAt(before) != g.cageAt(after);
    }

    private final class CellView extends View {
        final int index;

        CellView(Context context, int index) {
            super(context);
            this.index = index;
            setFocusable(false);
            setDefaultFocusHighlightEnabled(false);
        }

        void refresh() {
            setSelected(index == selected);
            setContentDescription(describe());
            invalidate();
        }

        private String describe() {
            if (game == null) return null;
            int v = game.value(index);
            String what;
            if (v != 0) {
                what = game.isConflict(index) ? getContext().getString(R.string.cell_conflict, v)
                        : game.isClue(index) ? getContext().getString(R.string.cell_clue, v)
                        : String.valueOf(v);
            } else if (game.hasNotes(index)) {
                StringBuilder s = new StringBuilder();
                for (int d = 1; d <= n; d++) if (game.hasNote(index, d)) s.append(d).append(' ');
                what = getContext().getString(R.string.cell_notes, s.toString().trim());
            } else {
                what = getContext().getString(R.string.cell_empty);
            }
            if (game instanceof CageGame) {
                Cage cage = ((CageGame) game).cageAt(index);
                what = getContext().getString(R.string.cell_in_cage, what, describe(cage), cage.cells.length);
            }
            return getContext().getString(R.string.cell_position, index / n + 1, index % n + 1, what);
        }

        private String describe(Cage cage) {
            int text;
            switch (cage.op) {
                case Cage.ADD: text = R.string.cage_add; break;
                case Cage.SUBTRACT: text = R.string.cage_subtract; break;
                case Cage.MULTIPLY: text = R.string.cage_multiply; break;
                case Cage.DIVIDE: text = R.string.cage_divide; break;
                default: text = R.string.cage_given;
            }
            return getContext().getString(text, cage.target);
        }

        private int background() {
            if (index == selected) return R.color.cell_selected;
            int v = game.value(index);
            if (game.isConflict(index)) return R.color.cell_conflict;
            if (selected >= 0) {
                if (v != 0 && v == game.value(selected)) return R.color.cell_same;
                if (game.arePeers(index, selected)) return R.color.cell_peer;
            }
            return R.color.surface;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (game == null) {
                canvas.drawColor(getContext().getColor(R.color.surface));
                return;
            }
            canvas.drawColor(getContext().getColor(background()));
            float w = getWidth(), h = getHeight();
            float top = 0;
            if (game instanceof CageGame) {
                // The clue sits in the corner; digits and notes use the space below it.
                top = h * 0.24f;
                Cage cage = ((CageGame) game).cageAt(index);
                if (cage.cells[0] == index) {
                    paint.setTextAlign(Paint.Align.LEFT);
                    paint.setTypeface(Typeface.DEFAULT_BOLD);
                    paint.setColor(getContext().getColor(R.color.ink));
                    text(canvas, cage.label(), 4 * density, h * 0.17f, h * 0.25f);
                }
            }
            paint.setTextAlign(Paint.Align.CENTER);
            int v = game.value(index);
            if (v != 0) {
                boolean clue = game.isClue(index);
                paint.setTypeface(clue ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                paint.setColor(getContext().getColor(game.isConflict(index) ? R.color.conflict
                        : clue || index == selected ? R.color.ink : R.color.accent));
                text(canvas, String.valueOf(v), w / 2, (h + top) / 2, (h - top) * 0.66f);
            } else {
                paint.setTypeface(Typeface.DEFAULT);
                paint.setColor(getContext().getColor(index == selected ? R.color.ink : R.color.ink_soft));
                for (int d = 1; d <= n; d++) {
                    if (!game.hasNote(index, d)) continue;
                    // Three to a row: three rows for sudoku, two below the clue for cages.
                    float x = w * (0.22f + 0.28f * ((d - 1) % 3));
                    float y = top == 0 ? h * (0.22f + 0.28f * ((d - 1) / 3))
                            : h * (0.5f + 0.29f * ((d - 1) / 3));
                    text(canvas, String.valueOf(d), x, y, h * 0.27f);
                }
            }
        }

        private void text(Canvas canvas, String text, float x, float y, float textSize) {
            paint.setTextSize(textSize);
            canvas.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2, paint);
        }
    }
}
