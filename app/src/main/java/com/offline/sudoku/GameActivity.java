package com.offline.sudoku;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Random;

/** Plays one puzzle. The game is saved whenever the screen is left, so nothing is ever lost. */
public final class GameActivity extends Activity {
    static final String KIND = "kind";
    static final String LEVEL = "level";
    private static final String SELECTED = "selected";
    private static final String NOTES = "notes";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextView[] digits = new TextView[10];
    private final Runnable tick = this::tick;
    private Store store;
    private BoardView board;
    private TextView timer;
    private View notesButton;
    private AlertDialog dialog;
    private Toast toast;
    private Kind kind;
    private Level level;
    private int size;
    private Game game;
    private int selected = -1;
    private boolean notesMode;
    private boolean resumed;
    private long tickedAt;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_game);
        Ui.padForSystemBars(findViewById(R.id.root));
        store = new Store(this);
        level = Level.valueOf(getIntent().getStringExtra(LEVEL));
        kind = Kind.valueOf(getIntent().getStringExtra(KIND));
        size = kind == Kind.SUDOKU ? 9 : CageGenerator.size(level);
        board = findViewById(R.id.board);
        timer = findViewById(R.id.timer);
        notesButton = findViewById(R.id.notes);
        ((TextView) findViewById(R.id.level)).setText(
                getString(R.string.game_title, getString(Ui.name(kind)), getString(Ui.name(level))));
        buildPad();

        board.setOnSelect(this::select);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.undo).setOnClickListener(v -> {
            if (playing() && game.undo()) refresh();
        });
        findViewById(R.id.hint).setOnClickListener(v -> hint());
        findViewById(R.id.new_game).setOnClickListener(v -> askForNewGame());
        notesButton.setOnClickListener(v -> setNotesMode(!notesMode));

        if (state != null) selected = state.getInt(SELECTED, -1);
        setNotesMode(state != null && state.getBoolean(NOTES));

        game = store.game(kind, level);
        if (game == null || (game.isSolved() && state == null)) {
            newGame();
        } else {
            refresh();
            if (game.isSolved()) showWin(false);
        }
    }

    private void buildPad() {
        LinearLayout pad = findViewById(R.id.pad);
        float dp = getResources().getDisplayMetrics().density;
        int keys = size + 1;
        // Small grids fit all their keys in one row.
        int perRow = size == 9 ? 5 : keys;
        LinearLayout row = null;
        for (int i = 1; i <= keys; i++) {
            if ((i - 1) % perRow == 0) {
                row = new LinearLayout(this);
                row.setBaselineAligned(false);
                pad.addView(row);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Math.round(56 * dp), 1);
            int gap = Math.round(3 * dp);
            lp.setMargins(gap, gap, gap, gap);
            if (i == keys) {
                ImageButton erase = new ImageButton(this);
                erase.setImageResource(R.drawable.ic_erase);
                erase.setColorFilter(getColor(R.color.ink));
                erase.setBackgroundResource(R.drawable.card_background);
                erase.setContentDescription(getString(R.string.erase));
                erase.setOnClickListener(v -> erase());
                row.addView(erase, lp);
            } else {
                int digit = i;
                TextView key = new TextView(this);
                key.setGravity(Gravity.CENTER);
                key.setTextSize(24);
                key.setIncludeFontPadding(false);
                key.setBackgroundResource(R.drawable.card_background);
                key.setOnClickListener(v -> press(digit));
                digits[i] = key;
                row.addView(key, lp);
            }
        }
    }

    // Playing

    private boolean playing() {
        return game != null && !game.isSolved();
    }

    private void select(int cell) {
        if (!playing()) return;
        selected = cell;
        refresh();
    }

    private void press(int digit) {
        if (!playing() || digit > size) return;
        if (selected < 0) {
            say(R.string.pick_cell);
        } else if (game.isClue(selected)) {
            say(R.string.fixed_cell);
        } else if (notesMode) {
            if (game.toggleNote(selected, digit)) refresh();
            else say(R.string.cell_filled);
        } else {
            game.enter(selected, digit);
            afterMove();
        }
    }

    private void erase() {
        if (!playing()) return;
        if (selected < 0) say(R.string.pick_cell);
        else if (game.isClue(selected)) say(R.string.fixed_cell);
        else if (game.erase(selected)) refresh();
    }

    private void hint() {
        if (!playing()) return;
        selected = game.hint(selected);
        afterMove();
    }

    private void afterMove() {
        if (game.isSolved()) {
            addElapsed();
            selected = -1;
            boolean best = store.recordWin(game);
            store.save(game);
            refresh();
            showWin(best);
        } else {
            refresh();
        }
    }

    private void setNotesMode(boolean on) {
        notesMode = on;
        notesButton.setActivated(on);
        notesButton.setSelected(on);
    }

    private void askForNewGame() {
        if (!playing() || !game.isStarted()) {
            newGame();
            return;
        }
        show(new AlertDialog.Builder(this)
                .setTitle(R.string.new_title)
                .setMessage(R.string.new_message)
                .setPositiveButton(R.string.new_confirm, (d, w) -> newGame())
                .setNegativeButton(R.string.cancel, null));
    }

    private void newGame() {
        // Takes a few milliseconds, so there is no need for a loading screen.
        game = kind == Kind.SUDOKU ? new Generator(new Random()).create(level)
                : new CageGenerator(new Random()).create(level);
        store.save(game);
        selected = -1;
        setNotesMode(false);
        tickedAt = SystemClock.elapsedRealtime();
        refresh();
    }

    private void showWin(boolean best) {
        String message = getString(best ? R.string.won_best : R.string.won_time,
                getString(Ui.name(level)), Ui.time(game.elapsedMs));
        if (game.hints > 0) {
            message += "\n\n" + getResources().getQuantityString(R.plurals.won_hints, game.hints, game.hints);
        }
        show(new AlertDialog.Builder(this)
                .setTitle(R.string.won_title)
                .setMessage(message)
                .setPositiveButton(R.string.next_puzzle, (d, w) -> newGame())
                .setNegativeButton(R.string.home, (d, w) -> finish()));
    }

    private void show(AlertDialog.Builder builder) {
        if (dialog != null) dialog.dismiss();
        dialog = builder.show();
    }

    private void say(int text) {
        if (toast != null) toast.cancel();
        toast = Toast.makeText(this, text, Toast.LENGTH_SHORT);
        toast.show();
    }

    private void refresh() {
        board.show(game, selected);
        for (int d = 1; d <= size; d++) {
            int left = game.remaining(d);
            SpannableString s = new SpannableString(d + "\n" + (left == 0 ? " " : left));
            s.setSpan(new RelativeSizeSpan(0.5f), 1, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            digits[d].setText(s);
            digits[d].setTextColor(getColor(left == 0 ? R.color.line_thin : R.color.accent));
            digits[d].setContentDescription(getString(R.string.digit_left, d, left));
        }
        showTime();
    }

    // Timer: only counts while the screen is visible.

    private void tick() {
        addElapsed();
        showTime();
        handler.postDelayed(tick, 1000 - game.elapsedMs % 1000);
    }

    private void addElapsed() {
        long now = SystemClock.elapsedRealtime();
        if (resumed && playing()) game.elapsedMs += now - tickedAt;
        tickedAt = now;
    }

    private void showTime() {
        String time = Ui.time(game.elapsedMs);
        timer.setText(time);
        timer.setContentDescription(getString(R.string.time, time));
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        tickedAt = SystemClock.elapsedRealtime();
        tick();
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
        addElapsed();
        resumed = false;
        store.save(game);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(SELECTED, selected);
        state.putBoolean(NOTES, notesMode);
    }

    @Override
    protected void onDestroy() {
        if (dialog != null) dialog.dismiss();
        super.onDestroy();
    }

    /** Physical keyboards: digits, arrows, Delete and N for notes. */
    @Override
    public boolean onKeyDown(int code, KeyEvent event) {
        int digit = code >= KeyEvent.KEYCODE_1 && code <= KeyEvent.KEYCODE_9 ? code - KeyEvent.KEYCODE_0
                : code >= KeyEvent.KEYCODE_NUMPAD_1 && code <= KeyEvent.KEYCODE_NUMPAD_9
                ? code - KeyEvent.KEYCODE_NUMPAD_0 : 0;
        if (digit > 0) {
            press(digit);
            return true;
        }
        int from = Math.max(selected, 0);
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: select(from / size * size + (from + size - 1) % size); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: select(from / size * size + (from + 1) % size); return true;
            case KeyEvent.KEYCODE_DPAD_UP: select((from + size * (size - 1)) % (size * size)); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: select((from + size) % (size * size)); return true;
            case KeyEvent.KEYCODE_DEL:
            case KeyEvent.KEYCODE_FORWARD_DEL: erase(); return true;
            case KeyEvent.KEYCODE_N: setNotesMode(!notesMode); return true;
            default: return super.onKeyDown(code, event);
        }
    }
}
