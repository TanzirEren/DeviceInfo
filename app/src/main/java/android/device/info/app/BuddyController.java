package android.device.info.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.device.info.app.util.BuddyBrain;
import android.device.info.app.util.Prefs;
import android.device.info.app.util.UI;
import android.device.info.app.views.MascotView;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

import java.util.Random;

/**
 * Pixy lives on top of the main screen: it idles, runs around the screen every now and then and
 * says things that depend on the user's tag, the time of day and how long the app has been open.
 */
public class BuddyController {

    private final Activity act;
    private final View root;
    private final MascotView buddy;
    private final TextView bubble;
    private final Prefs prefs;
    private final long sessionStart;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private boolean active;
    private ObjectAnimator runAnim;
    private float size;

    private final Runnable wander = new Runnable() {
        @Override
        public void run() {
            if (!active) return;
            float max = root.getWidth() - size - UI.dp(act, 12);
            float x = UI.dp(act, 8) + rnd.nextFloat() * Math.max(0f, max - UI.dp(act, 8));
            runTo(x, new Runnable() {
                @Override
                public void run() {
                    buddy.hop();
                    if (rnd.nextInt(3) != 0) say(randomLine(), 4200);
                }
            });
            handler.postDelayed(this, 12000 + rnd.nextInt(9000));
        }
    };

    private final Runnable minuteTick = new Runnable() {
        @Override
        public void run() {
            if (!active) return;
            long secs = (SystemClock.elapsedRealtime() - sessionStart) / 1000;
            long m = secs / 60;
            if (m == 1 || m == 5 || m == 10 || m == 30) say(BuddyBrain.usageLine(prefs, secs), 5000);
            handler.postDelayed(this, 60000);
        }
    };

    public BuddyController(Activity a, View root, MascotView buddy, TextView bubble, Prefs p, long sessionStart) {
        this.act = a;
        this.root = root;
        this.buddy = buddy;
        this.bubble = bubble;
        this.prefs = p;
        this.sessionStart = sessionStart;
        this.size = UI.dp(a, 78);
        buddy.setClickable(true);
        buddy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                buddy.hop();
                buddy.wave();
                buddy.talkFor(700);
                ((MainActivity) act).openChat();
            }
        });
    }

    private String randomLine() {
        switch (rnd.nextInt(3)) {
            case 0: return BuddyBrain.batteryLine(act);
            case 1: return BuddyBrain.greeting(prefs);
            default: return BuddyBrain.usageLine(prefs, (SystemClock.elapsedRealtime() - sessionStart) / 1000);
        }
    }

    public void start() {
        active = true;
        root.post(new Runnable() {
            @Override
            public void run() {
                if (buddy.getTag() == null) {
                    buddy.setTag("placed");
                    buddy.setFacingRight(false);
                    buddy.setTranslationX(root.getWidth() - size - UI.dp(act, 14));
                    buddy.setTranslationY(UI.dp(act, 120));
                    buddy.animate().translationY(0f).setDuration(700).setInterpolator(new OvershootInterpolator(1.6f)).start();
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            buddy.wave();
                            say(BuddyBrain.greeting(prefs), 4500);
                        }
                    }, 900);
                }
            }
        });
        handler.removeCallbacks(wander);
        handler.removeCallbacks(minuteTick);
        handler.postDelayed(wander, 9000);
        handler.postDelayed(minuteTick, 60000);
    }

    public void stop() {
        active = false;
        handler.removeCallbacksAndMessages(null);
        if (runAnim != null) runAnim.cancel();
        buddy.setRunning(false);
        bubble.setVisibility(View.INVISIBLE);
    }

    public void hopNow() {
        buddy.hop();
        buddy.wave();
    }

    private void placeBubble() {
        float w = bubble.getWidth();
        float x = buddy.getTranslationX() + size / 2f - w / 2f;
        x = Math.max(UI.dp(act, 8), Math.min(root.getWidth() - w - UI.dp(act, 8), x));
        bubble.setTranslationX(x);
    }

    /** Pixy runs to x, then calls [done]. */
    public void runTo(float x, final Runnable done) {
        if (runAnim != null) runAnim.cancel();
        float from = buddy.getTranslationX();
        float dist = Math.abs(x - from);
        if (dist < UI.dp(act, 20)) {
            if (done != null) done.run();
            return;
        }
        buddy.setFacingRight(x > from);
        buddy.setRunning(true);
        runAnim = ObjectAnimator.ofFloat(buddy, View.TRANSLATION_X, from, x);
        runAnim.setDuration((long) (dist / UI.dp(act, 230) * 1000));
        runAnim.setInterpolator(new LinearInterpolator());
        runAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                if (bubble.getVisibility() == View.VISIBLE) placeBubble();
            }
        });
        runAnim.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(Animator a) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator a) {
                buddy.setRunning(false);
                if (!cancelled && done != null) done.run();
            }
        });
        runAnim.start();
    }

    /** Shows a speech bubble over Pixy for [ms]. */
    public void say(String text, long ms) {
        handler.removeCallbacks(hideBubble);
        bubble.setText(text);
        bubble.setVisibility(View.INVISIBLE);
        bubble.post(new Runnable() {
            @Override
            public void run() {
                placeBubble();
                bubble.setPivotX(bubble.getWidth() / 2f);
                bubble.setPivotY(bubble.getHeight());
                bubble.setScaleX(0.4f);
                bubble.setScaleY(0.4f);
                bubble.setAlpha(0f);
                bubble.setVisibility(View.VISIBLE);
                bubble.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(380)
                        .setInterpolator(new OvershootInterpolator(2f)).start();
            }
        });
        buddy.talkFor(Math.min(ms, text.length() * 60L));
        handler.postDelayed(hideBubble, ms);
    }

    private final Runnable hideBubble = new Runnable() {
        @Override
        public void run() {
            bubble.animate().alpha(0f).scaleX(0.6f).scaleY(0.6f).setDuration(260).withEndAction(new Runnable() {
                @Override
                public void run() {
                    bubble.setVisibility(View.INVISIBLE);
                }
            }).start();
        }
    };
}
