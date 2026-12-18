package android.device.info.app.util;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Outline;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/** Animation and view helpers shared by every screen. */
public final class UI {
    private UI() {}

    public static float dp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    public static int dpi(Context c, float v) {
        return Math.round(dp(c, v));
    }

    /** Edge-to-edge window with a transparent status bar. */
    public static void edgeToEdge(Activity a, boolean lightStatusIcons) {
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
        if (!lightStatusIcons) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        a.getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    /** Sets the height of [spacer] to the status bar height (any number of spacers per activity). */
    @SuppressWarnings("unchecked")
    public static void statusSpacer(Activity a, final View spacer) {
        final View root = a.findViewById(android.R.id.content);
        List<View> spacers = (List<View>) root.getTag();
        if (spacers == null) {
            final List<View> list = new java.util.ArrayList<>();
            root.setTag(list);
            spacers = list;
            root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    int top = insets.getSystemWindowInsetTop();
                    for (View s : list) {
                        if (s.getLayoutParams().height != top) {
                            s.getLayoutParams().height = top;
                            s.requestLayout();
                        }
                    }
                    return insets;
                }
            });
        }
        spacers.add(spacer);
        root.requestApplyInsets();
    }

    /** Press feedback: shrinks on touch and springs back. Click still fires. */
    public static void pressScale(View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(110).setInterpolator(new DecelerateInterpolator()).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.animate().scaleX(1f).scaleY(1f).setDuration(380).setInterpolator(new OvershootInterpolator(3f)).start();
                        break;
                    default:
                        break;
                }
                return false;
            }
        });
    }

    public static void haptic(View v) {
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    public static void round(View v, final float radiusPx) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        v.setClipToOutline(true);
    }

    /** Cards rise in one after the other with a little overshoot. */
    public static void staggerIn(List<View> views, long startDelay, long step) {
        long delay = startDelay;
        for (View v : views) {
            riseIn(v, delay);
            delay += step;
        }
    }

    public static void riseIn(View v, long delay) {
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationY(dp(v.getContext(), 36));
        v.setScaleX(0.96f);
        v.setScaleY(0.96f);
        v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setStartDelay(delay).setDuration(520)
                .setInterpolator(new OvershootInterpolator(1.1f)).start();
    }

    public static void popIn(View v, long delay) {
        v.animate().cancel();
        v.setAlpha(0f);
        v.setScaleX(0.3f);
        v.setScaleY(0.3f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(delay).setDuration(480)
                .setInterpolator(new OvershootInterpolator(2.4f)).start();
    }

    public static void slideInFromLeft(View v, long delay) {
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationX(-dp(v.getContext(), 28));
        v.animate().alpha(1f).translationX(0f).setStartDelay(delay).setDuration(450)
                .setInterpolator(new DecelerateInterpolator(1.8f)).start();
    }

    public static void fadeIn(View v, long delay) {
        v.setAlpha(0f);
        v.animate().alpha(1f).setStartDelay(delay).setDuration(400).start();
    }

    /** Endless gentle float (up/down) on a view. */
    public static ObjectAnimator float_(View v, float amplitudeDp, long duration) {
        ObjectAnimator a = ObjectAnimator.ofFloat(v, View.TRANSLATION_Y, 0f, -dp(v.getContext(), amplitudeDp), 0f);
        a.setDuration(duration);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        a.start();
        return a;
    }

    /** Endless heartbeat pulse. */
    public static ObjectAnimator pulse(View v, float to, long duration) {
        android.animation.PropertyValuesHolder sx = android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, to, 1f);
        android.animation.PropertyValuesHolder sy = android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, to, 1f);
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(v, sx, sy);
        a.setDuration(duration);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.start();
        return a;
    }

    /** Expanding fading ring, endless. Give it a ring-shaped view. */
    public static void ripple(final View ring, long duration, long delay) {
        android.animation.PropertyValuesHolder sx = android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, 0.6f, 1.8f);
        android.animation.PropertyValuesHolder sy = android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.6f, 1.8f);
        android.animation.PropertyValuesHolder al = android.animation.PropertyValuesHolder.ofFloat(View.ALPHA, 0.8f, 0f);
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(ring, sx, sy, al);
        a.setDuration(duration);
        a.setStartDelay(delay);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.start();
    }

    public static void rotateForever(View v, long duration) {
        ObjectAnimator a = ObjectAnimator.ofFloat(v, View.ROTATION, 0f, 360f);
        a.setDuration(duration);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.setInterpolator(new android.view.animation.LinearInterpolator());
        a.start();
    }

    public static void shake(View v) {
        ObjectAnimator a = ObjectAnimator.ofFloat(v, View.TRANSLATION_X, 0, -18, 18, -12, 12, -6, 6, 0);
        a.setDuration(420);
        a.start();
    }

    /** Counts a number up inside a TextView. */
    public static void countUp(final TextView tv, final float to, final int decimals, final String suffix, long duration) {
        ValueAnimator a = ValueAnimator.ofFloat(0f, to);
        a.setDuration(duration);
        a.setInterpolator(new DecelerateInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                float v = (Float) va.getAnimatedValue();
                tv.setText(String.format(Locale.US, "%." + decimals + "f", v) + suffix);
            }
        });
        a.start();
    }

    /** Typewriter effect. */
    public static void typewriter(final TextView tv, final String text, final long perChar) {
        tv.setText("");
        final int[] i = {0};
        final Runnable[] r = new Runnable[1];
        r[0] = new Runnable() {
            @Override
            public void run() {
                if (i[0] > text.length()) return;
                tv.setText(text.substring(0, i[0]));
                i[0]++;
                if (i[0] <= text.length()) tv.postDelayed(this, perChar);
            }
        };
        tv.post(r[0]);
    }

    /** Fades a view out and runs a task afterwards. */
    public static void fadeOut(final View v, final Runnable after) {
        v.animate().alpha(0f).setDuration(220).setListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                v.animate().setListener(null);
                if (after != null) after.run();
            }
        }).start();
    }
}
