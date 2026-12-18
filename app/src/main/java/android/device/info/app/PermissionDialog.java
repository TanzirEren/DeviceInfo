package android.device.info.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.app.Activity;
import android.app.Dialog;
import android.device.info.app.util.PermissionHelper;
import android.device.info.app.util.UI;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Animated, rounded "force" permission gate. Allow asks Android for every missing permission;
 * Exit closes the app. (Redesign of the original Foper alert dialog.)
 */
public class PermissionDialog extends Dialog {

    public interface Listener {
        void onAllow();
        void onExit();
    }

    private final Listener listener;
    private View card;
    private LinearLayout list;
    private final List<View> rows = new ArrayList<>();

    public PermissionDialog(Activity activity, Listener l) {
        super(activity, R.style.GateDialog);
        this.listener = l;
        setCancelable(false);
        setCanceledOnTouchOutside(false);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_permission);
        Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        card = findViewById(R.id.gateCard);
        list = findViewById(R.id.gateList);

        LayoutInflater inf = LayoutInflater.from(getContext());
        for (PermissionHelper.Group g : PermissionHelper.groups()) {
            View row = inf.inflate(R.layout.item_permission, list, false);
            ((ImageView) row.findViewById(R.id.permIcon)).setImageResource(g.icon);
            ((TextView) row.findViewById(R.id.permTitle)).setText(g.title);
            ((TextView) row.findViewById(R.id.permReason)).setText(g.reason);
            row.setTag(g);
            list.addView(row);
            rows.add(row);
        }

        View allow = findViewById(R.id.gateAllow);
        UI.pressScale(allow);
        allow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                UI.haptic(v);
                if (listener != null) listener.onAllow();
            }
        });
        View exit = findViewById(R.id.gateExit);
        UI.pressScale(exit);
        exit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listener != null) listener.onExit();
            }
        });
        refresh();
    }

    /** Re-reads which permissions are already granted and animates the tick marks. */
    public void refresh() {
        for (View row : rows) {
            PermissionHelper.Group g = (PermissionHelper.Group) row.getTag();
            ImageView st = row.findViewById(R.id.permStatus);
            boolean ok = PermissionHelper.isGranted(getContext(), g);
            st.setColorFilter(ok ? 0xFF22C55E : 0xFFD6D0EA);
            if (ok && st.getTag() == null) {
                st.setTag("done");
                UI.popIn(st, 0);
            }
        }
    }

    @Override
    public void show() {
        super.show();
        refresh();
        card.setAlpha(0f);
        card.setScaleX(0.78f);
        card.setScaleY(0.78f);
        card.setTranslationY(UI.dp(getContext(), 60));
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setDuration(520)
                .setInterpolator(new OvershootInterpolator(1.3f)).start();

        View hero = findViewById(R.id.gateHero);
        UI.popIn(hero, 250);
        UI.pulse(hero, 1.08f, 1600);
        UI.ripple(findViewById(R.id.gateRing1), 2200, 0);
        UI.ripple(findViewById(R.id.gateRing2), 2200, 1100);

        UI.slideInFromLeft(findViewById(R.id.gateTitle), 300);
        UI.fadeIn(findViewById(R.id.gateSub), 380);
        long d = 450;
        for (View row : rows) {
            UI.slideInFromLeft(row, d);
            d += 120;
        }
        UI.riseIn(findViewById(R.id.gateAllow), d);
        UI.fadeIn(findViewById(R.id.gateExit), d + 100);
    }

    public void dismissAnimated(final Runnable after) {
        if (card == null || !isShowing()) {
            if (after != null) after.run();
            return;
        }
        card.animate().alpha(0f).scaleX(0.85f).scaleY(0.85f).setDuration(220).setListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                card.animate().setListener(null);
                try {
                    dismiss();
                } catch (Throwable ignored) {
                }
                if (after != null) after.run();
            }
        }).start();
    }
}
