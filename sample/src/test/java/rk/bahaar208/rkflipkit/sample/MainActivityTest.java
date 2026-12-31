package rk.bahaar208.rkflipkit.sample;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.LooperMode;

import rk.bahaar208.rkflipkit.RKFlipView;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MainActivityTest {
    private void tap(View view, float x, float y) {
        long now = SystemClock.uptimeMillis();
        for (int action : new int[] {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent event = MotionEvent.obtain(now, now, action, x, y, 0);
            try {
                view.dispatchTouchEvent(event);
            } finally {
                event.recycle();
            }
        }
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test @LooperMode(LooperMode.Mode.PAUSED)
    public void centerStaysStillAndOnlyTheSelectedEdgesFlipTheDemo() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class)
                .setup().windowFocusChanged(true).get();
        RKFlipView card = activity.findViewById(R.id.card);
        card.setFlipDuration(0);
        float x = card.getWidth() / 2f;
        float y = card.getHeight() / 2f;
        assertTrue(x > 0 && y > 0);
        tap(card, x, y);
        assertFalse("The center must never flip the card", card.isFlipped());
        tap(card, x, 2);
        assertFalse(card.isFlipped());
        tap(card, 2, y);
        assertTrue(card.isFlipped());
        tap(card, x, y);
        assertTrue(card.isFlipped());
        tap(card, card.getWidth() - 2, y);
        assertFalse(card.isFlipped());
        activity.findViewById(R.id.vertical).performClick();
        tap(card, 2, y);
        assertFalse(card.isFlipped());
        tap(card, x, y);
        assertFalse(card.isFlipped());
        tap(card, x, 2);
        assertTrue(card.isFlipped());
        tap(card, x, card.getHeight() - 2);
        assertFalse(card.isFlipped());
    }

    @Test public void bothDemoCardsAreReadyWithTheRightNameBeforeTheFirstFlip() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        RKFlipView card = activity.findViewById(R.id.card);
        assertEquals("rk.bahaar208.rkflipkit", activity.getPackageName());
        assertEquals("rk.bahaar208.rkflipkit.RKFlipView", card.getClass().getName());
        assertEquals(2, card.getChildCount());
        assertEquals("RKFlipKit", activity.getString(R.string.app_name));

        card.measure(View.MeasureSpec.makeMeasureSpec(704, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        card.layout(0, 0, card.getMeasuredWidth(), card.getMeasuredHeight());
        for (int i = 0; i < 2; i++) {
            ImageView face = (ImageView) card.getChildAt(i);
            assertEquals(1098, face.getDrawable().getIntrinsicWidth());
            assertEquals(666, face.getDrawable().getIntrinsicHeight());
            assertEquals(427, face.getHeight(), 1);
            assertTrue(face.getContentDescription().toString().contains("RK- Bahaar"));
        }
        assertTrue(card.getChildAt(0).getContentDescription().toString().contains("08/20"));
        card.setFlipDuration(0);
        activity.findViewById(R.id.flip).performClick();
        assertTrue(card.isFlipped());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.back).getVisibility());
        card.performClick();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.front).getVisibility());
        assertEquals(View.INVISIBLE, activity.findViewById(R.id.back).getVisibility());
    }

    @Test @LooperMode(LooperMode.Mode.PAUSED)
    public void externalButtonRemainsActiveAndReversesEveryStyle() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class)
                .setup().windowFocusChanged(true).get();
        RKFlipView card = activity.findViewById(R.id.card);
        View button = activity.findViewById(R.id.flip);
        assertTrue(card.isAttachedToWindow());
        assertEquals(View.VISIBLE, card.getWindowVisibility());
        card.measure(View.MeasureSpec.makeMeasureSpec(704, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        card.layout(0, 0, card.getMeasuredWidth(), card.getMeasuredHeight());
        for (RKFlipView.FlipStyle style : RKFlipView.FlipStyle.values()) {
            card.setFlipStyle(style);
            boolean next = !card.isFlipped();
            assertTrue(button.performClick());
            assertTrue(card.isFlipping());
            assertFalse(card.isClickable());
            assertEquals(next, card.isFlipped());
            assertTrue(button.isEnabled());
            assertTrue(button.isClickable());
            assertEquals(1f, button.getAlpha(), 0f);
            assertFalse(card.performClick());
            assertTrue(button.performClick());
            assertEquals(!next, card.isFlipped());
            card.finishFlip();
            assertTrue(card.isClickable());
            assertTrue(button.isEnabled());
            assertTrue(button.isClickable());
        }
    }

    @Test public void allTwelveStyleButtonsSelectTheMatchingTransition() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        RKFlipView card = activity.findViewById(R.id.card);
        GridLayout grid = activity.findViewById(R.id.styles);
        assertEquals(12, grid.getChildCount());
        assertEquals(RKFlipView.FlipStyle.PAGE_TURN, card.getFlipStyle());
        for (RKFlipView.FlipStyle style : RKFlipView.FlipStyle.values()) {
            View button = grid.getChildAt(style.ordinal());
            button.performClick();
            assertEquals(style, card.getFlipStyle());
            assertTrue(button.isSelected());
            assertEquals(style == RKFlipView.FlipStyle.PAGE_TURN, card.getClipToOutline());
        }
    }
}
