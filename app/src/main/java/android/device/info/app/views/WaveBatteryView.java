package android.device.info.app.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/** Battery whose liquid level waves. Turns red/orange/green by level; bolt pulses when charging. */
public class WaveBatteryView extends View {

    private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wave = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bolt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF body = new RectF();
    private final RectF cap = new RectF();
    private final Path clip = new Path();
    private final Path wavePath = new Path();
    private final Path boltPath = new Path();
    private float level = 0f, shown = 0f;
    private boolean charging;
    private float phase;
    private ValueAnimator loop, levelAnim;
    private float d;

    public WaveBatteryView(Context c) { this(c, null); }

    public WaveBatteryView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(4 * d);
        outline.setColor(0xFF8B5CF6);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        text.setColor(0xFF1B1530);
    }

    public void setLevel(float l, boolean charging) {
        this.charging = charging;
        level = Math.max(0f, Math.min(1f, l));
        if (levelAnim != null) levelAnim.cancel();
        levelAnim = ValueAnimator.ofFloat(shown, level);
        levelAnim.setDuration(1100);
        levelAnim.setInterpolator(new DecelerateInterpolator());
        levelAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                shown = (Float) va.getAnimatedValue();
            }
        });
        levelAnim.start();
    }

    private int levelColor() {
        if (level < 0.2f) return 0xFFEF4444;
        if (level < 0.5f) return 0xFFF59E0B;
        return 0xFF22C55E;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        float capH = 10 * d, capW = w * 0.28f;
        body.set(outline.getStrokeWidth(), capH + outline.getStrokeWidth(), w - outline.getStrokeWidth(), h - outline.getStrokeWidth());
        cap.set((w - capW) / 2f, 0, (w + capW) / 2f, capH + 6 * d);
        clip.reset();
        clip.addRoundRect(body, 26 * d, 26 * d, Path.Direction.CW);
        text.setTextSize(Math.min(w, h) * 0.2f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int col = levelColor();
        outline.setColor(col);
        outline.setStyle(Paint.Style.STROKE);
        canvas.drawRoundRect(body, 26 * d, 26 * d, outline);
        outline.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(cap, 6 * d, 6 * d, outline);
        outline.setStyle(Paint.Style.STROKE);

        canvas.save();
        canvas.clipPath(clip);
        float top = body.bottom - body.height() * shown;
        for (int layer = 0; layer < 2; layer++) {
            float amp = (layer == 0 ? 7 : 5) * d;
            float ph = phase * (layer == 0 ? 1f : -1.3f) + layer * 2f;
            wavePath.reset();
            wavePath.moveTo(body.left, body.bottom);
            wavePath.lineTo(body.left, top);
            for (float x = body.left; x <= body.right + 6; x += 6) {
                float y = top + amp * (float) Math.sin((x - body.left) / body.width() * Math.PI * 3 + ph);
                wavePath.lineTo(x, y);
            }
            wavePath.lineTo(body.right, body.bottom);
            wavePath.close();
            wave.setColor((col & 0x00FFFFFF) | (layer == 0 ? 0xAA000000 : 0x55000000));
            canvas.drawPath(wavePath, wave);
        }
        canvas.restore();

        float cx = body.centerX(), cy = body.centerY();
        text.setColor(shown > 0.55f ? 0xFFFFFFFF : 0xFF1B1530);
        canvas.drawText(Math.round(shown * 100) + "%", cx, cy + text.getTextSize() * 0.35f, text);

        if (charging) {
            float s = 1f + 0.12f * (float) Math.sin(phase * 2);
            float bw = body.width() * 0.16f * s;
            boltPath.reset();
            float by = cy - text.getTextSize() * 1.25f;
            boltPath.moveTo(cx + bw * 0.3f, by - bw * 1.5f);
            boltPath.lineTo(cx - bw, by + bw * 0.2f);
            boltPath.lineTo(cx - bw * 0.1f, by + bw * 0.2f);
            boltPath.lineTo(cx - bw * 0.3f, by + bw * 1.5f);
            boltPath.lineTo(cx + bw, by - bw * 0.2f);
            boltPath.lineTo(cx + bw * 0.1f, by - bw * 0.2f);
            boltPath.close();
            bolt.setColor(0xFFFDE047);
            canvas.drawPath(boltPath, bolt);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        loop = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        loop.setDuration(2400);
        loop.setRepeatCount(ValueAnimator.INFINITE);
        loop.setInterpolator(new LinearInterpolator());
        loop.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                phase = (Float) va.getAnimatedValue();
                invalidate();
            }
        });
        loop.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (loop != null) loop.cancel();
        if (levelAnim != null) levelAnim.cancel();
        super.onDetachedFromWindow();
    }
}
