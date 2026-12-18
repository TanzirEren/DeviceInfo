package android.device.info.app;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.device.info.app.util.BuddyBrain;
import android.device.info.app.util.DeviceInfoProvider;
import android.device.info.app.util.Prefs;
import android.device.info.app.util.UI;
import android.device.info.app.views.MascotView;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/** Host for the four tabs (Home, Info, Tools, Profile) plus Pixy the buddy. */
public class MainActivity extends BaseActivity {

    private static final int MUTED = 0xFF9A94B5;

    private Prefs prefs;
    private final View[] pages = new View[4];
    private final ImageView[] tabIcons = new ImageView[4];
    private HomePage home;
    private InfoPage info;
    private ToolsPage tools;
    private ProfilePage profile;
    private BuddyController buddy;
    private View indicator, nav;
    private int current = -1;
    private long sessionStart;
    private long resumedAt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = new Prefs(this);
        sessionStart = SystemClock.elapsedRealtime();

        pages[0] = findViewById(R.id.pageHome);
        pages[1] = findViewById(R.id.pageInfo);
        pages[2] = findViewById(R.id.pageTools);
        pages[3] = findViewById(R.id.pageProfile);
        int[] tabs = {R.id.tab0, R.id.tab1, R.id.tab2, R.id.tab3};
        int[] icons = {R.id.tabIcon0, R.id.tabIcon1, R.id.tabIcon2, R.id.tabIcon3};
        for (int i = 0; i < 4; i++) {
            tabIcons[i] = findViewById(icons[i]);
            final int idx = i;
            View t = findViewById(tabs[i]);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    UI.haptic(v);
                    selectTab(idx);
                }
            });
        }
        nav = findViewById(R.id.nav);
        indicator = findViewById(R.id.navIndicator);

        home = new HomePage(this, pages[0]);
        info = new InfoPage(this, pages[1]);
        tools = new ToolsPage(this, pages[2]);
        profile = new ProfilePage(this, pages[3]);

        buddy = new BuddyController(this, findViewById(R.id.mainRoot), (MascotView) findViewById(R.id.buddy),
                (TextView) findViewById(R.id.buddyBubble), prefs, sessionStart);

        nav.post(new Runnable() {
            @Override
            public void run() {
                selectTab(0);
                UI.popIn(nav, 100);
            }
        });
    }

    public BuddyController buddy() { return buddy; }

    public void selectTab(final int i) {
        if (i == current) return;
        final int prev = current;
        current = i;
        UI.edgeToEdge(this, i == 0);

        // slide the pill indicator
        float tabW = nav.getWidth() / 4f;
        float x = i * tabW + (tabW - indicator.getWidth()) / 2f;
        if (prev < 0) indicator.setTranslationX(x);
        else indicator.animate().translationX(x).setDuration(420).setInterpolator(new OvershootInterpolator(1.4f)).start();
        for (int k = 0; k < 4; k++) tint(tabIcons[k], k == i);

        // cross-slide the pages
        final View in = pages[i];
        float dir = prev < 0 || i > prev ? 1f : -1f;
        in.setVisibility(View.VISIBLE);
        in.setAlpha(0f);
        in.setTranslationX(dir * UI.dp(this, 48));
        in.animate().alpha(1f).translationX(0f).setDuration(380).start();
        if (prev >= 0) {
            final View out = pages[prev];
            out.animate().alpha(0f).translationX(-dir * UI.dp(this, 48)).setDuration(260).withEndAction(new Runnable() {
                @Override
                public void run() {
                    if (current != prev) {
                        out.setVisibility(View.GONE);
                        out.setTranslationX(0f);
                    }
                }
            }).start();
        }
        switch (i) {
            case 0: home.onShow(); break;
            case 1: info.onShow(); break;
            case 2: tools.onShow(); break;
            default: profile.onShow(); break;
        }
        if (prev >= 0 && buddy != null) {
            buddy.say(BuddyBrain.tabLine(i, prefs), 3200);
        }
    }

    private void tint(final ImageView v, boolean selected) {
        int to = selected ? 0xFFFFFFFF : MUTED;
        int from = selected ? MUTED : 0xFFFFFFFF;
        ValueAnimator a = ValueAnimator.ofObject(new ArgbEvaluator(), from, to);
        a.setDuration(300);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator va) {
                v.setColorFilter((Integer) va.getAnimatedValue());
            }
        });
        a.start();
        v.animate().scaleX(selected ? 1.15f : 1f).scaleY(selected ? 1.15f : 1f).setDuration(300).start();
    }

    public void openCategory(String id) {
        Intent i = new Intent(this, CategoryActivity.class);
        i.putExtra("id", id);
        startActivity(i);
    }

    public void openChat() {
        new ChatDialog(this, prefs, sessionStart).show();
    }

    public void shareReport() {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "Device info report");
        send.putExtra(Intent.EXTRA_TEXT, DeviceInfoProvider.fullReport(this));
        startActivity(Intent.createChooser(send, "Share device report"));
    }

    public void onProfileChanged() {
        home.refreshGreeting();
        buddy.say("Nice look, " + prefs.handle() + "! \uD83D\uDE0D", 3500);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumedAt = SystemClock.elapsedRealtime();
        if (home != null) home.onResume();
        if (buddy != null) buddy.start();
        if (profile != null && current == 3) profile.bind();
    }

    @Override
    protected void onPause() {
        long secs = (SystemClock.elapsedRealtime() - resumedAt) / 1000;
        if (resumedAt > 0 && secs > 0) prefs.addSeconds(secs);
        resumedAt = 0;
        if (home != null) home.onPause();
        if (buddy != null) buddy.stop();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (tools != null) tools.destroy();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (current > 0) selectTab(0);
        else super.onBackPressed();
    }
}
