package android.device.info.app.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.device.info.app.R;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.LinearInterpolator;

/** Soft, slowly drifting "mesh gradient" background made of blurred colour blobs. */
public class AuroraView extends View {

    private static final int[][] PALETTES = {
            // base, blob1, blob2, blob3, blob4
            {0xFFB794F6, 0xFF7C3AED, 0xFFF0ABFC, 0xFF93C5FD, 0xFFC4B5FD}, // purple
            {0xFF4CAF6A, 0xFF0F766E, 0xFFD9E8A0, 0xFF22C55E, 0xFF86EFAC}, // green
            {0xFFFDBA74, 0xFFEC4899, 0xFFFDE68A, 0xFFF43F5E, 0xFFC084FC}, // sunset
            {0xFF67E8F9, 0xFF2563EB, 0xFFA5F3FC, 0xFF6366F1, 0xFF34D399}, // ocean
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] phase = {0f, 1.7f, 3.1f, 4.6f};
    private final float[] speed = {1f, -0.8f, 0.6f, -1.2f};
    private int[] colors = PALETTES[0];
    private RadialGradient[] shaders;
    private ValueAnimator animator;
    private float t;
    private float corner;
    private int dim;

    public AuroraView(Context c) { this(c, null); }

    public AuroraView(Context c, AttributeSet a) {
        super(c, a);
        if (a != null) {
            TypedArray ta = c.obtainStyledAttributes(a, R.styleable.AuroraView);
            int p = ta.getInt(R.styleable.AuroraView_palette, 0);
            colors = PALETTES[Math.max(0, Math.min(PALETTES.length - 1, p))];
            corner = ta.getDimension(R.styleable.AuroraView_cornerRadius, 0f);
            ta.recycle();
        }
        applyCorner();
    }

    public void setPalette(int index) {
        colors = PALETTES[Math.max(0, Math.min(PALETTES.length - 1, index))];
        shaders = null;
        invalidate();
    }

    /** Darkens the whole aurora (0..1) so white text stays readable on it. */
    public void setDim(float amount) {
        dim = (int) (Math.max(0f, Math.min(1f, amount)) * 255);
        invalidate();
    }

    public void setCorner(float px) {
        corner = px;
        applyCorner();
    }

    private void applyCorner() {
        if (corner > 0) {
            setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), corner);
                }
            });
            setClipToOutline(true);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        shaders = null;
    }

    private void buildShaders() {
        float r = Math.max(getWidth(), getHeight()) * 0.62f;
        if (r <= 0) return;
        shaders = new RadialGradient[4];
        for (int i = 0; i < 4; i++) {
            int c = colors[i + 1];
            shaders[i] = new RadialGradient(0, 0, r, c, c & 0x00FFFFFF, Shader.TileMode.CLAMP);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        canvas.drawColor(colors[0]);
        if (shaders == null) buildShaders();
        if (shaders == null) return;
        float r = Math.max(w, h) * 0.62f;
        for (int i = 0; i < 4; i++) {
            double a = t * Math.PI * 2 * speed[i] + phase[i];
            float cx = (float) (w * (0.5 + 0.45 * Math.sin(a + i)));
            float cy = (float) (h * (0.5 + 0.45 * Math.cos(a * 0.8 + i * 1.3)));
            float s = 0.85f + 0.2f * (float) Math.sin(a * 1.3);
            canvas.save();
            canvas.translate(cx, cy);
            canvas.scale(s, s);
            paint.setShader(shaders[i]);
            canvas.drawCircle(0, 0, r, paint);
            canvas.restore();
        }
        paint.setShader(null);
        if (dim > 0) canvas.drawColor(dim << 24);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(24000);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                t = (Float) va.getAnimatedValue();
                invalidate();
            }
        });
        animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        super.onDetachedFromWindow();
    }
}
