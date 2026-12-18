package android.device.info.app.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Donut chart with animated sweep and two lines of centre text. */
public class DonutChartView extends View {

    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float[] values = new float[0];
    private int[] colors = new int[0];
    private float sweep = 0f;
    private String bigText = "", smallText = "";
    private ValueAnimator anim;
    private float d;

    public DonutChartView(Context c) { this(c, null); }

    public DonutChartView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(22 * d);
        arc.setStrokeCap(Paint.Cap.BUTT);
        big.setTextAlign(Paint.Align.CENTER);
        big.setColor(0xFF1B1530);
        big.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        small.setTextAlign(Paint.Align.CENTER);
        small.setColor(0xFF9A94B5);
    }

    public void setData(float[] v, int[] c, String bigText, String smallText) {
        values = v;
        colors = c;
        this.bigText = bigText;
        this.smallText = smallText;
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1300);
        anim.setInterpolator(new DecelerateInterpolator(1.5f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                sweep = (Float) va.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        float pad = arc.getStrokeWidth() / 2f + 2 * d;
        float s = Math.min(w, h);
        rect.set((w - s) / 2f + pad, (h - s) / 2f + pad, (w + s) / 2f - pad, (h + s) / 2f - pad);
        big.setTextSize(s * 0.17f);
        small.setTextSize(s * 0.075f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float total = 0;
        for (float v : values) total += v;
        if (total <= 0) total = 1;
        float start = -90f;
        float gap = 2.2f;
        float avail = 360f * sweep;
        float used = 0;
        for (int i = 0; i < values.length; i++) {
            float full = 360f * values[i] / total;
            float draw = Math.min(full, avail - used);
            if (draw <= 0) break;
            arc.setColor(colors[i]);
            float g = full > gap * 2 ? gap : 0;
            canvas.drawArc(rect, start + used + g / 2f, Math.max(0.1f, draw - g), false, arc);
            used += full;
        }
        canvas.drawText(bigText, rect.centerX(), rect.centerY() + big.getTextSize() * 0.15f, big);
        canvas.drawText(smallText, rect.centerX(), rect.centerY() + big.getTextSize() * 0.15f + small.getTextSize() * 1.6f, small);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }
}
