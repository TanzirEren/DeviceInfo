package android.device.info.app.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.util.Random;

/**
 * "Pixy" - the always-smiling buddy. Drawn entirely with Canvas so it needs no assets.
 * It idles (bounces, blinks, waves), runs (legs swing, speed lines) and talks (mouth opens).
 */
public class MascotView extends View {

    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final Path path = new Path();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private ValueAnimator loop;
    private float phase;            // 0..1 repeating
    private boolean running;
    private boolean facingRight = true;
    private float blink;            // 0 open .. 1 closed
    private float talk;             // 0 closed .. 1 open
    private float hop;              // extra jump offset 0..1
    private long talkUntil;
    private float waveBoost;

    private final Runnable blinkTask = new Runnable() {
        @Override
        public void run() {
            ValueAnimator b = ValueAnimator.ofFloat(0f, 1f, 0f);
            b.setDuration(180);
            b.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    blink = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            b.start();
            handler.postDelayed(this, 1800 + random.nextInt(3200));
        }
    };

    public MascotView(Context c) { this(c, null); }

    public MascotView(Context c, AttributeSet a) {
        super(c, a);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setRunning(boolean r) {
        if (running == r) return;
        running = r;
        if (loop != null) loop.setDuration(r ? 520 : 1700);
        invalidate();
    }

    public boolean isRunning() { return running; }

    public void setFacingRight(boolean right) {
        facingRight = right;
        invalidate();
    }

    /** Opens and closes the mouth for [ms] milliseconds. */
    public void talkFor(long ms) {
        talkUntil = System.currentTimeMillis() + ms;
    }

    public void hop() {
        ValueAnimator h = ValueAnimator.ofFloat(0f, 1f, 0f);
        h.setDuration(520);
        h.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                hop = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        h.start();
    }

    public void wave() {
        ValueAnimator w = ValueAnimator.ofFloat(0f, 1f, 0f);
        w.setDuration(1400);
        w.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                waveBoost = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        w.start();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        loop = ValueAnimator.ofFloat(0f, 1f);
        loop.setDuration(running ? 520 : 1700);
        loop.setRepeatCount(ValueAnimator.INFINITE);
        loop.setInterpolator(new LinearInterpolator());
        loop.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                phase = (Float) a.getAnimatedValue();
                boolean talking = System.currentTimeMillis() < talkUntil;
                float want = talking ? (0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 70.0)) : 0f;
                talk += (want - talk) * 0.4f;
                invalidate();
            }
        });
        loop.start();
        handler.postDelayed(blinkTask, 1200);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (loop != null) loop.cancel();
        handler.removeCallbacks(blinkTask);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int def = (int) (84 * getResources().getDisplayMetrics().density);
        setMeasuredDimension(resolveSize(def, w), resolveSize(def, h));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float u = Math.min(w, h) / 100f;     // 1 design unit
        double ang = phase * Math.PI * 2;

        canvas.save();
        canvas.translate(w / 2f, h / 2f);
        if (!facingRight) canvas.scale(-1f, 1f);
        canvas.translate(-50 * u, -50 * u);

        float bob = running ? (float) Math.abs(Math.sin(ang)) * 7 * u : (float) Math.sin(ang) * 2.2f * u;
        float jump = hop * 16 * u;
        float lift = (running ? bob : (bob + 2.2f * u)) + jump;     // positive = up
        float lean = running ? 7f : 0f;

        // ground shadow
        fill.setShader(null);
        fill.setColor(0x33000000);
        float sh = 1f - Math.min(0.5f, lift / (30 * u));
        oval.set(50 * u - 22 * u * sh, 90 * u, 50 * u + 22 * u * sh, 96 * u);
        canvas.drawOval(oval, fill);

        // speed lines
        if (running) {
            stroke.setColor(0x88FFFFFF);
            stroke.setStrokeWidth(2.2f * u);
            for (int i = 0; i < 3; i++) {
                float off = (float) ((phase * 18 + i * 7) % 18);
                canvas.drawLine(-2 * u - off * 0.4f * u, (40 + i * 12) * u, 10 * u - off * 0.4f * u, (40 + i * 12) * u, stroke);
            }
        }

        // legs
        float legSwing = running ? (float) Math.sin(ang * 1f) : 0f;
        fill.setColor(0xFF5B21B6);
        drawFoot(canvas, u, 38 * u + legSwing * 9 * u, 88 * u - Math.max(0, -legSwing) * 7 * u - lift * 0.0f);
        drawFoot(canvas, u, 62 * u - legSwing * 9 * u, 88 * u - Math.max(0, legSwing) * 7 * u);

        canvas.save();
        canvas.translate(0, -lift);
        canvas.rotate(lean, 50 * u, 80 * u);

        // arms
        fill.setColor(0xFFA78BFA);
        float armSwing = running ? (float) Math.sin(ang + Math.PI) * 10 : 0f;
        canvas.save();
        canvas.rotate(armSwing, 22 * u, 58 * u);
        oval.set(14 * u, 52 * u, 26 * u, 72 * u);
        canvas.drawOval(oval, fill);
        canvas.restore();
        // right arm waves
        float waveA = running ? -armSwing : (float) (Math.sin(ang * 3) * 22 * waveBoost - 8 * waveBoost);
        canvas.save();
        canvas.rotate(waveA - 20 * waveBoost, 78 * u, 58 * u);
        oval.set(74 * u, 52 * u - 12 * waveBoost * u, 86 * u, 72 * u - 12 * waveBoost * u);
        canvas.drawOval(oval, fill);
        canvas.restore();

        // antenna
        stroke.setColor(0xFF7C3AED);
        stroke.setStrokeWidth(2.4f * u);
        float tip = (float) Math.sin(ang * (running ? 2 : 1) + 1.2) * 4 * u;
        path.reset();
        path.moveTo(50 * u, 20 * u);
        path.quadTo(50 * u + tip * 0.4f, 12 * u, 50 * u + tip, 8 * u);
        canvas.drawPath(path, stroke);
        fill.setShader(new RadialGradient(50 * u + tip, 7 * u, 5 * u, 0xFFFFF3B0, 0xFFF59E0B, Shader.TileMode.CLAMP));
        canvas.drawCircle(50 * u + tip, 7 * u, 4.2f * u, fill);
        fill.setShader(null);

        // body (squishy ball)
        float squash = running ? 1f : 1f + 0.03f * (float) Math.sin(ang);
        body.setShader(new LinearGradient(0, 18 * u, 0, 90 * u, 0xFFC4B5FD, 0xFFEC4899, Shader.TileMode.CLAMP));
        oval.set(14 * u, 20 * u, 86 * u, 20 * u + 70 * u * squash);
        canvas.drawOval(oval, body);
        // belly shine
        fill.setColor(0x33FFFFFF);
        oval.set(24 * u, 26 * u, 46 * u, 40 * u);
        canvas.drawOval(oval, fill);

        // cheeks
        fill.setColor(0x88FB7185);
        oval.set(22 * u, 58 * u, 34 * u, 66 * u);
        canvas.drawOval(oval, fill);
        oval.set(66 * u, 58 * u, 78 * u, 66 * u);
        canvas.drawOval(oval, fill);

        // eyes
        float eyeH = 11 * u * (1f - 0.92f * blink);
        fill.setColor(0xFF1E1B4B);
        oval.set(32 * u, 46 * u - eyeH / 2f + 5 * u, 41 * u, 46 * u + eyeH / 2f + 5 * u);
        canvas.drawOval(oval, fill);
        oval.set(59 * u, 46 * u - eyeH / 2f + 5 * u, 68 * u, 46 * u + eyeH / 2f + 5 * u);
        canvas.drawOval(oval, fill);
        if (blink < 0.5f) {
            fill.setColor(0xFFFFFFFF);
            canvas.drawCircle(36.5f * u, 46 * u, 1.6f * u, fill);
            canvas.drawCircle(63.5f * u, 46 * u, 1.6f * u, fill);
        }

        // mouth - always smiling
        if (talk > 0.08f) {
            float open = 3 * u + talk * 7 * u;
            path.reset();
            path.moveTo(38 * u, 62 * u);
            path.quadTo(50 * u, 62 * u + open * 2.2f, 62 * u, 62 * u);
            path.quadTo(50 * u, 63 * u, 38 * u, 62 * u);
            fill.setColor(0xFF7F1D4B);
            canvas.drawPath(path, fill);
            fill.setColor(0xFFFB7185);
            oval.set(45 * u, 62 * u + open * 0.9f, 55 * u, 62 * u + open * 1.6f);
            canvas.drawOval(oval, fill);
            stroke.setColor(0xFF7F1D4B);
            stroke.setStrokeWidth(2f * u);
            oval.set(36 * u, 54 * u, 64 * u, 68 * u);
            canvas.drawArc(oval, 20, 140, false, stroke);
        } else {
            stroke.setColor(0xFF7F1D4B);
            stroke.setStrokeWidth(2.8f * u);
            oval.set(38 * u, 54 * u, 62 * u, 70 * u);
            canvas.drawArc(oval, 25, 130, false, stroke);
        }
        canvas.restore();   // body transform
        canvas.restore();   // root transform
    }

    private void drawFoot(Canvas canvas, float u, float cx, float cy) {
        oval.set(cx - 9 * u, cy - 4 * u, cx + 9 * u, cy + 5 * u);
        canvas.drawOval(oval, fill);
    }
}
