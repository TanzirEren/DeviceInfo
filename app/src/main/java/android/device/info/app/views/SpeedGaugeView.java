package android.device.info.app.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Speedometer gauge for Mbps (scale is 0..200 with easing so slow speeds still move). */
public class SpeedGaugeView extends View {

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint needle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float value, shown;
    private String label = "Mbps";
    private ValueAnimator anim;
    private SweepGradient sweep;
    private float d;

    public SpeedGaugeView(Context c) { this(c, null); }

    public SpeedGaugeView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(16 * d);
        track.setStrokeCap(Paint.Cap.ROUND);
        track.setColor(0x228B5CF6);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(16 * d);
        arc.setStrokeCap(Paint.Cap.ROUND);
        big.setTextAlign(Paint.Align.CENTER);
        big.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        big.setColor(0xFF1B1530);
        small.setTextAlign(Paint.Align.CENTER);
        small.setColor(0xFF9A94B5);
    }

    public void setLabel(String l) {
        label = l;
        invalidate();
    }

    public void setSpeed(float mbps) {
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(shown, mbps);
        anim.setDuration(450);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                shown = (Float) va.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
        value = mbps;
    }

    public float getSpeed() { return value; }

    private float fraction(float v) {
        // sqrt scale: 0..200 Mbps -> 0..1
        return Math.min(1f, (float) Math.sqrt(Math.max(0f, v) / 200f));
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        float pad = 14 * d;
        float s = Math.min(w, h * 1.7f);
        rect.set((w - s) / 2f + pad, pad, (w + s) / 2f - pad, s - pad);
        big.setTextSize(s * 0.17f);
        small.setTextSize(s * 0.06f);
        sweep = new SweepGradient(rect.centerX(), rect.centerY(), new int[]{0xFF22D3EE, 0xFF8B5CF6, 0xFFEC4899, 0xFF22D3EE},
                new float[]{0f, 0.35f, 0.65f, 1f});
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float start = 150f, total = 240f;
        canvas.drawArc(rect, start, total, false, track);
        float f = fraction(shown);
        if (f > 0.005f && sweep != null) {
            canvas.save();
            canvas.rotate(start - 180f + 30f - 30f, rect.centerX(), rect.centerY());
            canvas.restore();
            arc.setShader(sweep);
            canvas.drawArc(rect, start, total * f, false, arc);
            arc.setShader(null);
        }
        float cx = rect.centerX(), cy = rect.centerY();
        double ang = Math.toRadians(start + total * f);
        float r = rect.width() / 2f - 30 * d;
        needle.setColor(0xFF1B1530);
        needle.setStrokeWidth(4 * d);
        needle.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(cx, cy, cx + (float) Math.cos(ang) * r, cy + (float) Math.sin(ang) * r, needle);
        needle.setColor(0xFF8B5CF6);
        canvas.drawCircle(cx, cy, 8 * d, needle);
        String t = shown >= 100 ? String.valueOf(Math.round(shown)) : String.format(java.util.Locale.US, "%.1f", shown);
        canvas.drawText(t, cx, cy + rect.height() * 0.32f, big);
        canvas.drawText(label, cx, cy + rect.height() * 0.32f + small.getTextSize() * 1.6f, small);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }
}
