package com.offline.sudoku;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

/** Home screen: pick a game and a level, or carry on with the game saved for it. */
public final class MainActivity extends Activity {
    private static final int[][] GLYPHS = {
        {R.drawable.level_easy, R.drawable.level_medium, R.drawable.level_hard},
        {R.drawable.cages_easy, R.drawable.cages_medium, R.drawable.cages_hard},
    };
    private static final int[][] ABOUTS = {
        {R.string.easy_about, R.string.medium_about, R.string.hard_about},
        {R.string.cages_easy_about, R.string.cages_medium_about, R.string.cages_hard_about},
    };

    private final View[] cards = new View[Level.values().length];
    private Store store;
    private Kind kind;
    private AlertDialog dialog;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        Ui.padForSystemBars(findViewById(R.id.root));
        store = new Store(this);
        kind = store.lastKind();
        findViewById(R.id.tab_sudoku).setOnClickListener(v -> choose(Kind.SUDOKU));
        findViewById(R.id.tab_calcudoku).setOnClickListener(v -> choose(Kind.CALCUDOKU));
        findViewById(R.id.how_to).setOnClickListener(v -> dialog = new AlertDialog.Builder(this)
                .setTitle(Ui.name(kind))
                .setMessage(kind == Kind.SUDOKU ? R.string.sudoku_rules : R.string.calcudoku_rules)
                .setPositiveButton(R.string.got_it, null)
                .show());
        ViewGroup levels = findViewById(R.id.levels);
        for (Level level : Level.values()) {
            View card = getLayoutInflater().inflate(R.layout.item_level, levels, false);
            ((TextView) card.findViewById(R.id.name)).setText(Ui.name(level));
            card.setOnClickListener(v -> startActivity(new Intent(this, GameActivity.class)
                    .putExtra(GameActivity.KIND, kind.name())
                    .putExtra(GameActivity.LEVEL, level.name())));
            levels.addView(card);
            cards[level.ordinal()] = card;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onDestroy() {
        if (dialog != null) dialog.dismiss();
        super.onDestroy();
    }

    private void choose(Kind kind) {
        this.kind = kind;
        store.setLastKind(kind);
        refresh();
    }

    private void tab(int id, boolean on) {
        View tab = findViewById(id);
        tab.setActivated(on);
        tab.setSelected(on);
    }

    private void refresh() {
        tab(R.id.tab_sudoku, kind == Kind.SUDOKU);
        tab(R.id.tab_calcudoku, kind == Kind.CALCUDOKU);
        ((TextView) findViewById(R.id.about_game)).setText(
                kind == Kind.SUDOKU ? R.string.sudoku_about : R.string.calcudoku_about);
        for (Level level : Level.values()) {
            View card = cards[level.ordinal()];
            ((ImageView) card.findViewById(R.id.glyph))
                    .setImageResource(GLYPHS[kind.ordinal()][level.ordinal()]);
            TextView about = card.findViewById(R.id.about);
            Game game = store.game(kind, level);
            boolean resume = game != null && game.isStarted() && !game.isSolved();
            about.setText(resume
                    ? getString(R.string.resume, game.percentDone(), Ui.time(game.elapsedMs))
                    : getString(ABOUTS[kind.ordinal()][level.ordinal()]));
            about.setTextColor(getColor(resume ? R.color.accent : R.color.ink_soft));

            int wins = store.wins(kind, level);
            long best = store.best(kind, level);
            ((TextView) card.findViewById(R.id.stats)).setText(
                    wins == 0 ? getString(R.string.no_wins)
                    : best == 0 ? getString(R.string.no_best, wins)
                    : getString(R.string.wins_best, wins, Ui.time(best)));
        }
    }
}
