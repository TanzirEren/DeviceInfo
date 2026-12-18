package android.device.info.app;

import android.device.info.app.util.DeviceInfoProvider;
import android.device.info.app.util.Fmt;
import android.device.info.app.util.UI;
import android.device.info.app.views.RingProgressView;
import android.device.info.app.views.WaveBatteryView;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Feature 2 - Battery Doctor: live level, charging speed, health score and tips. */
public class BatteryActivity extends ToolBase {

    private WaveBatteryView battery;
    private RingProgressView scoreRing;
    private TextView state, speed, score, scoreText;
    private LinearLayout metrics, tips;
    private final List<TextView> metricValues = new ArrayList<>();
    private boolean running;
    private int lastScore = -1;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            update();
            handler.postDelayed(this, 2000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_battery);
        setupHeader("Battery Doctor", R.drawable.gi_battery);
        battery = findViewById(R.id.batView);
        scoreRing = findViewById(R.id.batScoreRing);
        scoreRing.setColors(0xFF34D399, 0xFF10B981);
        state = findViewById(R.id.batState);
        speed = findViewById(R.id.batSpeed);
        score = findViewById(R.id.batScore);
        scoreText = findViewById(R.id.batScoreText);
        metrics = findViewById(R.id.batMetrics);
        tips = findViewById(R.id.batTips);

        String[] names = {"Temperature", "Voltage", "Current", "Health", "Power source", "Charge cycles"};
        LayoutInflater inf = LayoutInflater.from(this);
        for (String n : names) {
            View row = inf.inflate(R.layout.item_info_row, metrics, false);
            ((TextView) row.findViewById(R.id.rowLabel)).setText(n);
            metricValues.add((TextView) row.findViewById(R.id.rowValue));
            metrics.addView(row);
        }
        List<View> anim = new ArrayList<>();
        anim.add(findViewById(R.id.batHero));
        anim.add(findViewById(R.id.batScoreCard));
        anim.add(metrics);
        UI.staggerIn(anim, 100, 120);
    }

    private int healthScore(DeviceInfoProvider.Batt b) {
        int s = 100;
        if (b.healthInt != android.os.BatteryManager.BATTERY_HEALTH_GOOD) s -= 35;
        if (b.tempC > 45) s -= 25;
        else if (b.tempC > 40) s -= 12;
        else if (b.tempC < 5) s -= 8;
        if (!b.charging && b.voltage > 0 && b.voltage < 3500) s -= 10;
        if (b.cycles > 500) s -= 15;
        else if (b.cycles > 300) s -= 8;
        return Math.max(5, Math.min(100, s));
    }

    private void update() {
        DeviceInfoProvider.Batt b = DeviceInfoProvider.battery(this);
        battery.setLevel(b.level, b.charging);
        state.setText(Fmt.pct(b.level) + " \u00B7 " + b.status);
        int ma = DeviceInfoProvider.currentMa(this);
        if (b.charging && ma > 0) {
            String cls = ma < 500 ? "Slow" : ma < 1500 ? "Normal" : ma < 3000 ? "Fast" : "Super fast";
            speed.setText("Charging at " + ma + " mA \u00B7 " + cls);
        } else if (!b.charging && ma > 0) {
            speed.setText("Using " + ma + " mA right now");
        } else {
            speed.setText(b.plug);
        }

        int sc = healthScore(b);
        if (sc != lastScore) {
            lastScore = sc;
            scoreRing.setProgress(sc / 100f, true);
            scoreRing.setColors(sc >= 80 ? 0xFF34D399 : sc >= 50 ? 0xFFFBBF24 : 0xFFF87171, sc >= 80 ? 0xFF10B981 : sc >= 50 ? 0xFFF59E0B : 0xFFEF4444);
            UI.countUp(score, sc, 0, "", 900);
            scoreText.setText(sc >= 80 ? "Excellent. Your battery is in great shape." : sc >= 50 ? "Fair. Check the tips below." : "Needs care. Follow the tips below.");
        }

        String[] vals = {Fmt.f1(b.tempC) + " \u00B0C", b.voltage + " mV", ma > 0 ? ma + " mA" : "n/a", b.health, b.plug,
                b.cycles >= 0 ? String.valueOf(b.cycles) : "n/a"};
        for (int i = 0; i < vals.length; i++) metricValues.get(i).setText(vals[i]);
        buildTips(b);
    }

    private void buildTips(DeviceInfoProvider.Batt b) {
        List<Object[]> t = new ArrayList<>();
        if (b.tempC > 40) t.add(new Object[]{R.drawable.gi_bolt, "Battery is warm (" + Fmt.f1(b.tempC) + "\u00B0C). Remove the case and stop heavy use until it cools."});
        if (b.level < 0.2f && !b.charging) t.add(new Object[]{R.drawable.gi_battery, "Battery is low. Plug in soon, deep discharges age the cell."});
        if (b.level >= 0.95f && b.charging) t.add(new Object[]{R.drawable.gi_battery, "Almost full. Unplug at 80-90% to keep the battery healthy longer."});
        if (b.healthInt != android.os.BatteryManager.BATTERY_HEALTH_GOOD) t.add(new Object[]{R.drawable.gi_security, "Android reports '" + b.health + "' health. Consider a battery check at a service centre."});
        t.add(new Object[]{R.drawable.gi_display, "Lower screen brightness and a shorter timeout save the most power."});
        t.add(new Object[]{R.drawable.gi_network, "Turn off Wi-Fi, Bluetooth and GPS when you don't need them."});
        t.add(new Object[]{R.drawable.gi_battery, "Keeping charge between 20% and 80% makes the battery last years longer."});
        if (tips.getChildCount() == t.size()) {
            boolean same = true;
            for (int i = 0; i < t.size() && same; i++) {
                TextView tv = tips.getChildAt(i).findViewById(R.id.tipText);
                same = tv.getText().toString().equals(t.get(i)[1]);
            }
            if (same) return;
        }
        tips.removeAllViews();
        LayoutInflater inf = LayoutInflater.from(this);
        List<View> anim = new ArrayList<>();
        for (Object[] o : t) {
            View v = inf.inflate(R.layout.item_tip, tips, false);
            ((ImageView) v.findViewById(R.id.tipIcon)).setImageResource((Integer) o[0]);
            ((TextView) v.findViewById(R.id.tipText)).setText((String) o[1]);
            tips.addView(v);
            anim.add(v);
        }
        UI.staggerIn(anim, 0, 80);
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
