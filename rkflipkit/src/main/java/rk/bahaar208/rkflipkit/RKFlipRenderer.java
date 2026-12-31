package rk.bahaar208.rkflipkit;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

import rk.bahaar208.rkflipkit.RKFlipView.FlipDirection;
import rk.bahaar208.rkflipkit.RKFlipView.FlipStyle;

/** Sets up the canvas for one side of an {@link RKFlipView} during a flip. */
final class RKFlipRenderer {
    private final Matrix projection = new Matrix();
    private final float[] values = new float[9];
    private final Path mask = new Path();
    private PageFold fold;

    void prepare(FlipStyle style) {
        if (style == FlipStyle.PAGE_TURN && fold == null) fold = new PageFold();
    }

    /**
     * Save the canvas before calling this method and restore it afterward.
     * Otherwise, the next face can inherit this face's rotation or clip.
     *
     * @return true if the caller should draw this face in the current frame
     */
    boolean apply(Canvas canvas, int width, int height, float progress, boolean front,
                  FlipStyle style, FlipDirection direction, boolean reverse) {
        if (width <= 0 || height <= 0) return false;
        if (progress <= 0f) return front;
        if (progress >= 1f) return !front;
        boolean horizontal = direction == FlipDirection.HORIZONTAL;
        float extent = horizontal ? width : height;
        float sign = reverse ? -1f : 1f;
        // The front rests at progress 0 and the back at 1. Each needs a phase of zero at rest.
        float phase = front ? progress : progress - 1f;
        switch (style) {
            case PAGE_TURN, BLINDS, IRIS:
                return clipFaces(canvas, extent, horizontal ? height : width, progress,
                        front, style, horizontal, reverse);
            case REVEAL:
                return reveal(canvas, width, height, progress, front, horizontal, reverse);
            case SLIDE:
                float offset = -sign * phase * extent;
                canvas.translate(horizontal ? offset : 0f, horizontal ? 0f : offset);
                return true;
            case DECK:
                applyDeck(canvas, width, height, phase, front, horizontal, sign);
                return true;
            case CUBE:
                canvas.translate(width * 0.5f, height * 0.5f);
                applyCube(canvas, extent * 0.5f, progress, front, horizontal, sign);
                break;
            default:
                // At exactly 50%, draw the back. Skipping both faces would leave a blank frame.
                if (front != (progress < 0.5f)) return false;
                canvas.translate(width * 0.5f, height * 0.5f);
                applySingleFace(canvas, width, height, phase, style, horizontal, sign);
        }
        canvas.translate(-width * 0.5f, -height * 0.5f);
        return true;
    }

    private boolean reveal(Canvas canvas, int width, int height, float progress,
                           boolean front, boolean horizontal, boolean reverse) {
        float extent = horizontal ? width : height;
        float seam = Math.round(extent * (reverse ? progress : 1f - progress));
        boolean start = front != reverse;
        float low = start ? 0 : seam;
        float high = start ? seam : extent;
        return horizontal ? canvas.clipRect(low, 0f, high, height)
                : canvas.clipRect(0f, low, width, high);
    }

    private void applyDeck(Canvas canvas, int width, int height, float phase,
                           boolean front, boolean horizontal, float sign) {
        float extent = horizontal ? width : height;
        float t = Math.abs(phase);
        float travel = t * t * t * t;
        float scale = 1f - 0.66f * t - 0.34f * travel;
        float side = front ? -sign : sign;
        // Wide or tall cards need less tilt to keep their corners in view.
        float aspect = extent / (horizontal ? height : width);
        float tilt = 8f * Math.min(aspect, 1f / aspect)
                * side * 4f * t * (1f - t) * (horizontal ? 1f : -1f);
        float offset = side * extent * (0.22f * t + 0.28f * travel * t);
        canvas.translate(0.5f * width + (horizontal ? offset : 0f),
                0.5f * height + (horizontal ? 0f : offset));
        canvas.rotate(tilt);
        canvas.scale(scale, scale);
        canvas.translate(-0.5f * width, -0.5f * height);
    }

    private void applyCube(Canvas canvas, float half, float progress, boolean front,
                           boolean horizontal, float sign) {
        double angle = progress * Math.PI * 0.5;
        float sin = (float) Math.sin(angle);
        float cos = (float) Math.cos(angle);
        // Both faces need the same edge position and depth to meet without a gap.
        float seam = half * (cos - sin);
        if (front) {
            project(canvas, horizontal, sign, half, -half, seam, 1f + 0.48f * sin, 1f);
        } else {
            project(canvas, horizontal, sign, half, seam, half, 1f, 1f + 0.48f * cos);
        }
    }

    private void applySingleFace(Canvas canvas, int width, int height, float phase,
                                 FlipStyle style, boolean horizontal, float sign) {
        float extent = horizontal ? width : height;
        float half = extent * 0.5f;
        double angle = phase * Math.PI;
        float size = style == FlipStyle.SPIN ? Math.min(width, height) : extent;
        // At 90 degrees the scale would drop to zero. Keep a thin edge visible.
        float cos = Math.max((float) Math.cos(angle), Math.min(1f, 2f / size));
        float sin = (float) Math.sin(angle);
        switch (style) {
            case FLIP_2D:
                canvas.scale(horizontal ? cos : 1f, horizontal ? 1f : cos);
                break;
            case FLIP_3D:
            case ZOOM_3D:
                float depth = 0.36f * Math.abs(sin);
                float zoom = style == FlipStyle.ZOOM_3D ? 1f - 0.32f * sin * sin : 1f;
                float span = half * cos;
                canvas.scale(zoom, zoom);
                project(canvas, horizontal, sign, half, -span, span,
                        sin > 0 ? 1f + depth : 1f, sin > 0 ? 1f : 1f + depth);
                break;
            case HINGE:
                project(canvas, horizontal, sign, half, -half, extent * cos - half,
                        1f, 1f + 0.62f * Math.abs(sin));
                break;
            case SPIN:
                canvas.rotate((horizontal ? 1f : -1f) * sign * phase * 180f);
                canvas.scale(cos, cos);
                break;
            default:
                throw new AssertionError(style);
        }
    }

    // Change direction by transforming the mask so the content stays upright.
    private boolean clipFaces(Canvas canvas, float width, float height, float p, boolean front,
                              FlipStyle style, boolean horizontal, boolean reverse) {
        mask.rewind();
        mask.setFillType(Path.FillType.EVEN_ODD);
        if (style == FlipStyle.PAGE_TURN) {
            float slope = PageFold.slope(width, height, p);
            float top = (width + height * slope) * (1f - p);
            mask.moveTo(top, 0f);
            mask.lineTo(width, 0f);
            mask.lineTo(width, height);
            mask.lineTo(top - height * slope, height);
            mask.close();
        } else if (style == FlipStyle.IRIS) {
            float x = width * 0.78f;
            float y = height * 0.5f;
            mask.addCircle(x, y, p * (float) Math.hypot(x, y), Path.Direction.CW);
        } else {
            // Combine the strips so we only draw the child once.
            int count = Math.min(7, (int) width);
            for (int i = 0; i < count; i++) {
                float left = Math.round(i * width / count);
                float right = Math.round((i + 1) * width / count);
                float delay = 0.36f * (count - 1 - i) / Math.max(1, count - 1);
                float t = Math.min(1f, Math.max(0f, (p - delay) / 0.64f));
                float edge = right - Math.round((right - left) * t * t * (3f - 2f * t));
                if (edge < right) mask.addRect(edge, 0f, right, height, Path.Direction.CW);
            }
        }
        // With EVEN_ODD, the full rectangle gives the front whatever the back leaves uncovered.
        if (front) mask.addRect(0f, 0f, width, height, Path.Direction.CW);
        setAxes(width, horizontal, reverse);
        mask.transform(projection);
        return canvas.clipPath(mask);
    }

    private void setAxes(float width, boolean horizontal, boolean reverse) {
        float sign = reverse ? -1f : 1f;
        float offset = reverse ? width : 0f;
        values[0] = horizontal ? sign : 0f;
        values[1] = horizontal ? 0f : 1f;
        values[2] = horizontal ? offset : 0f;
        values[3] = horizontal ? 0f : sign;
        values[4] = horizontal ? 1f : 0f;
        values[5] = horizontal ? 0f : offset;
        values[6] = values[7] = 0f;
        values[8] = 1f;
        projection.setValues(values);
    }

    void drawPageFold(Canvas canvas, int width, int height, float p,
                      FlipDirection direction, boolean reverse) {
        if (width <= 0 || height <= 0 || p <= 0f || p >= 1f) return;
        boolean horizontal = direction == FlipDirection.HORIZONTAL;
        float extent = horizontal ? width : height;
        int save = canvas.save();
        try {
            canvas.clipRect(0, 0, width, height);
            setAxes(extent, horizontal, reverse);
            canvas.concat(projection);
            fold.draw(canvas, extent, horizontal ? height : width, p);
        } finally {
            canvas.restoreToCount(save);
        }
    }

    /** Draws the curled underside of the page and the shadow it casts. */
    private static final class PageFold {
        private final Path paper = new Path();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Shader underside = new LinearGradient(-1f, 0f, 0f, 0f,
                new int[] {0xFFF9F9FC, 0xFFDDE0E9, 0xFFFDFDFF, 0xFFEEEFF4, 0xFFADB2C2, 0xFF777D92},
                new float[] {0f, 0.18f, 0.56f, 0.74f, 0.94f, 1f}, Shader.TileMode.CLAMP);
        private final Shader shadow = new LinearGradient(0f, 0f, 1f, 0f,
                new int[] {0x9C090B1E, 0x48090B1E, 0x00090B1E},
                new float[] {0f, 0.34f, 1f}, Shader.TileMode.CLAMP);

        static float slope(float width, float height, float p) {
            return Math.min(0.8f, 0.56f * width / height) * (1f - 0.92f * p);
        }

        void draw(Canvas canvas, float width, float height, float p) {
            float slope = slope(width, height, p);
            float top = (width + height * slope) * (1f - p);
            float cos = (float) (1.0 / Math.sqrt(1.0 + slope * slope));
            float sin = slope * cos;
            float radius = 0.3f * width;
            float depth = curl((width + height * slope) * p * cos, radius);
            float span = width + height;
            if (depth < 0.01f) return;
            canvas.translate(top, 0f);
            canvas.rotate((float) Math.toDegrees(Math.atan(slope)));
            paint.setAlpha(Math.round(255f * Math.min(1f, 15f * Math.min(p, 1f - p))));
            paint.setShader(shadow);
            int save = canvas.save();
            canvas.scale(depth * (1f - p) * 0.95f, 1f);
            canvas.drawRect(0f, -span, 1f, span, paint);
            canvas.restoreToCount(save);

            // The crease is now at x = 0. Only the part to its left folds back over the page.
            paper.rewind();
            paper.moveTo(top * cos / depth, top * sin);
            edge(-top, 0f, width, 0f, cos, sin, radius, depth);
            edge(width - top, 0f, 0f, height, cos, sin, radius, depth);
            edge(width - top, height, -width, 0f, cos, sin, radius, depth);
            edge(-top, height, 0f, -height, cos, sin, radius, depth);
            paper.close();
            canvas.scale(depth, 1f);
            canvas.clipRect(-1f, -span, 0f, span);
            paint.setShader(underside);
            canvas.drawPath(paper, paint);
        }

        private void edge(float x, float y, float dx, float dy, float cos, float sin,
                          float radius, float depth) {
            for (int i = 1; i <= 16; i++) {
                float u = x + dx * (i / 16f);
                float v = y + dy * (i / 16f);
                paper.lineTo(-curl(u * cos + v * sin, radius) / depth, v * cos - u * sin);
            }
        }

        // As the paper curls, points farther from the crease bunch closer together.
        private static float curl(float distance, float radius) {
            return distance / (1f + Math.max(0f, distance) / radius);
        }
    }

    /**
     * Projects the two edges of the face at different depths.
     * To reverse the flip, mirror the motion axis before and after projection.
     * This keeps the text readable.
     */
    private void project(Canvas canvas, boolean horizontal, float sign, float half,
                         float left, float right, float nearLeft, float nearRight) {
        float a = (right * nearRight - left * nearLeft) / (2f * half);
        float b = sign * (right * nearRight + left * nearLeft) * 0.5f;
        float c = sign * (nearRight - nearLeft) / (2f * half);
        float d = (nearLeft + nearRight) * 0.5f;
        // For a horizontal flip, x' = (a*x + b)/(c*x + d) and y' = y/(c*x + d).
        values[Matrix.MSCALE_X] = horizontal ? a : 1f;
        values[Matrix.MSCALE_Y] = horizontal ? 1f : a;
        values[Matrix.MTRANS_X] = horizontal ? b : 0f;
        values[Matrix.MTRANS_Y] = horizontal ? 0f : b;
        values[Matrix.MPERSP_0] = horizontal ? c : 0f;
        values[Matrix.MPERSP_1] = horizontal ? 0f : c;
        values[Matrix.MPERSP_2] = d;
        projection.setValues(values);
        canvas.concat(projection);
    }
}
