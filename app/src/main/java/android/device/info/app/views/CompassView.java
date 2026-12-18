package android.device.info.app.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

/** Compass dial; call setAzimuth(degrees) with the heading. The dial counter-rotates. */
public class CompassView extends View {

    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint needle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private float target, shown;
    private float d;

    public CompassView(Context c) { this(c, null); }

    public CompassView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(3 * d);
        ring.setColor(0x558B5CF6);
        tick.setStrokeWidth(2 * d);
        tick.setColor(0x669A94B5);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        txt.setTextSize(15 * d);
    }

    public void setAzimuth(float deg) {
        target = deg;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float diff = ((target - shown + 540f) % 360f) - 180f;
        shown = (shown + diff * 0.2f + 360f) % 360f;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(cx, cy) - 6 * d;
        canvas.drawCircle(cx, cy, r, ring);

        canvas.save();
        canvas.rotate(-shown, cx, cy);
        String[] names = {"N", "E", "S", "W"};
        for (int i = 0; i < 72; i++) {
            float len = (i % 9 == 0) ? 12 * d : (i % 3 == 0 ? 8 * d : 4 * d);
            canvas.drawLine(cx, cy - r + 6 * d, cx, cy - r + 6 * d + len, tick);
            if (i % 18 == 0) {
                txt.setColor(i == 0 ? 0xFFEF4444 : 0xFF4A4466);
                canvas.drawText(names[i / 18], cx, cy - r + 36 * d, txt);
            }
            canvas.rotate(5, cx, cy);
        }
        canvas.restore();

        // fixed needle pointing up (heading)
        path.reset();
        path.moveTo(cx, cy - r * 0.55f);
        path.lineTo(cx - 9 * d, cy + 4 * d);
        path.lineTo(cx + 9 * d, cy + 4 * d);
        path.close();
        needle.setColor(0xFF8B5CF6);
        canvas.drawPath(path, needle);
        path.reset();
        path.moveTo(cx, cy + r * 0.4f);
        path.lineTo(cx - 9 * d, cy + 4 * d);
        path.lineTo(cx + 9 * d, cy + 4 * d);
        path.close();
        needle.setColor(0xFFEC4899);
        canvas.drawPath(path, needle);
        needle.setColor(0xFFFFFFFF);
        canvas.drawCircle(cx, cy, 4 * d, needle);
        if (Math.abs(diff) > 0.3f) postInvalidateOnAnimation();
    }
}
