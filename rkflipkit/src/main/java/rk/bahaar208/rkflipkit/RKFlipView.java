package rk.bahaar208.rkflipkit;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.os.Build;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;

import java.util.Objects;

/**
 * Flips between two child views. The first child is the front and the second is the back.
 * Each side can hold a single view or a whole layout.
 *
 * <p>During a flip, both sides ignore taps. Each control keeps its enabled state.
 * Call this view's methods on the UI thread.
 */
public class RKFlipView extends FrameLayout {
    public enum FlipDirection { HORIZONTAL, VERTICAL }

    // Keep this order in sync with the flipStyle values in attrs.xml.
    public enum FlipStyle {
        FLIP_2D, FLIP_3D, ZOOM_3D, HINGE, SPIN, SLIDE, CUBE, REVEAL,
        PAGE_TURN, BLINDS, IRIS, DECK
    }

    /** Called when the visible side changes, even if the switch was instant. */
    public interface OnFlipListener {
        void onFlipped(RKFlipView view, boolean showingBack);
    }

    /** Reports when a flip starts and ends, even if it reverses back to the same side. */
    public interface OnFlipStateChangeListener {
        void onFlipStateChanged(RKFlipView view, boolean running);
    }

    private final RKFlipRenderer renderer = new RKFlipRenderer();
    private final ValueAnimator clock = ValueAnimator.ofFloat(0f, 1f);
    private final Runnable autoFlip = this::runAutoFlip;
    private final float edgeWidth;
    private final int touchSlop;
    private float edgeDownX;
    private float edgeDownY;
    private int pressedEdge;
    private FlipDirection direction = FlipDirection.HORIZONTAL;
    private FlipStyle style = FlipStyle.FLIP_2D;
    private int duration = 500;
    private boolean reverse;
    private boolean flipOnTouch;
    // Reversing a flip changes the target right away. The visible side settles later.
    private boolean targetBack;
    private boolean settledBack;
    private boolean animating;
    private boolean touching;
    private int accessibilityBeforeFlip;
    private boolean attached;
    private long autoInterval;
    // Skip the temporary hardware layer for large views to limit GPU memory use.
    private static final long MAX_LAYER_PIXELS = 1024L * 1024L;
    private final boolean[] drawn = new boolean[2];
    private View temporaryLayer;
    private float progress;
    private OnFlipListener listener;
    private OnFlipStateChangeListener stateListener;

    public RKFlipView(Context context) {
        this(context, null);
    }

    public RKFlipView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public RKFlipView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        edgeWidth = 20f * getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.RKFlipView, defStyleAttr, 0);
        try {
            direction = FlipDirection.values()[a.getInt(R.styleable.RKFlipView_flipDirection, 0)];
            style = FlipStyle.values()[a.getInt(R.styleable.RKFlipView_flipStyle, 0)];
            renderer.prepare(style);
            setFlipDuration(a.getInt(R.styleable.RKFlipView_flipDuration, duration));
            reverse = a.getBoolean(R.styleable.RKFlipView_flipReverse, false);
            setFlipOnTouch(a.getBoolean(R.styleable.RKFlipView_flipOnTouch, false));
            targetBack = settledBack = a.getBoolean(R.styleable.RKFlipView_flipShowBack, false);
            progress = targetBack ? 1f : 0f;
            autoInterval = Math.max(0, a.getInt(R.styleable.RKFlipView_flipAutoInterval, 0));
        } finally {
            a.recycle();
        }
        clock.setInterpolator(new AccelerateDecelerateInterpolator());
        clock.addUpdateListener(animation -> {
            if (!animating) return;
            progress = animation.getAnimatedFraction();
            invalidate();
        });
        clock.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (animating) settle(true);
            }
        });
    }

    @Override public void addView(View child, int index, ViewGroup.LayoutParams params) {
        if (getChildCount() >= 2) {
            throw new IllegalStateException("RKFlipView accepts only a front and a back child");
        }
        super.addView(child, index, params);
        drawn[0] = drawn[1] = false;
        updateFaces();
        if (getChildCount() == 2) scheduleAutoFlip();
    }

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        requireFaces();
        updateFaces();
    }

    private void requireFaces() {
        if (getChildCount() != 2) {
            throw new IllegalStateException("Add two direct children to RKFlipView: front, then back");
        }
    }

    // INVISIBLE keeps the hidden side measured and ready for the next flip.
    private void updateFaces() {
        if (getChildCount() != 2) return;
        // Let the renderer switch sides halfway through without triggering a layout pass.
        setVisible(getChildAt(0), animating || !settledBack);
        setVisible(getChildAt(1), animating || settledBack);
    }

    private static void setVisible(View view, boolean visible) {
        int visibility = visible ? VISIBLE : INVISIBLE;
        if (view.getVisibility() != visibility) view.setVisibility(visibility);
    }

    private void prepareIncomingFace() {
        int index = targetBack ? 1 : 0;
        View child = getChildAt(index);
        if (drawn[index] || !child.isHardwareAccelerated() || !child.isAttachedToWindow()
                || child.getLayerType() != LAYER_TYPE_NONE || !child.isLaidOut()
                || child.getWidth() <= 0 || child.getHeight() <= 0
                || (long) child.getWidth() * child.getHeight() > MAX_LAYER_PIXELS) return;
        // Prepare the incoming side now so its first draw does not interrupt the animation.
        temporaryLayer = child;
        child.setLayerType(LAYER_TYPE_HARDWARE, null);
        child.buildLayer();
    }

    private void releaseIncomingFace() {
        if (temporaryLayer != null && temporaryLayer.getLayerType() == LAYER_TYPE_HARDWARE) {
            temporaryLayer.setLayerType(LAYER_TYPE_NONE, null);
        }
        temporaryLayer = null;
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (animating && style == FlipStyle.PAGE_TURN && getChildCount() == 2) {
            renderer.drawPageFold(canvas, getWidth(), getHeight(), progress, direction, reverse);
        }
    }

    @Override protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        if (getChildCount() != 2) return super.drawChild(canvas, child, drawingTime);
        int index = child == getChildAt(0) ? 0 : 1;
        if (!animating) {
            drawn[index] = true;
            return super.drawChild(canvas, child, drawingTime);
        }
        int save = canvas.save();
        try {
            canvas.clipRect(0, 0, getWidth(), getHeight());
            if (!renderer.apply(canvas, getWidth(), getHeight(), progress,
                    index == 0, style, direction, reverse)) return false;
            drawn[index] = true;
            return super.drawChild(canvas, child, drawingTime);
        } finally {
            canvas.restoreToCount(save);
        }
    }

    /** Flips to the other side. Call again during a flip to reverse it from its current position. */
    public void flip() { setFlipped(!targetBack, true); }
    public void showFront() { setFlipped(false, true); }
    public void showBack() { setFlipped(true, true); }

    /** Returns true if the back is selected, even while the card is still turning. */
    public boolean isFlipped() { return targetBack; }
    public boolean isFlipping() { return animating; }
    /** Returns the current position, from 0 at the front to 1 at the back. */
    public float getFlipProgress() { return progress; }

    /**
     * Selects which side to show. When binding a recycled row, pass {@code false}
     * for {@code animate} so the previous item's state disappears immediately.
     */
    public void setFlipped(boolean showBack, boolean animate) {
        requireFaces();
        if (animate && targetBack == showBack) return;
        removeCallbacks(autoFlip);
        targetBack = showBack;
        if (!animating && settledBack != targetBack) cancelFaceInput();
        if (!animate || !canAnimateFlip()) {
            settle(true);
        } else if (animating) {
            clock.reverse();
        } else {
            beginFlip();
        }
    }

    private boolean canAnimateFlip() {
        return duration > 0 && canPlay() && isLaidOut()
                && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
    }

    private void beginFlip() {
        animating = true;
        accessibilityBeforeFlip = getImportantForAccessibility();
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        updateFaces();
        prepareIncomingFace();
        clock.setDuration(duration);
        if (targetBack) clock.start();
        else clock.reverse();
        if (animating && stateListener != null) stateListener.onFlipStateChanged(this, true);
    }

    /** Finishes the current flip immediately at its target side. */
    public void finishFlip() {
        if (animating) settle(true);
    }

    private void settle(boolean notify) {
        // cancel() also calls onAnimationEnd(). Clear the flag first to avoid settling twice.
        boolean wasAnimating = animating;
        animating = false;
        if (wasAnimating && clock.isStarted()) clock.cancel();
        releaseIncomingFace();
        boolean changed = settledBack != targetBack;
        settledBack = targetBack;
        progress = targetBack ? 1f : 0f;
        updateFaces();
        if (wasAnimating) setImportantForAccessibility(accessibilityBeforeFlip);
        invalidate();
        scheduleAutoFlip();
        boolean back = settledBack;
        if (wasAnimating && stateListener != null) stateListener.onFlipStateChanged(this, false);
        if (notify && changed && listener != null) listener.onFlipped(this, back);
    }

    public void setOnFlipListener(OnFlipListener listener) { this.listener = listener; }

    public void setOnFlipStateChangeListener(OnFlipStateChangeListener listener) {
        stateListener = listener;
    }

    public FlipStyle getFlipStyle() { return style; }
    public void setFlipStyle(FlipStyle style) {
        this.style = Objects.requireNonNull(style, "style");
        renderer.prepare(style);
        updateFaces();
        invalidate();
    }

    public FlipDirection getFlipDirection() { return direction; }
    public void setFlipDirection(FlipDirection direction) {
        this.direction = Objects.requireNonNull(direction, "direction");
        invalidate();
    }

    public boolean isFlipReverse() { return reverse; }
    public void setFlipReverse(boolean reverse) {
        this.reverse = reverse;
        invalidate();
    }

    public int getFlipDuration() { return duration; }
    /** Sets the duration of a full flip in milliseconds. Zero finishes any current flip immediately. */
    public void setFlipDuration(int duration) {
        if (duration < 0) throw new IllegalArgumentException("Duration must be non-negative");
        this.duration = duration;
        if (duration == 0) finishFlip();
    }

    public boolean isFlipOnTouch() { return flipOnTouch; }
    /**
     * Enables or disables flipping when the user taps an edge.
     * Horizontal flips use the left and right edges. Vertical flips use the top and bottom.
     * A button or list item at the edge gets the tap first.
     */
    public void setFlipOnTouch(boolean enabled) {
        if (flipOnTouch == enabled) return;
        flipOnTouch = enabled;
        setClickable(enabled || hasOnClickListeners());
    }

    // Cancel a held press even if a scrolling child has blocked touch interception.
    private void cancelFaceInput() {
        cancelPendingInputEvents();
        // A key press can leave the focused button looking pressed.
        View focused = findFocus();
        if (focused != null && focused.isPressed()) focused.setPressed(false);
        if (!touching) return;
        touching = false;
        long now = SystemClock.uptimeMillis();
        MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0, 0, 0);
        try {
            super.dispatchTouchEvent(cancel);
        } finally {
            cancel.recycle();
        }
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        // A finger held through the flip must lift and tap again.
        // Otherwise, the release could click a control on the new side.
        if (animating) return true;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            touching = true;
            removeCallbacks(autoFlip);
        }
        if (!touching) return true;
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            touching = false;
        }

        boolean handled = super.dispatchTouchEvent(event);
        if (action == MotionEvent.ACTION_DOWN && !handled) touching = false;
        if (!touching) scheduleAutoFlip();
        return handled;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        if (animating && (key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_NUMPAD_ENTER
                || key == KeyEvent.KEYCODE_SPACE || key == KeyEvent.KEYCODE_DPAD_CENTER
                || key == KeyEvent.KEYCODE_BUTTON_A)) return true;
        return super.dispatchKeyEvent(event);
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        return animating || super.dispatchGenericMotionEvent(event);
    }

    // Leave at least the middle half of the card free of edge taps.
    private int edgeAt(MotionEvent event) {
        boolean horizontal = direction == FlipDirection.HORIZONTAL;
        float pos = horizontal ? event.getX() : event.getY();
        float size = horizontal ? getWidth() : getHeight();
        float band = Math.min(edgeWidth, size * 0.25f);
        if (size <= 0 || pos < 0 || pos >= size) return 0;
        if (pos <= band) return -1;
        if (pos >= size - band) return 1;
        return 0;
    }

    // Only handle edge taps that the children leave unclaimed.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!flipOnTouch) return super.onTouchEvent(event);
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            pressedEdge = edgeAt(event);
            if (pressedEdge == 0) return false;
            edgeDownX = event.getX();
            edgeDownY = event.getY();
        } else if (action == MotionEvent.ACTION_CANCEL) {
            pressedEdge = 0;
        } else if (pressedEdge == 0) {
            return false;
        } else if (event.getPointerCount() > 1 || edgeAt(event) != pressedEdge
                || Math.abs(event.getX() - edgeDownX) > touchSlop
                || Math.abs(event.getY() - edgeDownY) > touchSlop) {
            pressedEdge = 0;
            MotionEvent cancel = MotionEvent.obtainNoHistory(event);
            try {
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.onTouchEvent(cancel);
            } finally {
                cancel.recycle();
            }
            return true;
        } else if (action == MotionEvent.ACTION_UP) {
            pressedEdge = 0;
        }
        return super.onTouchEvent(event);
    }

    @Override public boolean isClickable() {
        return !animating && super.isClickable();
    }

    @Override public boolean callOnClick() {
        return !animating && isEnabled() && super.callOnClick();
    }

    @Override public boolean performClick() {
        if (animating || !isEnabled()) return false;
        boolean handled = super.performClick();
        if (flipOnTouch && !animating && isEnabled()) {
            flip();
            return true;
        }
        return handled;
    }

    /**
     * Waits the given number of milliseconds between flips.
     * Calling this again replaces the previous timer.
     */
    public void startAutoFlip(long intervalMillis) {
        if (intervalMillis <= 0) throw new IllegalArgumentException("Interval must be positive");
        autoInterval = intervalMillis;
        scheduleAutoFlip();
    }

    public void stopAutoFlip() {
        autoInterval = 0;
        removeCallbacks(autoFlip);
    }

    public boolean isAutoFlipping() { return autoInterval > 0; }

    private boolean canPlay() {
        return attached && getWindowVisibility() == VISIBLE && isShown();
    }

    private void scheduleAutoFlip() {
        removeCallbacks(autoFlip);
        if (autoInterval > 0 && !touching && !animating && canPlay() && getChildCount() == 2) {
            postDelayed(autoFlip, autoInterval);
        }
    }

    private void runAutoFlip() {
        if (autoInterval > 0 && !touching && !animating && canPlay() && getChildCount() == 2) {
            flip();
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        scheduleAutoFlip();
    }

    @Override protected void onDetachedFromWindow() {
        attached = false;
        touching = false;
        pressedEdge = 0;
        removeCallbacks(autoFlip);
        finishFlip();
        drawn[0] = drawn[1] = false;
        super.onDetachedFromWindow();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        refreshPlayback();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        refreshPlayback();
    }

    private void refreshPlayback() {
        if (!attached) return;
        if (!canPlay()) {
            touching = false;
            finishFlip();
        }
        scheduleAutoFlip();
    }

    @Override protected Parcelable onSaveInstanceState() {
        SavedState state = new SavedState(super.onSaveInstanceState());
        state.back = targetBack;
        return state;
    }

    @Override protected void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof SavedState)) {
            super.onRestoreInstanceState(state);
            return;
        }
        SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        targetBack = saved.back;
        settle(false);
    }

    public static final class SavedState extends BaseSavedState {
        boolean back;

        SavedState(Parcelable state) { super(state); }
        private SavedState(Parcel in) {
            super(in);
            back = in.readInt() != 0;
        }

        @Override public void writeToParcel(Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeInt(back ? 1 : 0);
        }

        public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<SavedState>() {
            @Override public SavedState createFromParcel(Parcel in) { return new SavedState(in); }
            @Override public SavedState[] newArray(int size) { return new SavedState[size]; }
        };
    }
}
