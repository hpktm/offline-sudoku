package com.offline.sudoku;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

/** Home screen: pick a level, or carry on with the game saved for it. */
public final class MainActivity extends Activity {
    private final View[] cards = new View[Level.values().length];

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        Ui.padForSystemBars(findViewById(R.id.root));
        ViewGroup levels = findViewById(R.id.levels);
        int[] glyphs = {R.drawable.level_easy, R.drawable.level_medium, R.drawable.level_hard};
        for (Level level : Level.values()) {
            View card = getLayoutInflater().inflate(R.layout.item_level, levels, false);
            ((ImageView) card.findViewById(R.id.glyph)).setImageResource(glyphs[level.ordinal()]);
            ((TextView) card.findViewById(R.id.name)).setText(Ui.name(level));
            card.setOnClickListener(v -> startActivity(new Intent(this, GameActivity.class)
                    .putExtra(GameActivity.LEVEL, level.name())));
            levels.addView(card);
            cards[level.ordinal()] = card;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        int[] abouts = {R.string.easy_about, R.string.medium_about, R.string.hard_about};
        Store store = new Store(this);
        for (Level level : Level.values()) {
            View card = cards[level.ordinal()];
            TextView about = card.findViewById(R.id.about);
            Game game = store.game(level);
            boolean resume = game != null && game.isStarted() && !game.isSolved();
            about.setText(resume
                    ? getString(R.string.resume, game.percentDone(), Ui.time(game.elapsedMs))
                    : getString(abouts[level.ordinal()]));
            about.setTextColor(getColor(resume ? R.color.accent : R.color.ink_soft));

            int wins = store.wins(level);
            long best = store.best(level);
            ((TextView) card.findViewById(R.id.stats)).setText(
                    wins == 0 ? getString(R.string.no_wins)
                    : best == 0 ? getString(R.string.no_best, wins)
                    : getString(R.string.wins_best, wins, Ui.time(best)));
        }
    }
}
