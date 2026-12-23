package com.offline.sudoku;

import android.content.Context;
import android.content.SharedPreferences;

/** Keeps one game in progress per level, plus win counts and best times, on the device. */
final class Store {
    private final SharedPreferences prefs;

    Store(Context context) {
        prefs = context.getSharedPreferences("sudoku", Context.MODE_PRIVATE);
    }

    Game game(Level level) {
        return Game.load(prefs.getString("game_" + level, null));
    }

    void save(Game game) {
        prefs.edit().putString("game_" + game.level, game.save()).apply();
    }

    int wins(Level level) {
        return prefs.getInt("wins_" + level, 0);
    }

    /** Best time in milliseconds, or 0 if there is none yet. */
    long best(Level level) {
        return prefs.getLong("best_" + level, 0);
    }

    /** Counts a win. Returns true if it set a new best time; games with hints never do. */
    boolean recordWin(Game game) {
        long best = best(game.level);
        boolean isBest = game.hints == 0 && (best == 0 || game.elapsedMs < best);
        SharedPreferences.Editor edit = prefs.edit();
        edit.putInt("wins_" + game.level, wins(game.level) + 1);
        if (isBest) edit.putLong("best_" + game.level, game.elapsedMs);
        edit.apply();
        return isBest;
    }
}
