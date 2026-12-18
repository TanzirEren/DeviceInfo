package android.device.info.app.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.device.info.app.R;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Circular progress ring with gradient stroke and animated sweep. */
public class RingProgressView extends View {

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float stroke;
    private int c1 = 0xFF8B5CF6, c2 = 0xFFEC4899, trackColor = 0x228B5CF6;
    private float progress;      // 0..1 currently drawn
    private float target;
    private ValueAnimator anim;
    private SweepGradient sweep;

    public RingProgressView(Context c) { this(c, null); }

    public RingProgressView(Context c, AttributeSet a) {
        super(c, a);
        float density = c.getResources().getDisplayMetrics().density;
        stroke = 5 * density;
        if (a != null) {
            TypedArray ta = c.obtainStyledAttributes(a, R.styleable.RingProgressView);
            stroke = ta.getDimension(R.styleable.RingProgressView_ringWidth, stroke);
            c1 = ta.getColor(R.styleable.RingProgressView_ringColorStart, c1);
            c2 = ta.getColor(R.styleable.RingProgressView_ringColorEnd, c2);
            trackColor = ta.getColor(R.styleable.RingProgressView_ringTrack, trackColor);
            ta.recycle();
        }
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(stroke);
        track.setColor(trackColor);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(stroke);
        arc.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setColors(int start, int end) {
        c1 = start;
        c2 = end;
        sweep = null;
        invalidate();
    }

    public void setProgress(float p, boolean animate) {
        p = Math.max(0f, Math.min(1f, p));
        target = p;
        if (anim != null) anim.cancel();
        if (!animate) {
            progress = p;
            invalidate();
            return;
        }
        anim = ValueAnimator.ofFloat(progress, p);
        anim.setDuration(900);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                progress = (Float) va.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
    }

    public float getTarget() { return target; }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        float pad = stroke / 2f + 1;
        rect.set(pad, pad, w - pad, h - pad);
        sweep = null;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawOval(rect, track);
        if (progress <= 0.002f) return;
        if (sweep == null) {
            sweep = new SweepGradient(getWidth() / 2f, getHeight() / 2f, new int[]{c1, c2, c1}, new float[]{0f, 0.75f, 1f});
        }
        arc.setShader(sweep);
        canvas.save();
        canvas.rotate(-90, getWidth() / 2f, getHeight() / 2f);
        canvas.drawArc(rect, 0, 360f * progress, false, arc);
        canvas.restore();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }
}
