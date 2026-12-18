package android.device.info.app.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** Spirit-level bubble. Feed it gravity x/y (m/s^2); the bubble eases towards the target. */
public class BubbleLevelView extends View {

    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cross = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float tx, ty, bx, by;
    private float d;

    public BubbleLevelView(Context c) { this(c, null); }

    public BubbleLevelView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(3 * d);
        ring.setColor(0x558B5CF6);
        cross.setStyle(Paint.Style.STROKE);
        cross.setStrokeWidth(1.5f * d);
        cross.setColor(0x338B5CF6);
    }

    /** gx, gy: accelerometer x and y. */
    public void setGravity(float gx, float gy) {
        tx = Math.max(-1f, Math.min(1f, -gx / 4.5f));
        ty = Math.max(-1f, Math.min(1f, gy / 4.5f));
        invalidate();
    }

    public boolean isLevel() {
        return Math.abs(bx) < 0.06f && Math.abs(by) < 0.06f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        bx += (tx - bx) * 0.18f;
        by += (ty - by) * 0.18f;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(cx, cy) - 6 * d;
        canvas.drawCircle(cx, cy, r, ring);
        canvas.drawCircle(cx, cy, r * 0.5f, ring);
        canvas.drawLine(cx - r, cy, cx + r, cy, cross);
        canvas.drawLine(cx, cy - r, cx, cy + r, cross);
        float br = r * 0.2f;
        float px = cx + bx * (r - br);
        float py = cy + by * (r - br);
        boolean ok = isLevel();
        int c1 = ok ? 0xFF86EFAC : 0xFFC4B5FD, c2 = ok ? 0xFF16A34A : 0xFF7C3AED;
        fill.setShader(new RadialGradient(px - br * 0.3f, py - br * 0.3f, br * 1.3f, c1, c2, Shader.TileMode.CLAMP));
        canvas.drawCircle(px, py, br, fill);
        fill.setShader(null);
        if (Math.abs(bx - tx) > 0.003f || Math.abs(by - ty) > 0.003f) postInvalidateOnAnimation();
    }
}
