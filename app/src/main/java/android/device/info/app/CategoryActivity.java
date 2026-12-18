package android.device.info.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.device.info.app.util.DeviceInfoProvider;
import android.device.info.app.util.Item;
import android.device.info.app.util.UI;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Detail list for one category. Live categories refresh in place every 1.5 s. */
public class CategoryActivity extends Activity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<TextView> valueViews = new ArrayList<>();
    private LinearLayout rows;
    private DeviceInfoProvider.Cat cat;
    private boolean live;

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            if (!live) return;
            update();
            handler.postDelayed(this, 1500);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_category);
        UI.edgeToEdge(this, false);
        UI.statusSpacer(this, findViewById(R.id.hdrStatus));
        cat = DeviceInfoProvider.cat(getIntent().getStringExtra("id"));
        ((TextView) findViewById(R.id.hdrTitle)).setText(cat.title);
        ((ImageView) findViewById(R.id.hdrIcon)).setImageResource(cat.icon);
        View back = findViewById(R.id.hdrBack);
        UI.pressScale(back);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        UI.popIn(findViewById(R.id.hdrIcon), 150);
        rows = findViewById(R.id.rows);
        final Context app = getApplicationContext();
        // Load off the main thread: some categories (GPU, camera, apps) take a moment.
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Item> items = DeviceInfoProvider.category(app, cat.id);
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!isFinishing()) build(items);
                    }
                });
            }
        }).start();
    }

    private void build(List<Item> items) {
        rows.removeAllViews();
        valueViews.clear();
        LayoutInflater inf = LayoutInflater.from(this);
        LinearLayout card = null;
        List<View> animated = new ArrayList<>();
        for (Item it : items) {
            if (it.header) {
                TextView h = (TextView) inf.inflate(R.layout.item_info_section, rows, false);
                h.setText(it.label);
                rows.addView(h);
                card = newCard();
                animated.add(h);
                animated.add(card);
                continue;
            }
            if (card == null) {
                card = newCard();
                animated.add(card);
            }
            View row = inf.inflate(R.layout.item_info_row, card, false);
            ((TextView) row.findViewById(R.id.rowLabel)).setText(it.label);
            final TextView val = row.findViewById(R.id.rowValue);
            val.setText(it.value);
            valueViews.add(val);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("value", val.getText()));
                    Toast.makeText(CategoryActivity.this, "Copied: " + val.getText(), Toast.LENGTH_SHORT).show();
                    UI.haptic(v);
                }
            });
            card.addView(row);
        }
        UI.staggerIn(animated, 80, 60);
        live = cat.live;
        if (live) handler.postDelayed(refresh, 1500);
    }

    private LinearLayout newCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundResource(R.drawable.bg_card_r20);
        c.setElevation(UI.dp(this, 3));
        c.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        rows.addView(c);
        return c;
    }

    private void update() {
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<Item> items = DeviceInfoProvider.category(app, cat.id);
                final List<String> values = new ArrayList<>();
                for (Item it : items) if (!it.header) values.add(it.value);
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || values.size() != valueViews.size()) return;
                        for (int i = 0; i < values.size(); i++) {
                            TextView tv = valueViews.get(i);
                            if (!tv.getText().toString().equals(values.get(i))) {
                                tv.setText(values.get(i));
                                tv.setAlpha(0.3f);
                                tv.animate().alpha(1f).setDuration(500).start();
                            }
                        }
                    }
                });
            }
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (live) {
            handler.removeCallbacks(refresh);
            handler.postDelayed(refresh, 1500);
        }
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(refresh);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        live = false;
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
