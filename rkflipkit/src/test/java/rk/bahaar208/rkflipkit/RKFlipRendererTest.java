package rk.bahaar208.rkflipkit;

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import rk.bahaar208.rkflipkit.RKFlipView.FlipDirection;
import rk.bahaar208.rkflipkit.RKFlipView.FlipStyle;

/** Exercise Android's native rasterizer on a non-square card for both axes. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RKFlipRendererTest {
    private static final int WIDTH = 120;
    private static final int HEIGHT = 80;

    private static boolean showsBoth(FlipStyle style) {
        switch (style) {
            case SLIDE: case CUBE: case REVEAL: case PAGE_TURN: case BLINDS: case IRIS: case DECK:
                return true;
            default:
                return false;
        }
    }

    private Bitmap render(FlipStyle style, FlipDirection axis, boolean reverse, float progress) {
        RKFlipRenderer renderer = new RKFlipRenderer();
        renderer.prepare(style);
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint();
        for (boolean front : new boolean[] {true, false}) {
            int save = canvas.save();
            if (renderer.apply(canvas, WIDTH, HEIGHT, progress, front, style, axis, reverse)) {
                paint.setColor(front ? Color.RED : Color.BLUE);
                canvas.drawRect(0, 0, WIDTH, HEIGHT, paint);
            }
            canvas.restoreToCount(save);
        }
        if (style == FlipStyle.PAGE_TURN) {
            int count = canvas.getSaveCount();
            renderer.drawPageFold(canvas, WIDTH, HEIGHT, progress, axis, reverse);
            assertEquals(count, canvas.getSaveCount());
        }
        return bitmap;
    }

    private int[] pixels(Bitmap frame) {
        int[] data = new int[WIDTH * HEIGHT];
        frame.getPixels(data, 0, WIDTH, 0, 0, WIDTH, HEIGHT);
        return data;
    }

    @Test public void pageLiftsAtTheCorrectCornerAndLightingDisappearsAtRest() {
        for (FlipDirection axis : FlipDirection.values()) {
            for (boolean reverse : new boolean[] {true, false}) {
                Bitmap page = render(FlipStyle.PAGE_TURN, axis, reverse, .25f);
                int x = reverse && axis == FlipDirection.HORIZONTAL ? 2 : WIDTH - 3;
                int y = reverse && axis == FlipDirection.VERTICAL ? 2 : HEIGHT - 3;
                assertEquals(Color.BLUE, page.getPixel(x, y));
                assertEquals(Color.RED, page.getPixel(WIDTH - 1 - x, HEIGHT - 1 - y));
                int lit = 0;
                int shaded = 0;
                for (int color : pixels(page)) {
                    if (Color.green(color) > 200) lit++;
                    // The blue face darkens under the slightly tinted shadow.
                    if (Color.red(color) < 10 && Color.blue(color) >= 100
                            && Color.blue(color) < 240) shaded++;
                }
                assertTrue(lit > 20);
                assertTrue(shaded > 20);
                for (float end : new float[] {0f, 1f}) {
                    Bitmap resting = render(FlipStyle.PAGE_TURN, axis, reverse, end);
                    assertEquals(end == 0f ? Color.RED : Color.BLUE, resting.getPixel(x, y));
                }
            }
        }
    }

    @Test public void masksKeepOpaqueFacesCoveredAndRevealMoreAsProgressIncreases() {
        for (FlipStyle style : new FlipStyle[] {FlipStyle.PAGE_TURN, FlipStyle.IRIS, FlipStyle.BLINDS}) {
            for (FlipDirection axis : FlipDirection.values()) {
                for (boolean reverse : new boolean[] {true, false}) {
                    int previous = 0;
                    for (float progress : new float[] {.2f, .4f, .6f, .8f}) {
                        Bitmap frame = render(style, axis, reverse, progress);
                        int incoming = 0;
                        int gaps = 0;
                        for (int color : pixels(frame)) {
                            if (color == Color.BLUE) incoming++;
                            if (Color.alpha(color) == 0) gaps++;
                        }
                        assertEquals(style.name(), 0, gaps);
                        assertTrue(style.name(), incoming > previous);
                        previous = incoming;
                    }
                }
            }
        }
    }

    @Test public void deckFitsBothCardsAtCrossover() {
        for (FlipDirection axis : FlipDirection.values()) {
            for (boolean reverse : new boolean[] {false, true}) {
                Bitmap frame = render(FlipStyle.DECK, axis, reverse, 0.5f);
                for (int x = 0; x < WIDTH; x++) {
                    assertEquals(Color.TRANSPARENT, frame.getPixel(x, 0));
                    assertEquals(Color.TRANSPARENT, frame.getPixel(x, HEIGHT - 1));
                }
                for (int y = 0; y < HEIGHT; y++) {
                    assertEquals(Color.TRANSPARENT, frame.getPixel(0, y));
                    assertEquals(Color.TRANSPARENT, frame.getPixel(WIDTH - 1, y));
                }
            }
        }
    }

    @Test public void oneFaceStillDrawsAtTheExactMidpoint() {
        RKFlipRenderer renderer = new RKFlipRenderer();
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint();
        paint.setColor(Color.BLUE);
        for (FlipStyle style : FlipStyle.values()) {
            for (FlipDirection direction : FlipDirection.values()) {
                for (boolean reverse : new boolean[] {false, true}) {
                    bitmap.eraseColor(Color.TRANSPARENT);
                    int drawn = 0;
                    for (boolean front : new boolean[] {true, false}) {
                        int save = canvas.save();
                        if (renderer.apply(canvas, WIDTH, HEIGHT, 0.5f, front, style,
                                direction, reverse)) {
                            canvas.drawRect(0, 0, WIDTH, HEIGHT, paint);
                            drawn++;
                        }
                        canvas.restoreToCount(save);
                    }
                    String id = style + "/" + direction + " reverse=" + reverse;
                    assertEquals(id, showsBoth(style) ? 2 : 1, drawn);
                    int pixels = 0;
                    for (int y = 0; y < HEIGHT; y++) {
                        for (int x = 0; x < WIDTH; x++) {
                            if (bitmap.getPixel(x, y) != Color.TRANSPARENT) pixels++;
                        }
                    }
                    assertTrue(id, pixels > 0);
                }
            }
        }
    }

    @Test public void everyTransformDrawsBothWaysWithCorrectEndpoints() {
        RKFlipRenderer renderer = new RKFlipRenderer();
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint();
        for (FlipStyle style : FlipStyle.values()) {
            for (FlipDirection direction : FlipDirection.values()) {
                for (boolean reverse : new boolean[] {false, true}) {
                    for (float position : new float[] {0f, .25f, .5f, .75f, 1f}) {
                        bitmap.eraseColor(Color.TRANSPARENT);
                        for (boolean front : new boolean[] {true, false}) {
                            int save = canvas.save();
                            if (renderer.apply(canvas, WIDTH, HEIGHT, position, front, style,
                                    direction, reverse)) {
                                paint.setColor(front ? Color.RED : Color.BLUE);
                                canvas.drawRect(0, 0, WIDTH, HEIGHT, paint);
                            }
                            canvas.restoreToCount(save);
                        }
                        int reds = 0;
                        int blues = 0;
                        for (int y = 0; y < HEIGHT; y += 4) {
                            for (int x = 0; x < WIDTH; x += 4) {
                                int pixel = bitmap.getPixel(x, y);
                                if (pixel == Color.RED) reds++;
                                if (pixel == Color.BLUE) blues++;
                            }
                        }
                        String id = style + "/" + direction + " reverse=" + reverse + " p=" + position;
                        if (position == 0f) assertEquals(id, WIDTH * HEIGHT / 16, reds);
                        if (position == 1f) assertEquals(id, WIDTH * HEIGHT / 16, blues);
                        if (position < .5f) assertTrue(id, reds > 0);
                        if (position > .5f) assertTrue(id, blues > 0);
                        if (position == .5f && showsBoth(style)) {
                            assertTrue(id, reds > 0 && blues > 0);
                        }
                    }
                }
            }
        }
    }
}
