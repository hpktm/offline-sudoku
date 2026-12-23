package com.offline.sudoku;

import android.graphics.Insets;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;
import java.util.Locale;

final class Ui {
    private Ui() {}

    static int name(Level level) {
        switch (level) {
            case EASY: return R.string.easy;
            case MEDIUM: return R.string.medium;
            default: return R.string.hard;
        }
    }

    static int name(Kind kind) {
        return kind == Kind.SUDOKU ? R.string.sudoku : R.string.calcudoku;
    }

    static String time(long ms) {
        long s = ms / 1000;
        return s < 3600
                ? String.format(Locale.getDefault(), "%d:%02d", s / 60, s % 60)
                : String.format(Locale.getDefault(), "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
    }

    /** Keeps content clear of the status bar, navigation bar and camera cutout. */
    @SuppressWarnings("deprecation")
    static void padForSystemBars(View root) {
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets i = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            } else {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
    }
}
