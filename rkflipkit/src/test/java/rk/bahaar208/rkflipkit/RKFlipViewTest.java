package rk.bahaar208.rkflipkit;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
import android.os.Parcel;
import android.os.Parcelable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.RadioButton;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowChoreographer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
@LooperMode(LooperMode.Mode.PAUSED)
public class RKFlipViewTest {
    private Activity activity;
    private RKFlipView flip;
    private ImageView front;
    private RecyclerView back;

    @Before public void setup() {
        ShadowChoreographer.setPaused(true);
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16));
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        // Robolectric 4.14 can report a GONE window for an attached API 35 activity.
        flip = new RKFlipView(activity) {
            @Override public int getWindowVisibility() { return VISIBLE; }
        };
        front = new ImageView(activity);
        back = new RecyclerView(activity);
        flip.addView(front);
        flip.addView(back);
        // Keep the hit-test coordinates stable when the window relayouts between taps.
        activity.setContentView(flip, new ViewGroup.LayoutParams(500, 500));
        waitMs(80);
        assertTrue("Attached", flip.isAttachedToWindow());
        assertTrue("Shown", flip.isShown());
        assertTrue("Motion enabled", android.animation.ValueAnimator.areAnimatorsEnabled());
        layoutCard();
    }

    private void layoutCard() {
        int size = View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY);
        flip.measure(size, size);
        flip.layout(0, 0, 500, 500);
    }

    @Test public void bothFacesAreMeasuredAndReadyBeforeFirstFlip() {
        assertEquals(500, front.getWidth());
        assertEquals(500, back.getWidth());
        assertEquals(View.INVISIBLE, back.getVisibility());
        flip.setFlipped(true, false);
        assertEquals(View.INVISIBLE, front.getVisibility());
        assertEquals(View.VISIBLE, back.getVisibility());
        assertTrue(flip.isFlipped());
        assertFalse(flip.isFlipping());
    }

    private void waitMs(int millis) {
        // Advance simulated vsync one frame at a time. One large jump only
        // delivers the first frame when the choreographer is paused.
        while (millis > 0) {
            int step = Math.min(16, millis);
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(step));
            millis -= step;
        }
    }

    @Test public void animatesForwardAndBackWithoutChangingViewProperties() {
        front.setAlpha(0.72f);
        front.setScaleX(0.92f);
        back.setRotation(12f);
        List<Boolean> events = new ArrayList<>();
        flip.setOnFlipListener((v, b) -> events.add(b));
        flip.setFlipDuration(400);
        flip.showBack();
        waitMs(110);
        assertTrue(flip.isFlipping());
        assertTrue(flip.getFlipProgress() > 0 && flip.getFlipProgress() < .5f);
        waitMs(400);
        assertEquals(1f, flip.getFlipProgress(), 0f);
        flip.showFront();
        waitMs(500);
        assertEquals(0f, flip.getFlipProgress(), 0f);
        assertEquals(Arrays.asList(true, false), events);
        assertEquals(.72f, front.getAlpha(), .001f);
        assertEquals(.92f, front.getScaleX(), .001f);
        assertEquals(12f, back.getRotation(), .001f);
    }

    @Test public void reversingMidFlightDoesNotJumpOrFireSpuriousEvent() {
        List<Boolean> events = new ArrayList<>();
        flip.setOnFlipListener((v, b) -> events.add(b));
        flip.flip();
        waitMs(310);
        float before = flip.getFlipProgress();
        assertTrue(before > 0.5f && before < 1f);
        flip.flip();
        assertEquals(before, flip.getFlipProgress(), .02f);
        waitMs(80);
        assertTrue(flip.getFlipProgress() < before);
        waitMs(600);
        assertFalse(flip.isFlipped());
        assertFalse(flip.isFlipping());
        assertTrue(events.isEmpty());
        assertEquals(View.VISIBLE, front.getVisibility());
    }

    @Test public void theIncomingFaceIsReadyBeforeMotionAndNeverRehiddenMidTurn() {
        flip.setFlipStyle(RKFlipView.FlipStyle.FLIP_3D);
        flip.showBack();
        assertEquals(View.VISIBLE, back.getVisibility());
        waitMs(340);
        assertTrue(flip.getFlipProgress() > .5f);
        assertEquals(View.VISIBLE, front.getVisibility());
        flip.finishFlip();
        assertEquals(View.INVISIBLE, front.getVisibility());
        flip.showFront();
        assertEquals(View.VISIBLE, front.getVisibility());
        flip.setFlipped(false, false);
        assertEquals(View.INVISIBLE, back.getVisibility());
        assertEquals(View.LAYER_TYPE_NONE, front.getLayerType());
        assertEquals(View.LAYER_TYPE_NONE, back.getLayerType());
    }

    @Test public void firstDrawPreparationReleasesOnlyItsOwnLayer() {
        class IncomingView extends View {
            int builds;
            IncomingView() { super(activity); }
            @Override public boolean isHardwareAccelerated() { return true; }
            @Override public void buildLayer() { builds++; }
        }
        IncomingView incoming = new IncomingView();
        flip.removeView(back);
        flip.addView(incoming);
        int size = View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY);
        flip.measure(size, size);
        flip.layout(0, 0, 500, 500);
        flip.showBack();
        assertEquals(1, incoming.builds);
        assertEquals(View.LAYER_TYPE_HARDWARE, incoming.getLayerType());
        flip.setFlipped(false, false);
        assertEquals(View.LAYER_TYPE_NONE, incoming.getLayerType());

        incoming.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        flip.showBack();
        flip.finishFlip();
        assertEquals(1, incoming.builds);
        assertEquals(View.LAYER_TYPE_SOFTWARE, incoming.getLayerType());
    }

    @Test public void immediateRebindCancelsPreviousDestination() {
        flip.setFlipStyle(RKFlipView.FlipStyle.CUBE);
        flip.flip();
        waitMs(100);
        assertEquals(View.VISIBLE, front.getVisibility());
        assertEquals(View.VISIBLE, back.getVisibility());
        flip.setFlipped(false, false);
        waitMs(600);
        assertEquals(View.INVISIBLE, back.getVisibility());
        assertFalse(flip.isFlipping());
        assertFalse(flip.isFlipped());
    }

    @Test public void rapidRequestsSettleOnLastTarget() {
        for (int i = 0; i < 11; i++) flip.flip();
        waitMs(600);
        assertTrue(flip.isFlipped());
        assertFalse(flip.isFlipping());
        assertEquals(View.VISIBLE, back.getVisibility());
    }

    @Test public void autoFlipDoesNotStackTimersOrRunWhileHidden() {
        flip.setFlipDuration(0);
        flip.startAutoFlip(100);
        flip.startAutoFlip(150);
        waitMs(120);
        assertFalse(flip.isFlipped());
        waitMs(40);
        assertTrue(flip.isFlipped());
        flip.setVisibility(View.INVISIBLE);
        waitMs(200);
        assertTrue(flip.isFlipped());
        flip.setVisibility(View.VISIBLE);
        waitMs(160);
        assertFalse(flip.isFlipped());
        flip.stopAutoFlip();
        waitMs(160);
        assertFalse(flip.isFlipped());
    }

    @Test public void detachingStopsAnimationAndTimer() {
        flip.startAutoFlip(900);
        flip.flip();
        waitMs(40);
        ((ViewGroup) flip.getParent()).removeView(flip);
        assertFalse(flip.isFlipping());
        assertEquals(1f, flip.getFlipProgress(), 0f);
        waitMs(950);
        assertTrue(flip.isFlipped());
    }

    @Test public void parcelRestoresTheDestinationWithoutReplayingAnimation() {
        flip.flip();
        waitMs(40);
        Parcelable state = flip.onSaveInstanceState();
        Parcel parcel = Parcel.obtain();
        try {
            state.writeToParcel(parcel, 0);
            parcel.setDataPosition(0);
            flip.setFlipped(false, false);
            flip.onRestoreInstanceState(RKFlipView.SavedState.CREATOR.createFromParcel(parcel));
        } finally {
            parcel.recycle();
        }
        assertTrue(flip.isFlipped());
        assertFalse(flip.isFlipping());
        assertEquals(View.VISIBLE, back.getVisibility());
    }

    @Test public void tapsDuringMotionAreDiscardedEvenIfReleasedAfterLanding() {
        List<Boolean> clicks = new ArrayList<>();
        flip.setOnClickListener(v -> {
            clicks.add(flip.isFlipped());
            flip.flip();
        });
        assertTrue(flip.performClick());
        waitMs(100);
        assertTrue(flip.isFlipping());
        assertFalse(flip.isClickable());
        assertFalse(flip.performClick());
        assertFalse(flip.callOnClick());
        touch(MotionEvent.ACTION_DOWN, 250);
        touch(MotionEvent.ACTION_UP, 250);
        waitMs(40);
        touch(MotionEvent.ACTION_DOWN, 250);
        waitMs(550);
        touch(MotionEvent.ACTION_UP, 250);
        waitMs(40);
        assertTrue(flip.isFlipped());
        assertFalse(flip.isFlipping());
        assertTrue(flip.isClickable());
        assertEquals(Arrays.asList(false), clicks);
        assertTrue(flip.performClick());
        assertEquals(Arrays.asList(false, true), clicks);
        assertFalse(flip.isFlipped());
    }

    @Test public void autoFlipLocksEdgeTapsAndBothFaces() {
        flip.setFlipOnTouch(true);
        List<Boolean> states = new ArrayList<>();
        flip.setOnFlipStateChangeListener((v, running) -> states.add(running));
        List<Integer> touches = new ArrayList<>();
        View.OnTouchListener listener = (v, event) -> {
            touches.add(event.getActionMasked());
            return false;
        };
        flip.setOnTouchListener(listener);
        front.setOnTouchListener(listener);
        back.setOnTouchListener(listener);
        flip.startAutoFlip(100);
        waitMs(150);
        flip.stopAutoFlip();
        assertTrue(flip.isFlipping());
        touch(MotionEvent.ACTION_DOWN, 2);
        touch(MotionEvent.ACTION_UP, 2);
        waitMs(600);
        assertTrue(touches.isEmpty());
        assertEquals(Arrays.asList(true, false), states);
        assertTrue(flip.isFlipped());
        assertFalse(flip.isFlipping());
        assertTrue(flip.performClick());
        assertFalse(flip.isFlipped());
    }

    @Test public void controlsUnlockOnRebindAndDetachEvenWhenTheFaceDoesNotChange() {
        List<Boolean> states = new ArrayList<>();
        flip.setOnFlipStateChangeListener((v, running) -> {
            assertEquals(v.isFlipping(), running);
            states.add(running);
        });
        flip.setFlipOnTouch(true);
        flip.showBack();
        waitMs(70);
        flip.setFlipped(false, false);
        assertTrue(flip.isClickable());
        flip.showBack();
        waitMs(60);
        flip.showFront();
        ((ViewGroup) flip.getParent()).removeView(flip);
        assertTrue(flip.isClickable());
        assertEquals(Arrays.asList(true, false, true, false), states);
    }

    @Test public void centerButtonAndRecyclerViewRowReceiveClicksWithoutFlipping() {
        flip.setFlipDuration(0);
        flip.setFlipOnTouch(true);
        List<String> clicks = new ArrayList<>();
        FrameLayout face = new FrameLayout(activity);
        Button center = new Button(activity);
        center.setOnClickListener(v -> clicks.add("button"));
        face.addView(center, new FrameLayout.LayoutParams(180, 80, Gravity.CENTER));
        flip.removeView(front);
        flip.addView(face, 0);
        addRows(clicks);
        layoutCard();
        tap(250, 250);
        assertEquals(Arrays.asList("button"), clicks);
        assertFalse(flip.isFlipped());
        tap(3, 250);
        assertTrue(flip.isFlipped());
        tap(250, 250);
        assertEquals(Arrays.asList("button", "row 2"), clicks);
        assertTrue(flip.isFlipped());
    }

    private void addRows(List<String> clicks) {
        back.setLayoutManager(new LinearLayoutManager(activity));
        back.setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
                Button row = new Button(parent.getContext());
                row.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 100));
                return new RecyclerView.ViewHolder(row) {};
            }
            @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
                holder.itemView.setOnClickListener(v -> clicks.add("row " + position));
            }
            @Override public int getItemCount() { return 10; }
        });
    }

    @Test public void controlsOwnEdgesAndOnlyTheLandedFaceAcceptsTaps() {
        List<String> clicks = new ArrayList<>();
        Button button = new Button(activity);
        button.setOnClickListener(v -> clicks.add("button"));
        CheckBox check = new CheckBox(activity);
        RadioButton radio = new RadioButton(activity);
        Button disabled = new Button(activity);
        disabled.setEnabled(false);
        FrameLayout controls = new FrameLayout(activity);
        controls.addView(button, new FrameLayout.LayoutParams(500, 100, Gravity.TOP));
        controls.addView(check, new FrameLayout.LayoutParams(160, 100, Gravity.LEFT | Gravity.CENTER_VERTICAL));
        controls.addView(radio, new FrameLayout.LayoutParams(160, 100, Gravity.RIGHT | Gravity.CENTER_VERTICAL));
        controls.addView(disabled, new FrameLayout.LayoutParams(500, 100, Gravity.BOTTOM));
        flip.removeView(front);
        flip.addView(controls, 0);
        addRows(clicks);
        flip.setFlipOnTouch(true);
        layoutCard();

        tap(3, 250);
        tap(497, 250);
        assertTrue(check.isChecked());
        assertTrue(radio.isChecked());
        assertFalse(flip.isFlipped());
        check.setChecked(false);
        radio.setChecked(false);
        flip.setFlipDirection(RKFlipView.FlipDirection.VERTICAL);
        tap(250, 3);
        assertEquals(Arrays.asList("button"), clicks);
        assertFalse(flip.isFlipped());
        flip.setFlipDuration(800);
        flip.flip();
        tap(250, 3);
        tap(3, 250);
        tap(497, 250);
        waitMs(380);
        tap(250, 497);
        assertTrue(flip.isFlipping());
        assertFalse(check.isChecked());
        assertFalse(radio.isChecked());
        assertEquals(Arrays.asList("button"), clicks);
        waitMs(400);
        assertFalse(flip.isFlipping());
        assertTrue(flip.isFlipped());
        tap(250, 497);
        assertEquals(Arrays.asList("button", "row 4"), clicks);
        assertTrue(flip.isFlipped());
        flip.showFront();
        tap(250, 497);
        flip.finishFlip();
        tap(3, 250);
        tap(497, 250);
        tap(250, 3);
        assertTrue(check.isChecked());
        assertTrue(radio.isChecked());
        assertFalse(disabled.isEnabled());
        assertEquals(Arrays.asList("button", "row 4", "button"), clicks);
    }

    @Test public void fullyClickableRecyclerRowsWinAtBothEdges() {
        List<String> clicks = new ArrayList<>();
        addRows(clicks);
        layoutCard();
        flip.setFlipOnTouch(true);
        flip.setFlipped(true, false);
        tap(2, 250);
        tap(498, 250);
        assertEquals(Arrays.asList("row 2", "row 2"), clicks);
        assertTrue(flip.isFlipped());
        assertFalse(flip.isFlipping());
    }

    @Test public void externalFlipCancelsHeldChildEvenWhenInterceptionIsDisallowed() {
        List<Integer> actions = new ArrayList<>();
        front.setOnClickListener(v -> fail("Interrupted tap reached the old face"));
        front.setOnTouchListener((v, event) -> {
            actions.add(event.getActionMasked());
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                v.getParent().requestDisallowInterceptTouchEvent(true);
            }
            return false;
        });
        flip.setFlipOnTouch(true);
        touch(MotionEvent.ACTION_DOWN, 2);
        flip.flip();
        assertEquals(Arrays.asList(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_CANCEL), actions);
        assertFalse(front.isPressed());
        flip.flip();
        flip.finishFlip();
        touch(MotionEvent.ACTION_UP, 2);
        waitMs(60);
        assertFalse(flip.isFlipped());
        assertFalse(flip.isFlipping());
    }

    @Test public void pressStartedDuringAnimationCannotClickAnIncomingRow() {
        List<String> clicks = new ArrayList<>();
        addRows(clicks);
        layoutCard();
        flip.flip();
        touch(MotionEvent.ACTION_DOWN, 250);
        waitMs(600);
        touch(MotionEvent.ACTION_UP, 250);
        waitMs(50);
        assertTrue(clicks.isEmpty());
        tap(250, 250);
        assertEquals(Arrays.asList("row 2"), clicks);
    }

    @Test public void accessibilityAndKeyActionsAreBlockedOnlyWhileTurning() {
        front.setFocusableInTouchMode(true);
        assertTrue(front.requestFocus());
        front.setPressed(true);
        flip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        flip.flip();
        assertFalse(front.isPressed());
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,
                flip.getImportantForAccessibility());
        assertTrue(flip.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER)));
        assertTrue(flip.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER)));
        flip.setFlipped(false, false);
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES, flip.getImportantForAccessibility());
        flip.flip();
        waitMs(600);
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES, flip.getImportantForAccessibility());
    }

    @Test public void disablingEdgeFlipsStillAllowsChildTapsAndBlocksThemDuringMotion() {
        flip.setFlipOnTouch(true);
        flip.setFlipOnTouch(false);
        tap(2, 250);
        assertFalse(flip.isFlipping());
        assertFalse(flip.isFlipped());
        List<View> clicks = new ArrayList<>();
        front.setOnClickListener(clicks::add);
        tap(2, 250);
        flip.flip();
        tap(2, 250);
        flip.setFlipped(false, false);
        tap(2, 250);
        assertEquals(Arrays.asList(front, front), clicks);
    }

    @Test public void childClickAtAnEdgeHasPriorityOverTheParentFlip() {
        flip.setFlipDuration(0);
        flip.setFlipOnTouch(true);
        List<View> clicks = new ArrayList<>();
        front.setOnClickListener(clicks::add);
        touch(MotionEvent.ACTION_DOWN, 3);
        touch(MotionEvent.ACTION_UP, 3);
        waitMs(40);
        assertEquals(Arrays.asList(front), clicks);
        assertFalse(flip.isFlipped());
    }

    @Test public void tinyCardsStillLeaveRoomForTheCenter() {
        flip.setFlipDuration(0);
        flip.setFlipOnTouch(true);
        flip.layout(0, 0, 32, 500);
        touch(MotionEvent.ACTION_DOWN, 16);
        touch(MotionEvent.ACTION_UP, 16);
        waitMs(40);
        assertFalse(flip.isFlipped());
        touch(MotionEvent.ACTION_DOWN, 2);
        touch(MotionEvent.ACTION_UP, 2);
        waitMs(40);
        assertTrue(flip.isFlipped());
    }

    @Test public void draggingFromAnEdgeIntoTheCenterDoesNotFlip() {
        flip.setFlipDuration(0);
        flip.setFlipOnTouch(true);
        touch(MotionEvent.ACTION_DOWN, 3);
        touch(MotionEvent.ACTION_MOVE, 250);
        touch(MotionEvent.ACTION_UP, 250);
        waitMs(40);
        assertFalse(flip.isFlipped());
        touch(MotionEvent.ACTION_DOWN, 3);
        touch(MotionEvent.ACTION_UP, 3);
        waitMs(40);
        assertTrue(flip.isFlipped());
    }

    @Test public void edgeTapWaitsForReleaseAndHonorsCancellation() {
        flip.setFlipDuration(0);
        flip.setFlipOnTouch(true);
        touch(MotionEvent.ACTION_DOWN, 3);
        assertFalse(flip.isFlipped());
        touch(MotionEvent.ACTION_CANCEL, 3);
        assertFalse(flip.isFlipped());
        touch(MotionEvent.ACTION_DOWN, 250);
        touch(MotionEvent.ACTION_UP, 250);
        waitMs(50);
        assertFalse(flip.isFlipped());
        touch(MotionEvent.ACTION_DOWN, 3);
        touch(MotionEvent.ACTION_UP, 3);
        waitMs(50);
        assertTrue(flip.isFlipped());
    }

    private void touch(int action, float x) {
        touch(action, x, 250f);
    }

    private void tap(float x, float y) {
        assertEquals(500, flip.getWidth());
        assertEquals(500, flip.getHeight());
        touch(MotionEvent.ACTION_DOWN, x, y);
        touch(MotionEvent.ACTION_UP, x, y);
        waitMs(40);
    }

    private void touch(int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(0, 0, action, x, y, 0);
        try {
            flip.dispatchTouchEvent(event);
        } finally {
            event.recycle();
        }
    }

    @Test public void xmlStyleNamesSelectAllTransitionsInTheirPublishedOrder() {
        String[] names = {"flip_2d", "flip_3d", "zoom_3d", "hinge", "spin", "slide", "cube",
                "reveal", "page_turn", "blinds", "iris", "deck"};
        assertEquals(names.length, RKFlipView.FlipStyle.values().length);
        for (int i = 0; i < names.length; i++) {
            RKFlipView view = new RKFlipView(activity, Robolectric.buildAttributeSet()
                    .addAttribute(R.attr.flipStyle, names[i]).build());
            assertEquals(names[i], RKFlipView.FlipStyle.values()[i], view.getFlipStyle());
        }
    }

    @Test public void rejectsInvalidSetup() {
        assertThrows(IllegalStateException.class, () -> new RKFlipView(activity).flip());
        assertThrows(IllegalStateException.class, () -> flip.addView(new View(activity)));
        assertThrows(IllegalArgumentException.class, () -> flip.setFlipDuration(-1));
        assertThrows(IllegalArgumentException.class, () -> flip.startAutoFlip(0));
    }
}
