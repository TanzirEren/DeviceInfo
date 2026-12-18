package android.device.info.app;

import android.device.info.app.util.DeviceInfoProvider;
import android.device.info.app.util.Fmt;
import android.device.info.app.util.UI;
import android.device.info.app.views.LiveGraphView;
import android.net.TrafficStats;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Feature 1 - Live Monitor: scrolling graphs for CPU clock, RAM, battery heat and network. */
public class MonitorActivity extends ToolBase {

    private LiveGraphView gCpu, gRam, gTemp, gNet;
    private TextView vCpu, vRam, vTemp, vNet;
    private final List<View> coreFills = new ArrayList<>();
    private final List<TextView> coreTexts = new ArrayList<>();
    private long lastRx, lastTime;
    private boolean running;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            update();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_monitor);
        setupHeader("Live Monitor", R.drawable.gi_monitor);
        LinearLayout list = findViewById(R.id.monitorList);
        LayoutInflater inf = LayoutInflater.from(this);
        View[] cards = new View[4];
        int[] icons = {R.drawable.gi_cpu, R.drawable.gi_memory, R.drawable.gi_battery, R.drawable.gi_network};
        String[] titles = {"CPU clock", "RAM usage", "Battery temperature", "Network download"};
        int[] colors = {0xFF3B82F6, 0xFF8B5CF6, 0xFFF97316, 0xFF06B6D4};
        LiveGraphView[] gs = new LiveGraphView[4];
        TextView[] vs = new TextView[4];
        for (int i = 0; i < 4; i++) {
            View c = inf.inflate(R.layout.item_graph_card, list, false);
            ((ImageView) c.findViewById(R.id.gcIcon)).setImageResource(icons[i]);
            ((TextView) c.findViewById(R.id.gcTitle)).setText(titles[i]);
            gs[i] = c.findViewById(R.id.gcGraph);
            gs[i].setColor(colors[i]);
            vs[i] = c.findViewById(R.id.gcValue);
            list.addView(c, i);
            cards[i] = c;
        }
        gCpu = gs[0]; gRam = gs[1]; gTemp = gs[2]; gNet = gs[3];
        vCpu = vs[0]; vRam = vs[1]; vTemp = vs[2]; vNet = vs[3];

        LinearLayout cores = findViewById(R.id.coreList);
        int dp8 = UI.dpi(this, 8);
        for (int i = 0; i < DeviceInfoProvider.cores(); i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp8, 0, dp8);
            TextView name = new TextView(this);
            name.setText("Core " + i);
            name.setTextColor(0xFF4A4466);
            name.setTextSize(13f);
            row.addView(name, new LinearLayout.LayoutParams(UI.dpi(this, 56), LinearLayout.LayoutParams.WRAP_CONTENT));
            FrameLayout track = new FrameLayout(this);
            track.setBackgroundResource(R.drawable.bg_progress_track);
            View fill = new View(this);
            fill.setBackgroundResource(R.drawable.bg_pill_primary);
            fill.setPivotX(0f);
            fill.setScaleX(0f);
            track.addView(fill, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, UI.dpi(this, 10), 1f);
            row.addView(track, tl);
            TextView mhz = new TextView(this);
            mhz.setTextColor(0xFF1B1530);
            mhz.setTextSize(12.5f);
            mhz.setGravity(Gravity.END);
            row.addView(mhz, new LinearLayout.LayoutParams(UI.dpi(this, 78), LinearLayout.LayoutParams.WRAP_CONTENT));
            cores.addView(row);
            coreFills.add(fill);
            coreTexts.add(mhz);
        }

        List<View> anim = new ArrayList<>();
        for (View c : cards) anim.add(c);
        anim.add(findViewById(R.id.coreCard));
        UI.staggerIn(anim, 100, 90);
        lastRx = TrafficStats.getTotalRxBytes();
        lastTime = System.currentTimeMillis();
    }

    private void update() {
        float cpu = DeviceInfoProvider.cpuFreqRatio();
        if (cpu >= 0) {
            gCpu.addPoint(cpu);
            vCpu.setText(Fmt.pct(cpu));
        } else {
            gCpu.addPoint(0f);
            vCpu.setText("n/a");
        }
        DeviceInfoProvider.Mem m = DeviceInfoProvider.mem(this);
        gRam.addPoint(m.usedFraction());
        vRam.setText(Fmt.pct(m.usedFraction()));

        DeviceInfoProvider.Batt b = DeviceInfoProvider.battery(this);
        gTemp.addPoint((b.tempC - 15f) / 45f);
        vTemp.setText(Fmt.f1(b.tempC) + " \u00B0C");

        long now = System.currentTimeMillis();
        long rx = TrafficStats.getTotalRxBytes();
        float rate = 0f;
        if (rx != TrafficStats.UNSUPPORTED && lastRx != TrafficStats.UNSUPPORTED && now > lastTime) {
            rate = (rx - lastRx) * 1000f / (now - lastTime);
        }
        lastRx = rx;
        lastTime = now;
        gNet.addPoint((float) Math.sqrt(Math.max(0f, rate) / 10_000_000f));
        vNet.setText(rate >= 1_000_000 ? Fmt.f1(rate / 1_000_000f) + " MB/s" : Math.round(rate / 1000f) + " KB/s");

        for (int i = 0; i < coreFills.size(); i++) {
            long cur = DeviceInfoProvider.coreFreq(i, "scaling_cur_freq");
            long max = DeviceInfoProvider.coreFreq(i, "cpuinfo_max_freq");
            View f = coreFills.get(i);
            if (cur > 0 && max > 0) {
                f.animate().scaleX(Math.min(1f, (float) cur / max)).setDuration(600).start();
                coreTexts.get(i).setText(Fmt.mhz(cur));
            } else {
                coreTexts.get(i).setText("n/a");
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        running = true;
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        running = false;
        handler.removeCallbacks(tick);
        super.onPause();
    }
}
