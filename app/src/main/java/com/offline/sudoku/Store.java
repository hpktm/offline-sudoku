package com.offline.sudoku;

import android.content.Context;
import android.content.SharedPreferences;

/** Keeps one game in progress per game and level, plus win counts and best times, on the device. */
final class Store {
    private final SharedPreferences prefs;

    Store(Context context) {
        prefs = context.getSharedPreferences("sudoku", Context.MODE_PRIVATE);
    }

    /** Sudoku keys have no game name, so data from version 1.0 is still found. */
    private static String key(String what, Kind kind, Level level) {
        return what + (kind == Kind.SUDOKU ? "_" : "_" + kind + "_") + level;
    }

    Kind lastKind() {
        return prefs.getBoolean("calcudoku", false) ? Kind.CALCUDOKU : Kind.SUDOKU;
    }

    void setLastKind(Kind kind) {
        prefs.edit().putBoolean("calcudoku", kind == Kind.CALCUDOKU).apply();
    }

    Game game(Kind kind, Level level) {
        return Game.load(prefs.getString(key("game", kind, level), null));
    }

    void save(Game game) {
        prefs.edit().putString(key("game", game.kind, game.level), game.save()).apply();
    }

    int wins(Kind kind, Level level) {
        return prefs.getInt(key("wins", kind, level), 0);
    }

    /** Best time in milliseconds, or 0 if there is none yet. */
    long best(Kind kind, Level level) {
        return prefs.getLong(key("best", kind, level), 0);
    }

    /** Counts a win. Returns true if it set a new best time; games with hints never do. */
    boolean recordWin(Game game) {
        long best = best(game.kind, game.level);
        boolean isBest = game.hints == 0 && (best == 0 || game.elapsedMs < best);
        SharedPreferences.Editor edit = prefs.edit();
        edit.putInt(key("wins", game.kind, game.level), wins(game.kind, game.level) + 1);
        if (isBest) edit.putLong(key("best", game.kind, game.level), game.elapsedMs);
        edit.apply();
        return isBest;
    }
}
