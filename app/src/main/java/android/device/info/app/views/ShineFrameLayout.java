package android.device.info.app.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.device.info.app.R;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

/** FrameLayout that sweeps a soft diagonal shine over its content now and then. */
public class ShineFrameLayout extends FrameLayout {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private LinearGradient shader;
    private ValueAnimator animator;
    private float progress = -1f;
    private int alpha = 110;

    public ShineFrameLayout(Context c) { this(c, null); }

    public ShineFrameLayout(Context c, AttributeSet a) {
        super(c, a);
        setWillNotDraw(false);
        if (a != null) {
            TypedArray ta = c.obtainStyledAttributes(a, R.styleable.ShineFrameLayout);
            alpha = ta.getInt(R.styleable.ShineFrameLayout_shineAlpha, alpha);
            ta.recycle();
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (progress < 0f || getWidth() == 0) return;
        if (shader == null) {
            float band = getWidth() * 0.45f;
            int mid = (alpha << 24) | 0x00FFFFFF;
            shader = new LinearGradient(0, 0, band, 0,
                    new int[]{0x00FFFFFF, mid, 0x00FFFFFF}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
        }
        float band = getWidth() * 0.45f;
        float x = -band + (getWidth() + band) * progress;
        matrix.reset();
        matrix.postSkew(-0.35f, 0f);
        matrix.postTranslate(x, 0f);
        shader.setLocalMatrix(matrix);
        paint.setShader(shader);
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(3400);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                float v = (Float) va.getAnimatedValue();
                progress = v < 0.4f ? v / 0.4f : -1f;   // sweep, then rest
                invalidate();
            }
        });
        animator.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        shader = null;
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        super.onDetachedFromWindow();
    }
}
