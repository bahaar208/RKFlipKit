package rk.bahaar208.rkflipkit.sample;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.os.Bundle;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import rk.bahaar208.rkflipkit.RKFlipView;
import rk.bahaar208.rkflipkit.RKFlipView.FlipDirection;
import rk.bahaar208.rkflipkit.RKFlipView.FlipStyle;

public final class MainActivity extends Activity {
    private static final int[] STYLE_ICONS = {
            R.drawable.ic_2d, R.drawable.ic_3d, R.drawable.ic_zoom, R.drawable.ic_hinge,
            R.drawable.ic_spin, R.drawable.ic_slide, R.drawable.ic_cube, R.drawable.ic_reveal,
            R.drawable.ic_page_turn, R.drawable.ic_blinds, R.drawable.ic_iris, R.drawable.ic_deck
    };
    private final Button[] choices = new Button[FlipStyle.values().length];
    private RKFlipView card;
    private Button horizontal;
    private Button vertical;
    private CompoundButton autoplay;
    private boolean resumed;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        card = findViewById(R.id.card);
        loadCardImages();
        // Tap again mid-flip to reverse direction.
        findViewById(R.id.flip).setOnClickListener(v -> card.flip());
        createChoices();
        horizontal = findViewById(R.id.horizontal);
        vertical = findViewById(R.id.vertical);
        horizontal.setOnClickListener(v -> selectDirection(FlipDirection.HORIZONTAL));
        vertical.setOnClickListener(v -> selectDirection(FlipDirection.VERTICAL));
        selectDirection(state != null && state.getBoolean("vertical")
                ? FlipDirection.VERTICAL : FlipDirection.HORIZONTAL);
        selectStyle(state == null ? card.getFlipStyle() : FlipStyle.values()[state.getInt("style")]);

        autoplay = findViewById(R.id.auto);
        autoplay.setOnCheckedChangeListener((button, checked) -> updateAutoplay());
        CompoundButton reverse = findViewById(R.id.reverse);
        reverse.setOnCheckedChangeListener((button, checked) -> card.setFlipReverse(checked));
        SeekBar duration = findViewById(R.id.speed);
        duration.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                setDuration(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        setDuration(duration.getProgress());
    }

    private void loadCardImages() {
        // Both sides share one PNG. Keep it in drawable-nodpi so Android
        // leaves the image at its original size and the crop coordinates stay accurate.
        Bitmap sheet = BitmapFactory.decodeResource(getResources(), R.drawable.developer_studio);
        ViewOutlineProvider corners = new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), view.getWidth() * 0.036f);
            }
        };
        card.setOutlineProvider(corners);
        setFace(R.id.front, Bitmap.createBitmap(sheet, 12, 27, 1098, 666), corners);
        setFace(R.id.back, Bitmap.createBitmap(sheet, 12, 713, 1098, 666), corners);
    }

    private void setFace(int id, Bitmap image, ViewOutlineProvider corners) {
        ImageView face = findViewById(id);
        face.setOutlineProvider(corners);
        face.setClipToOutline(true);
        image.prepareToDraw();
        face.setImageBitmap(image);
    }

    private void createChoices() {
        String[] labels = getResources().getStringArray(R.array.styles);
        GridLayout grid = findViewById(R.id.styles);
        for (FlipStyle style : FlipStyle.values()) {
            int i = style.ordinal();
            Button button = (Button) getLayoutInflater().inflate(R.layout.option, grid, false);
            button.setText(labels[i]);
            button.setCompoundDrawablesRelativeWithIntrinsicBounds(0, STYLE_ICONS[i], 0, 0);
            button.setOnClickListener(v -> selectStyle(style));
            grid.addView(button);
            choices[i] = button;
        }
    }

    private void selectStyle(FlipStyle style) {
        card.setFlipStyle(style);
        card.setClipToOutline(style == FlipStyle.PAGE_TURN);
        for (int i = 0; i < choices.length; i++) choices[i].setSelected(i == style.ordinal());
    }

    private void selectDirection(FlipDirection direction) {
        card.setFlipDirection(direction);
        horizontal.setSelected(direction == FlipDirection.HORIZONTAL);
        vertical.setSelected(direction == FlipDirection.VERTICAL);
        TextView hint = findViewById(R.id.edge_hint);
        hint.setText(direction == FlipDirection.HORIZONTAL
                ? R.string.hint_horizontal : R.string.hint_vertical);
    }

    private void setDuration(int step) {
        int millis = 200 + step * 50;
        card.setFlipDuration(millis);
        TextView label = findViewById(R.id.speed_label);
        label.setText(getString(R.string.millis, millis));
    }

    private void updateAutoplay() {
        if (resumed && autoplay.isChecked()) card.startAutoFlip(2400);
        else card.stopAutoFlip();
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        updateAutoplay();
    }

    @Override protected void onPause() {
        resumed = false;
        updateAutoplay();
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("style", card.getFlipStyle().ordinal());
        out.putBoolean("vertical", card.getFlipDirection() == FlipDirection.VERTICAL);
        super.onSaveInstanceState(out);
    }
}
