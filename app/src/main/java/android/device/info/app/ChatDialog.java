package android.device.info.app;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.device.info.app.util.BuddyBrain;
import android.device.info.app.util.Prefs;
import android.device.info.app.util.UI;
import android.device.info.app.views.MascotView;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Chat with Pixy, the always-smiling buddy. Slides up like a bottom sheet. */
public class ChatDialog extends Dialog {

    private final Activity activity;
    private final Prefs prefs;
    private final long sessionStart;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LinearLayout list;
    private ScrollView scroll;
    private EditText input;
    private MascotView mascot;
    private View root;

    public ChatDialog(Activity a, Prefs p, long sessionStartElapsed) {
        super(a, R.style.GateDialog);
        this.activity = a;
        this.prefs = p;
        this.sessionStart = sessionStartElapsed;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_chat);
        Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int h = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.82f);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, h);
            w.setGravity(Gravity.BOTTOM);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        root = findViewById(R.id.chatRoot);
        list = findViewById(R.id.chatList);
        scroll = findViewById(R.id.chatScroll);
        input = findViewById(R.id.chatInput);
        mascot = findViewById(R.id.chatMascot);

        findViewById(R.id.chatClose).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismiss();
            }
        });
        View send = findViewById(R.id.chatSend);
        UI.pressScale(send);
        send.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendTyped();
            }
        });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent e) {
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    sendTyped();
                    return true;
                }
                return false;
            }
        });

        LinearLayout chips = findViewById(R.id.chatChips);
        String[] quick = {"Battery", "RAM", "Storage", "Tell a joke", "Who am I?", "Tip", "Wi-Fi"};
        String[] asks = {"battery", "ram", "storage", "joke", "my name", "tip", "wifi"};
        LayoutInflater inf = LayoutInflater.from(getContext());
        for (int i = 0; i < quick.length; i++) {
            TextView chip = (TextView) inf.inflate(R.layout.item_chat_chip, chips, false);
            chip.setText(quick[i]);
            final String ask = asks[i];
            final String label = quick[i];
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    UI.haptic(v);
                    say(label, ask);
                }
            });
            UI.pressScale(chip);
            chips.addView(chip);
        }

        addBot(BuddyBrain.greeting(prefs) + " I'm Pixy! Ask me about your phone.");
        mascot.talkFor(1500);
        mascot.wave();
    }

    @Override
    public void show() {
        super.show();
        root.setTranslationY(activity.getResources().getDisplayMetrics().heightPixels);
        root.animate().translationY(0f).setDuration(480).setInterpolator(new DecelerateInterpolator(2f)).start();
    }

    private void sendTyped() {
        String t = input.getText().toString().trim();
        if (t.isEmpty()) {
            UI.shake(input);
            return;
        }
        input.setText("");
        say(t, t);
    }

    private void say(String shown, String query) {
        addMe(shown);
        final String q = query;
        final View typing = addTyping();
        mascot.hop();
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                list.removeView(typing);
                long secs = (SystemClock.elapsedRealtime() - sessionStart) / 1000;
                addBot(BuddyBrain.reply(activity, prefs, q, secs));
                mascot.talkFor(1400);
            }
        }, 800);
    }

    private void addMe(String text) {
        View v = LayoutInflater.from(getContext()).inflate(R.layout.item_chat_me, list, false);
        ((TextView) v.findViewById(R.id.chatText)).setText(text);
        list.addView(v);
        v.setAlpha(0f);
        v.setTranslationX(UI.dp(getContext(), 40));
        v.animate().alpha(1f).translationX(0f).setDuration(320).start();
        scrollDown();
    }

    private void addBot(String text) {
        View v = LayoutInflater.from(getContext()).inflate(R.layout.item_chat_bot, list, false);
        ((TextView) v.findViewById(R.id.chatText)).setText(text);
        list.addView(v);
        v.setAlpha(0f);
        v.setScaleX(0.8f);
        v.setScaleY(0.8f);
        v.setPivotX(0f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(380)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start();
        scrollDown();
    }

    private View addTyping() {
        View v = LayoutInflater.from(getContext()).inflate(R.layout.item_chat_typing, list, false);
        list.addView(v);
        int[] ids = {R.id.dot1, R.id.dot2, R.id.dot3};
        for (int i = 0; i < 3; i++) {
            View d = v.findViewById(ids[i]);
            ObjectAnimator a = ObjectAnimator.ofFloat(d, View.TRANSLATION_Y, 0f, -UI.dp(getContext(), 6), 0f);
            a.setDuration(600);
            a.setStartDelay(i * 150L);
            a.setRepeatCount(ValueAnimator.INFINITE);
            a.start();
        }
        scrollDown();
        return v;
    }

    private void scrollDown() {
        scroll.post(new Runnable() {
            @Override
            public void run() {
                scroll.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    @Override
    public void dismiss() {
        handler.removeCallbacksAndMessages(null);
        super.dismiss();
    }
}
