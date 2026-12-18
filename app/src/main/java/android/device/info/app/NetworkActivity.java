package android.device.info.app;

import android.device.info.app.util.DeviceInfoProvider;
import android.device.info.app.util.Item;
import android.device.info.app.util.UI;
import android.device.info.app.views.RingProgressView;
import android.device.info.app.views.SpeedGaugeView;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Feature 5 - Network & Speed Test: live signal ring, addresses and a gauge-based speed test. */
public class NetworkActivity extends ToolBase {

    private SpeedGaugeView gauge;
    private TextView phase, ping, down, up, type, detail, startText;
    private RingProgressView ring;
    private LinearLayout rows;
    private boolean running;
    private volatile boolean testing;
    private boolean active;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!active) return;
            refresh();
            handler.postDelayed(this, 2000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_network);
        setupHeader("Network & Speed", R.drawable.gi_network);
        gauge = findViewById(R.id.nwGauge);
        phase = findViewById(R.id.nwPhase);
        ping = findViewById(R.id.nwPing);
        down = findViewById(R.id.nwDown);
        up = findViewById(R.id.nwUp);
        type = findViewById(R.id.nwType);
        detail = findViewById(R.id.nwDetail);
        ring = findViewById(R.id.nwRing);
        rows = findViewById(R.id.nwRows);
        startText = findViewById(R.id.nwStartText);
        View start = findViewById(R.id.nwStart);
        UI.pressScale(start);
        start.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                UI.haptic(v);
                startTest();
            }
        });
        List<View> anim = new ArrayList<>();
        anim.add(findViewById(R.id.nwSpeedCard));
        anim.add(findViewById(R.id.nwSignalCard));
        anim.add(rows);
        UI.staggerIn(anim, 100, 120);
    }

    private void refresh() {
        DeviceInfoProvider.Net n = DeviceInfoProvider.net(this);
        type.setText(n.type);
        detail.setText(n.wifi ? n.ssid + " \u00B7 " + n.rssi + " dBm \u00B7 " + n.linkMbps + " Mbps" : (n.type.equals("Offline") ? "No connection" : "Signal details are shown for Wi-Fi"));
        ring.setProgress(n.wifi ? n.wifiFraction : (n.type.equals("Offline") ? 0f : 0.6f), true);

        List<Item> items = DeviceInfoProvider.category(this, "network");
        rows.removeAllViews();
        LayoutInflater inf = LayoutInflater.from(this);
        boolean addressSection = false;
        for (Item it : items) {
            if (it.header) {
                addressSection = it.label.equals("Addresses");
                continue;
            }
            if (!addressSection && !it.label.equals("Carrier") && !it.label.equals("Link speed") && !it.label.equals("Active network")
                    && !it.label.equals("Est. downlink") && !it.label.equals("Frequency")) continue;
            View row = inf.inflate(R.layout.item_info_row, rows, false);
            ((TextView) row.findViewById(R.id.rowLabel)).setText(it.label);
            ((TextView) row.findViewById(R.id.rowValue)).setText(it.value);
            rows.addView(row);
        }
    }

    private void startTest() {
        if (testing) return;
        testing = true;
        startText.setText("Testing...");
        ping.setText("-");
        down.setText("-");
        up.setText("-");
        gauge.setSpeed(0f);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    runTest();
                } catch (final Throwable t) {
                    post("Test failed. Check your connection.", 0);
                }
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        testing = false;
                        startText.setText("Test again");
                    }
                });
            }
        }).start();
    }

    private void post(final String text, final float speed) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                phase.setText(text);
                gauge.setSpeed(speed);
            }
        });
    }

    private void runTest() throws Exception {
        // 1) ping
        post("Measuring ping...", 0);
        long best = Long.MAX_VALUE, sum = 0;
        int ok = 0;
        for (int i = 0; i < 4; i++) {
            long t0 = System.nanoTime();
            HttpURLConnection c = (HttpURLConnection) new URL("https://www.gstatic.com/generate_204").openConnection();
            c.setConnectTimeout(5000);
            c.setReadTimeout(5000);
            c.setUseCaches(false);
            c.getResponseCode();
            c.disconnect();
            long ms = (System.nanoTime() - t0) / 1_000_000;
            if (i > 0) { // first request includes the TLS handshake
                best = Math.min(best, ms);
                sum += ms;
                ok++;
            }
        }
        final String pingText = ok > 0 ? String.valueOf(sum / ok) : "-";
        handler.post(new Runnable() {
            @Override
            public void run() {
                ping.setText(pingText);
            }
        });

        // 2) download for up to 8 s
        post("Testing download...", 0);
        HttpURLConnection d = (HttpURLConnection) new URL("https://speed.cloudflare.com/__down?bytes=60000000").openConnection();
        d.setConnectTimeout(6000);
        d.setReadTimeout(6000);
        d.setUseCaches(false);
        InputStream in = d.getInputStream();
        byte[] buf = new byte[64 * 1024];
        long start = System.nanoTime(), winStart = start, winBytes = 0, total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            total += n;
            winBytes += n;
            long now = System.nanoTime();
            if (now - winStart > 250_000_000L) {
                float mbps = winBytes * 8f / 1_000_000f / ((now - winStart) / 1e9f);
                post("Testing download...", mbps);
                winStart = now;
                winBytes = 0;
            }
            if (now - start > 8_000_000_000L) break;
        }
        in.close();
        d.disconnect();
        final float downMbps = total * 8f / 1_000_000f / ((System.nanoTime() - start) / 1e9f);
        handler.post(new Runnable() {
            @Override
            public void run() {
                down.setText(String.format(Locale.US, "%.1f", downMbps));
            }
        });
        post("Download done", downMbps);
        Thread.sleep(700);

        // 3) upload for up to 6 s
        post("Testing upload...", 0);
        float upMbps = 0f;
        try {
            HttpURLConnection u = (HttpURLConnection) new URL("https://speed.cloudflare.com/__up").openConnection();
            u.setDoOutput(true);
            u.setRequestMethod("POST");
            u.setConnectTimeout(6000);
            u.setReadTimeout(8000);
            u.setChunkedStreamingMode(64 * 1024);
            OutputStream out = u.getOutputStream();
            byte[] chunk = new byte[64 * 1024];
            long us = System.nanoTime(), uw = us, ub = 0, utotal = 0;
            while (System.nanoTime() - us < 6_000_000_000L && utotal < 40_000_000L) {
                out.write(chunk);
                utotal += chunk.length;
                ub += chunk.length;
                long now = System.nanoTime();
                if (now - uw > 250_000_000L) {
                    post("Testing upload...", ub * 8f / 1_000_000f / ((now - uw) / 1e9f));
                    uw = now;
                    ub = 0;
                }
            }
            upMbps = utotal * 8f / 1_000_000f / ((System.nanoTime() - us) / 1e9f);
            out.close();
            try {
                u.getResponseCode();
            } catch (Throwable ignored) {
            }
            u.disconnect();
        } catch (Throwable t) {
            upMbps = 0f;
        }
        final float upFinal = upMbps;
        handler.post(new Runnable() {
            @Override
            public void run() {
                up.setText(upFinal > 0 ? String.format(Locale.US, "%.1f", upFinal) : "n/a");
            }
        });
        post("Finished!", downMbps);
    }

    @Override
    protected void onResume() {
        super.onResume();
        active = true;
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        active = false;
        handler.removeCallbacks(tick);
        super.onPause();
    }
}
