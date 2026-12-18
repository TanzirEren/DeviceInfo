package android.device.info.app;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

/** Quick tool - Screen Test: full-screen colours to spot dead pixels and burn-in. */
public class ScreenTestActivity extends Activity {

    private static final int[] COLORS = {0xFF000000, 0xFFFFFFFF, 0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFF00, 0xFF00FFFF, 0xFFFF00FF, 0xFF808080};
    private int index;
    private View root;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_screen_test);
        root = findViewById(R.id.stRoot);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        final TextView hint = findViewById(R.id.stHint);
        hint.animate().alpha(0f).setStartDelay(2500).setDuration(600).start();
        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int from = COLORS[index];
                index = (index + 1) % COLORS.length;
                ValueAnimator a = ValueAnimator.ofObject(new ArgbEvaluator(), from, COLORS[index]);
                a.setDuration(250);
                a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(ValueAnimator va) {
                        root.setBackgroundColor((Integer) va.getAnimatedValue());
                    }
                });
                a.start();
            }
        });
    }
}
