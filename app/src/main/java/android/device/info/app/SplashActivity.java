package android.device.info.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.device.info.app.util.DeviceInfoProvider;
import android.device.info.app.util.Prefs;
import android.device.info.app.util.UI;
import android.device.info.app.views.MascotView;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

/** Animated launch screen. The permission gate appears here first, then the app opens. */
public class SplashActivity extends BaseActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean animDone;
    private boolean launched;

    @Override
    protected boolean gateReady() { return animDone; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(R.style.AppTheme);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        UI.edgeToEdge(this, true);
        new Prefs(this).addLaunch();

        // Warm up the GPU query off the main thread so the GPU page opens instantly later.
        new Thread(new Runnable() {
            @Override
            public void run() {
                DeviceInfoProvider.glInfo();
            }
        }).start();

        final ImageView logo = findViewById(R.id.logo);
        UI.round(logo, UI.dp(this, 30));
        final TextView title = findViewById(R.id.splashTitle);
        final TextView tag = findViewById(R.id.splashTagline);
        final View fill = findViewById(R.id.splashFill);
        final MascotView mascot = findViewById(R.id.splashMascot);

        // logo: spin + pop in
        logo.setScaleX(0f);
        logo.setScaleY(0f);
        logo.setRotation(-200f);
        logo.animate().scaleX(1f).scaleY(1f).rotation(0f).setDuration(900)
                .setInterpolator(new OvershootInterpolator(1.6f)).setStartDelay(150).start();
        UI.ripple(findViewById(R.id.ring1), 2000, 600);
        UI.ripple(findViewById(R.id.ring2), 2000, 1500);

        // title types itself out, tagline fades in
        title.setText("");
        tag.setAlpha(0f);
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                UI.typewriter(title, "Device info", 60);
                tag.animate().alpha(1f).setDuration(600).setStartDelay(500).start();
            }
        }, 700);

        // progress bar fills while Pixy runs in from the left
        fill.setPivotX(0f);
        fill.setScaleX(0f);
        ObjectAnimator bar = ObjectAnimator.ofFloat(fill, View.SCALE_X, 0f, 1f);
        bar.setDuration(2200);
        bar.setStartDelay(300);
        bar.setInterpolator(new DecelerateInterpolator(1.2f));
        bar.start();

        DisplayMetrics dm = getResources().getDisplayMetrics();
        final float w = dm.widthPixels;
        final float size = UI.dp(this, 96);
        mascot.setRunning(true);
        mascot.setFacingRight(true);
        mascot.setTranslationX(-size);
        ObjectAnimator run = ObjectAnimator.ofFloat(mascot, View.TRANSLATION_X, -size, (w - size) / 2f);
        run.setDuration(2200);
        run.setStartDelay(300);
        run.setInterpolator(new LinearInterpolator());
        run.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                mascot.setRunning(false);
                mascot.hop();
                mascot.wave();
                mascot.talkFor(900);
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        animDone = true;
                        checkGate();
                    }
                }, 900);
            }
        });
        run.start();
    }

    @Override
    protected void onPermissionsReady() {
        if (launched || !animDone) return;
        launched = true;
        startActivity(new Intent(this, MainActivity.class));
        overridePendingTransition(R.anim.fade_in_slow, R.anim.fade_out_slow);
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
