package android.device.info.app;

import android.content.Context;
import android.device.info.app.util.BuddyBrain;
import android.device.info.app.util.DeviceInfoProvider;
import android.device.info.app.util.Fmt;
import android.device.info.app.util.Prefs;
import android.device.info.app.util.UI;
import android.device.info.app.views.RingProgressView;
import android.graphics.Point;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.transition.TransitionManager;
import android.view.Display;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Purple dashboard: greeting, six live ring cards and quick-fact chips. */
public class HomePage {

    private static final int[][] RING = {
            {0xFF34D399, 0xFF10B981}, {0xFFA78BFA, 0xFF7C3AED}, {0xFFFB923C, 0xFFF43F5E},
            {0xFF60A5FA, 0xFF2563EB}, {0xFF22D3EE, 0xFF0891B2}, {0xFFF472B6, 0xFFDB2777}};
    private static final String[] IDS = {"battery", "memory", "storage", "cpu", "network", "display"};
    private static final String[] TITLES = {"Battery", "Memory", "Storage", "Processor", "Network", "Display"};
    private static final int[] ICONS = {R.drawable.gi_battery, R.drawable.gi_memory, R.drawable.gi_storage,
            R.drawable.gi_cpu, R.drawable.gi_network, R.drawable.gi_display};

    private final MainActivity act;
    private final Context ctx;
    private final View root;
    private final Prefs prefs;
    private final GridLayout grid;
    private final View[] cards = new View[6];
    private final RingProgressView[] rings = new RingProgressView[6];
    private final TextView[] subs = new TextView[6];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView uptimeChip;
    private boolean gridMode;
    private boolean running;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            update(true);
            handler.postDelayed(this, 2500);
        }
    };

    public HomePage(MainActivity a, View root) {
        this.act = a;
        this.ctx = a;
        this.root = root;
        this.prefs = new Prefs(a);
        this.grid = root.findViewById(R.id.dashGrid);
        gridMode = prefs.gridMode();
        UI.statusSpacer(a, root.findViewById(R.id.homeStatus));

        refreshGreeting();
        buildCards();
        buildChips();

        final View timeBtn = root.findViewById(R.id.homeTimeBtn);
        UI.pressScale(timeBtn);
        timeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                UI.haptic(v);
                v.animate().rotationBy(360f).setDuration(700).start();
                act.buddy().say(BuddyBrain.greeting(prefs), 4000);
            }
        });
        root.findViewById(R.id.homeMenu).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                act.selectTab(1);
            }
        });
        View g = root.findViewById(R.id.homeGridBtn);
        View l = root.findViewById(R.id.homeListBtn);
        UI.pressScale(g);
        UI.pressScale(l);
        g.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setGridMode(true);
            }
        });
        l.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setGridMode(false);
            }
        });
        applyLayout(false);
    }

    public void refreshGreeting() {
        ((TextView) root.findViewById(R.id.homeHello)).setText("Hello " + prefs.firstName() + ",");
        ((ImageView) root.findViewById(R.id.homeTimeIcon)).setImageResource(
                BuddyBrain.timeEmoji().equals("sun") ? R.drawable.ic_sun : R.drawable.ic_moon);
    }

    private void buildCards() {
        LayoutInflater inf = LayoutInflater.from(ctx);
        for (int i = 0; i < 6; i++) {
            View c = inf.inflate(R.layout.item_dash_card, grid, false);
            ((ImageView) c.findViewById(R.id.dashIcon)).setImageResource(ICONS[i]);
            ((TextView) c.findViewById(R.id.dashTitle)).setText(TITLES[i]);
            rings[i] = c.findViewById(R.id.dashRing);
            rings[i].setColors(RING[i][0], RING[i][1]);
            subs[i] = c.findViewById(R.id.dashSub);
            UI.pressScale(c);
            final String id = IDS[i];
            c.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.openCategory(id);
                }
            });
            cards[i] = c;
            grid.addView(c);
        }
    }

    private void buildChips() {
        LinearLayout row = root.findViewById(R.id.chipRow);
        LayoutInflater inf = LayoutInflater.from(ctx);
        DeviceInfoProvider.Mem m = DeviceInfoProvider.mem(ctx);
        String[][] chips = {
                {Build.MODEL, "Model"},
                {"Android " + Build.VERSION.RELEASE, "API " + Build.VERSION.SDK_INT},
                {DeviceInfoProvider.cores() + " cores", "Processor"},
                {Fmt.size(ctx, m.total), "Total RAM"},
                {Fmt.duration(SystemClock.elapsedRealtime()), "Uptime"}};
        int[] icons = {R.drawable.gi_device, R.drawable.gi_system, R.drawable.gi_cpu, R.drawable.gi_memory, R.drawable.gi_bolt};
        for (int i = 0; i < chips.length; i++) {
            View c = inf.inflate(R.layout.item_chip, row, false);
            ((ImageView) c.findViewById(R.id.chipIcon)).setImageResource(icons[i]);
            ((TextView) c.findViewById(R.id.chipValue)).setText(chips[i][0]);
            ((TextView) c.findViewById(R.id.chipLabel)).setText(chips[i][1]);
            if (i == 4) uptimeChip = c.findViewById(R.id.chipValue);
            row.addView(c);
        }
    }

    private void setGridMode(boolean g) {
        if (g == gridMode) return;
        gridMode = g;
        prefs.setGridMode(g);
        TransitionManager.beginDelayedTransition(grid);
        applyLayout(true);
    }

    private void applyLayout(boolean animate) {
        grid.setColumnCount(gridMode ? 2 : 1);
        int m = UI.dpi(ctx, 7);
        for (View c : cards) {
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.height = GridLayout.LayoutParams.WRAP_CONTENT;
            lp.setMargins(m, m, m, m);
            c.setLayoutParams(lp);
        }
        root.findViewById(R.id.homeGridBtn).setAlpha(gridMode ? 1f : 0.5f);
        root.findViewById(R.id.homeListBtn).setAlpha(gridMode ? 0.5f : 1f);
    }

    /** Fills the rings and subtitles. */
    public void update(boolean animate) {
        try {
            DeviceInfoProvider.Batt b = DeviceInfoProvider.battery(ctx);
            rings[0].setProgress(b.level, animate);
            subs[0].setText(Fmt.pct(b.level) + " \u00B7 " + b.status);

            DeviceInfoProvider.Mem m = DeviceInfoProvider.mem(ctx);
            rings[1].setProgress(m.usedFraction(), animate);
            subs[1].setText(Fmt.pct(m.usedFraction()) + " used \u00B7 " + Fmt.size(ctx, m.total));

            DeviceInfoProvider.Space s = DeviceInfoProvider.internal();
            rings[2].setProgress(s.usedFraction(), animate);
            subs[2].setText(Fmt.size(ctx, s.free) + " free");

            float cf = DeviceInfoProvider.cpuFreqRatio();
            rings[3].setProgress(cf >= 0 ? cf : DeviceInfoProvider.cores() / 12f, animate);
            subs[3].setText(DeviceInfoProvider.cores() + " cores" + (cf >= 0 ? " \u00B7 " + Fmt.pct(cf) + " clock" : ""));

            DeviceInfoProvider.Net n = DeviceInfoProvider.net(ctx);
            rings[4].setProgress(n.wifi ? n.wifiFraction : (n.type.equals("Offline") ? 0f : 0.5f), animate);
            subs[4].setText(n.type + (n.wifi && n.rssi > -127 ? " \u00B7 " + n.rssi + " dBm" : ""));

            WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
            Display d = wm.getDefaultDisplay();
            Point p = new Point();
            d.getRealSize(p);
            rings[5].setProgress(Math.min(1f, d.getRefreshRate() / 120f), animate);
            subs[5].setText(p.x + "x" + p.y + " \u00B7 " + Math.round(d.getRefreshRate()) + " Hz");

            if (uptimeChip != null) uptimeChip.setText(Fmt.duration(SystemClock.elapsedRealtime()));
        } catch (Throwable ignored) {
        }
    }

    public void onShow() {
        List<View> list = new ArrayList<>();
        list.add(root.findViewById(R.id.homeHello));
        list.add(root.findViewById(R.id.homeHero));
        UI.staggerIn(list, 50, 110);
        List<View> cs = new ArrayList<>();
        for (View c : cards) cs.add(c);
        UI.staggerIn(cs, 260, 90);
        update(true);
    }

    public void onResume() {
        running = true;
        refreshGreeting();
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 2500);
    }

    public void onPause() {
        running = false;
        handler.removeCallbacks(tick);
    }
}
