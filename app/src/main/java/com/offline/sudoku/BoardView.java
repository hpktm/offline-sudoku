package com.offline.sudoku;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/** The 9x9 grid. Each square is its own view, so TalkBack can read and select it. */
public final class BoardView extends ViewGroup {
    interface OnSelect {
        void onSelect(int cell);
    }

    static final long HIGHLIGHT_MS = 1000;

    private final CellView[] cells = new CellView[81];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density = getResources().getDisplayMetrics().density;
    private Game game;
    private int selected = -1;
    private int size;

    public BoardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        for (int i = 0; i < 81; i++) addView(cells[i] = new CellView(context, i));
    }

    void setOnSelect(OnSelect listener) {
        for (CellView c : cells) c.setOnClickListener(v -> listener.onSelect(c.index));
    }

    void show(Game game, int selected) {
        this.game = game;
        this.selected = selected;
        for (CellView c : cells) c.refresh();
    }

    /** Briefly highlights cells, such as a row that was just completed. */
    void highlight(Iterable<Integer> which) {
        for (int i : which) cells[i].highlight();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        size = MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED ? w : Math.min(w, h);
        for (int i = 0; i < 81; i++) {
            cells[i].measure(exactly(edge(i % 9 + 1) - edge(i % 9)), exactly(edge(i / 9 + 1) - edge(i / 9)));
        }
        setMeasuredDimension(resolveSize(size, widthSpec), resolveSize(size, heightSpec));
    }

    private static int exactly(int px) {
        return MeasureSpec.makeMeasureSpec(px, MeasureSpec.EXACTLY);
    }

    private int edge(int n) {
        return size * n / 9;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int x = (getWidth() - size) / 2, y = (getHeight() - size) / 2;
        for (int i = 0; i < 81; i++) {
            int col = i % 9, row = i / 9;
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
            for (int n = 0; n <= 9; n++) {
                if ((n % 3 == 0) != thick) continue;
                // Keep the outer lines fully inside the board.
                float at = Math.max(0, Math.min(size - width, edge(n) - width / 2));
                canvas.drawRect(x, y + at, x + size, y + at + width, paint);
                canvas.drawRect(x + at, y, x + at + width, y + size, paint);
            }
        }
    }

    private final class CellView extends View {
        final int index;
        private final Runnable endHighlight = this::endHighlight;
        private boolean highlighted;

        CellView(Context context, int index) {
            super(context);
            this.index = index;
            setFocusable(false);
            setDefaultFocusHighlightEnabled(false);
        }

        void highlight() {
            highlighted = true;
            removeCallbacks(endHighlight);
            postDelayed(endHighlight, HIGHLIGHT_MS);
            invalidate();
        }

        private void endHighlight() {
            highlighted = false;
            invalidate();
        }

        void refresh() {
            // Undoing or erasing part of a completed line ends its highlight early.
            if (highlighted && game.completedAround(index).isEmpty()) highlighted = false;
            setSelected(index == selected);
            setContentDescription(describe());
            invalidate();
        }

        private String describe() {
            if (game == null) return null;
            int v = game.value(index);
            String what;
            if (v != 0) {
                what = game.isWrong(index) ? getContext().getString(R.string.cell_wrong, v)
                        : game.isConflict(index) ? getContext().getString(R.string.cell_conflict, v)
                        : game.isClue(index) ? getContext().getString(R.string.cell_clue, v)
                        : String.valueOf(v);
            } else if (game.hasNotes(index)) {
                StringBuilder s = new StringBuilder();
                for (int d = 1; d <= 9; d++) if (game.hasNote(index, d)) s.append(d).append(' ');
                what = getContext().getString(R.string.cell_notes, s.toString().trim());
            } else {
                what = getContext().getString(R.string.cell_empty);
            }
            return getContext().getString(R.string.cell_position, index / 9 + 1, index % 9 + 1, what);
        }

        private int background() {
            if (highlighted) return R.color.cell_complete;
            if (game.isWrong(index)) return R.color.cell_conflict;
            if (index == selected) return R.color.cell_selected;
            int v = game.value(index);
            if (game.isConflict(index)) return R.color.cell_conflict;
            if (selected >= 0) {
                if (v != 0 && v == game.value(selected)) return R.color.cell_same;
                if (Solver.arePeers(index, selected)) return R.color.cell_peer;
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
            if (index == selected && game.isWrong(index)) {
                // The red background hides the usual selection color, so outline the cell instead.
                float edge = 3 * density;
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(edge);
                paint.setColor(getContext().getColor(R.color.conflict));
                canvas.drawRect(edge / 2, edge / 2, w - edge / 2, h - edge / 2, paint);
                paint.setStyle(Paint.Style.FILL);
            }
            paint.setTextAlign(Paint.Align.CENTER);
            int v = game.value(index);
            if (v != 0) {
                boolean clue = game.isClue(index);
                paint.setTypeface(clue ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                paint.setColor(getContext().getColor(game.isWrong(index) ? R.color.conflict
                        : clue || index == selected || highlighted ? R.color.ink : R.color.accent));
                text(canvas, v, w / 2, h / 2, h * 0.62f);
            } else {
                paint.setTypeface(Typeface.DEFAULT);
                paint.setColor(getContext().getColor(index == selected ? R.color.ink : R.color.ink_soft));
                for (int d = 1; d <= 9; d++) {
                    if (!game.hasNote(index, d)) continue;
                    text(canvas, d, w * (0.22f + 0.28f * ((d - 1) % 3)),
                            h * (0.22f + 0.28f * ((d - 1) / 3)), h * 0.27f);
                }
            }
        }

        private void text(Canvas canvas, int digit, float x, float y, float textSize) {
            paint.setTextSize(textSize);
            canvas.drawText(String.valueOf(digit), x, y - (paint.ascent() + paint.descent()) / 2, paint);
        }
    }
}
