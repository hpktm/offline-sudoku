package com.offline.sudoku;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.Random;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;

/** Runs the real screens. Pictures are written to app/build/screens for a quick look. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-xhdpi")
public class ScreenTest {
    private final Context context = RuntimeEnvironment.getApplication();

    private ActivityController<GameActivity> open(Level level) {
        return Robolectric.buildActivity(GameActivity.class,
                new Intent(context, GameActivity.class).putExtra(GameActivity.LEVEL, level.name())).setup();
    }

    private Game seed(Level level) {
        Game g = new Generator(new Random(11)).create(level);
        new Store(context).save(g);
        return g;
    }

    private static void tapCell(GameActivity a, int cell) {
        ((ViewGroup) a.findViewById(R.id.board)).getChildAt(cell).performClick();
    }

    private static void tapDigit(GameActivity a, int digit) {
        ViewGroup pad = a.findViewById(R.id.pad);
        ((ViewGroup) pad.getChildAt((digit - 1) / 5)).getChildAt((digit - 1) % 5).performClick();
    }

    private static void solve(GameActivity a, Game g) {
        for (int i = 0; i < 81; i++) {
            if (g.isClue(i)) continue;
            tapCell(a, i);
            tapDigit(a, g.solutionAt(i));
        }
    }

    private static int blank(Game g, int nth) {
        for (int i = 0; ; i++) if (!g.isClue(i) && nth-- == 0) return i;
    }

    private static void picture(View v, String name) throws Exception {
        shadowOf(Looper.getMainLooper()).idle();
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        File dir = new File("build/screens");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private void playAndShoot(String name) throws Exception {
        Game g = seed(Level.MEDIUM);
        GameActivity a = open(Level.MEDIUM).get();
        for (int n = 0; n < 12; n++) {
            tapCell(a, blank(g, n));
            tapDigit(a, g.solutionAt(blank(g, n)));
        }
        a.findViewById(R.id.notes).performClick();
        for (int n = 20; n < 24; n++) {
            tapCell(a, blank(g, n));
            tapDigit(a, 2);
            tapDigit(a, 5);
            tapDigit(a, 9);
        }
        a.findViewById(R.id.notes).performClick();
        int wrong = blank(g, 40);
        tapCell(a, wrong);
        for (int p : Solver.PEERS[wrong]) if (g.isClue(p)) { tapDigit(a, g.value(p)); break; }
        tapCell(a, blank(g, 5));
        a.findViewById(R.id.notes).performClick();
        View board = a.findViewById(R.id.board);
        assertTrue("board is squeezed: " + board.getHeight(), Math.min(board.getWidth(), board.getHeight())
                >= 250 * a.getResources().getDisplayMetrics().density);
        ViewGroup pad = a.findViewById(R.id.pad);
        int[] at = new int[2];
        pad.getLocationInWindow(at);
        assertTrue("pad runs off screen", at[1] + pad.getHeight() <= a.getWindow().getDecorView().getHeight());
        picture(a.getWindow().getDecorView(), name);
    }

    private static int color(GameActivity a, int cell) {
        View v = ((ViewGroup) a.findViewById(R.id.board)).getChildAt(cell);
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        return b.getPixel(v.getWidth() / 8, v.getHeight() / 8);
    }

    private void completeARow(String name) throws Exception {
        Game g = seed(Level.EASY);
        GameActivity a = open(Level.EASY).get();
        int green = a.getColor(R.color.cell_complete), red = a.getColor(R.color.cell_conflict);
        int wrong = 80;
        while (g.isClue(wrong)) wrong--;
        tapCell(a, wrong);
        tapDigit(a, g.solutionAt(wrong) % 9 + 1);
        assertEquals(red, color(a, wrong));
        picture(a.getWindow().getDecorView(), name + "-wrong");
        for (int c = 0; c < 9; c++) {
            if (g.isClue(c)) continue;
            tapCell(a, c);
            tapDigit(a, g.solutionAt(c));
        }
        for (int c = 0; c < 9; c++) assertEquals(green, color(a, c));
        assertEquals(red, color(a, wrong));
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(900));
        assertEquals(green, color(a, 0));
        picture(a.getWindow().getDecorView(), name + "-row");
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
        for (int c = 0; c < 9; c++) assertNotEquals(green, color(a, c));
        assertEquals(red, color(a, wrong));
    }

    @Test public void wrongIsRedAndACompletedRowIsHighlightedForASecond() throws Exception {
        completeARow("mark");
    }

    @Test @Config(qualifiers = "w411dp-h891dp-night-xhdpi")
    public void marksInTheDark() throws Exception { completeARow("mark-dark"); }

    @Test public void undoEndsTheHighlight() {
        Game g = seed(Level.EASY);
        GameActivity a = open(Level.EASY).get();
        int last = -1;
        for (int c = 0; c < 9; c++) {
            if (g.isClue(c)) continue;
            tapCell(a, last = c);
            tapDigit(a, g.solutionAt(c));
        }
        int green = a.getColor(R.color.cell_complete);
        assertEquals(green, color(a, last));
        a.findViewById(R.id.undo).performClick();
        assertNotEquals(green, color(a, last));
    }

    @Test public void phone() throws Exception { playAndShoot("game"); }

    @Test @Config(qualifiers = "w411dp-h891dp-night-xhdpi")
    public void phoneDark() throws Exception { playAndShoot("game-dark"); }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi")
    public void smallPhone() throws Exception { playAndShoot("game-small"); }

    @Test @Config(qualifiers = "w740dp-h360dp-land-xhdpi")
    public void landscape() throws Exception { playAndShoot("game-land"); }

    @Test @Config(sdk = 26)
    public void oldestAndroid() throws Exception { playAndShoot("game-api26"); }

    @Test public void homeShowsProgressAndOpensALevel() throws Exception {
        Game g = seed(Level.EASY);
        g.elapsedMs = 201_000;
        g.enter(blank(g, 0), g.solutionAt(blank(g, 0)));
        new Store(context).save(g);
        MainActivity home = Robolectric.buildActivity(MainActivity.class).setup().get();
        ViewGroup levels = home.findViewById(R.id.levels);
        assertEquals("Continue: 2% done, 3:21",
                ((TextView) levels.getChildAt(2).findViewById(R.id.about)).getText().toString());
        picture(home.getWindow().getDecorView(), "home");
        levels.getChildAt(4).performClick();
        assertEquals("HARD", shadowOf(home).getNextStartedActivity().getStringExtra(GameActivity.LEVEL));
    }

    @Test public void solvingRecordsABestTimeAndOffersAnother() throws Exception {
        Game g = seed(Level.HARD);
        GameActivity a = open(Level.HARD).get();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(65));
        assertEquals("1:05", ((TextView) a.findViewById(R.id.timer)).getText().toString());
        solve(a, g);
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(d.isShowing());
        assertTrue(shadowOf(d).getMessage().toString().contains("best time"));
        Store store = new Store(context);
        assertEquals(1, store.wins(Level.HARD));
        assertEquals(65, store.best(Level.HARD) / 1000);

        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(store.game(Level.HARD).isSolved());
        assertFalse(store.game(Level.HARD).save().startsWith(g.save()));
    }

    @Test public void hintedWinIsNotABestTime() {
        seed(Level.EASY);
        GameActivity a = open(Level.EASY).get();
        for (int i = 0; i < 41; i++) a.findViewById(R.id.hint).performClick();
        assertTrue(ShadowAlertDialog.getLatestAlertDialog().isShowing());
        assertEquals(1, new Store(context).wins(Level.EASY));
        assertEquals(0, new Store(context).best(Level.EASY));
    }

    @Test public void leavingSavesEachLevelSeparately() {
        for (Level level : Level.values()) {
            Game g = seed(level);
            ActivityController<GameActivity> c = open(level);
            tapCell(c.get(), blank(g, 0));
            tapDigit(c.get(), g.solutionAt(blank(g, 0)));
            c.pause().stop().destroy();
        }
        for (Level level : Level.values()) {
            Game g = new Store(context).game(level);
            assertTrue(g.isStarted());
            assertTrue(g.percentDone() > 0);
        }
    }

    @Test public void rotatingKeepsTheGameAndDoesNotCountAWinTwice() {
        Game g = seed(Level.EASY);
        ActivityController<GameActivity> c = open(Level.EASY);
        tapCell(c.get(), blank(g, 0));
        tapDigit(c.get(), g.solutionAt(blank(g, 0)));
        c.recreate();
        assertEquals(1, new Store(context).game(Level.EASY).percentDone() > 0 ? 1 : 0);
        c.get().findViewById(R.id.undo).performClick();
        solve(c.get(), g);
        c.recreate();
        assertTrue(ShadowAlertDialog.getLatestAlertDialog().isShowing());
        assertEquals(1, new Store(context).wins(Level.EASY));
    }

    @Test public void newPuzzleAsksBeforeDiscardingProgress() {
        Game g = seed(Level.EASY);
        GameActivity a = open(Level.EASY).get();
        tapCell(a, blank(g, 0));
        tapDigit(a, g.solutionAt(blank(g, 0)));
        a.findViewById(R.id.new_game).performClick();
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertEquals("Start a new puzzle?", shadowOf(d).getTitle().toString());
        d.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        a.findViewById(R.id.undo).performClick();
        assertEquals(0, ((TextView) a.findViewById(R.id.level)).getText().toString().compareTo("Easy"));
    }

    @Test public void appCannotUseTheInternet() throws Exception {
        assertNull(context.getPackageManager().getPackageInfo(context.getPackageName(),
                PackageManager.GET_PERMISSIONS).requestedPermissions);
    }
}
