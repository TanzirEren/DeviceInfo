package android.device.info.app;

import android.content.Context;
import android.device.info.app.util.DeviceInfoProvider;
import android.device.info.app.util.Item;
import android.device.info.app.util.UI;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Searchable list of every information category. */
public class InfoPage {

    private final MainActivity act;
    private final View root;
    private final LinearLayout list;
    private final List<DeviceInfoProvider.Cat> cats = DeviceInfoProvider.categories();
    private final Map<String, List<Item>> index = new HashMap<>();
    private final List<View> rows = new ArrayList<>();
    private final List<TextView> subs = new ArrayList<>();
    private final List<String> baseSubs = new ArrayList<>();
    private final Handler ui = new Handler(Looper.getMainLooper());

    public InfoPage(MainActivity a, View root) {
        this.act = a;
        this.root = root;
        this.list = root.findViewById(R.id.catList);
        UI.statusSpacer(a, root.findViewById(R.id.infoStatus));

        LayoutInflater inf = LayoutInflater.from(a);
        for (final DeviceInfoProvider.Cat c : cats) {
            View row = inf.inflate(R.layout.item_category, list, false);
            ((ImageView) row.findViewById(R.id.catIcon)).setImageResource(c.icon);
            ((TextView) row.findViewById(R.id.catTitle)).setText(c.title);
            TextView sub = row.findViewById(R.id.catSub);
            String s = summary(c.id);
            sub.setText(s);
            baseSubs.add(s);
            subs.add(sub);
            UI.pressScale(row);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    act.openCategory(c.id);
                }
            });
            list.addView(row);
            rows.add(row);
        }

        View share = root.findViewById(R.id.infoShare);
        UI.pressScale(share);
        share.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                act.shareReport();
            }
        });

        // Build a search index off the main thread.
        final Context app = a.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final Map<String, List<Item>> tmp = new HashMap<>();
                for (DeviceInfoProvider.Cat c : cats) tmp.put(c.id, DeviceInfoProvider.category(app, c.id));
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        index.putAll(tmp);
                    }
                });
            }
        }).start();

        EditText search = root.findViewById(R.id.infoSearch);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void afterTextChanged(Editable e) {
                filter(e.toString().trim().toLowerCase(Locale.US));
            }
        });
    }

    private void filter(String q) {
        for (int i = 0; i < cats.size(); i++) {
            DeviceInfoProvider.Cat c = cats.get(i);
            View row = rows.get(i);
            if (q.isEmpty()) {
                row.setVisibility(View.VISIBLE);
                subs.get(i).setText(baseSubs.get(i));
                continue;
            }
            String hit = null;
            if (c.title.toLowerCase(Locale.US).contains(q)) hit = baseSubs.get(i);
            List<Item> items = index.get(c.id);
            if (hit == null && items != null) {
                for (Item it : items) {
                    if (!it.header && (it.label.toLowerCase(Locale.US).contains(q) || it.value.toLowerCase(Locale.US).contains(q))) {
                        hit = it.label + ": " + it.value;
                        break;
                    }
                }
            }
            boolean was = row.getVisibility() == View.VISIBLE;
            row.setVisibility(hit != null ? View.VISIBLE : View.GONE);
            if (hit != null) {
                subs.get(i).setText(hit);
                if (!was) UI.popIn(row, 0);
            }
        }
    }

    private String summary(String id) {
        Context c = act;
        try {
            switch (id) {
                case "device": return Build.MANUFACTURER + " " + Build.MODEL;
                case "system": return "Android " + Build.VERSION.RELEASE + " \u00B7 API " + Build.VERSION.SDK_INT;
                case "cpu": return DeviceInfoProvider.cores() + " cores \u00B7 " + Build.SUPPORTED_ABIS[0];
                case "gpu": return "Renderer, Vulkan, OpenGL ES";
                case "memory": return android.text.format.Formatter.formatFileSize(c, DeviceInfoProvider.mem(c).total) + " RAM";
                case "storage": return android.text.format.Formatter.formatFileSize(c, DeviceInfoProvider.internal().total) + " internal";
                case "battery": return "Level, health, voltage, current";
                case "display": return "Resolution, refresh rate, density";
                case "camera": return "Sensors, apertures, flash";
                case "network": return "Wi-Fi, IP, carrier, Bluetooth";
                case "sensors": return "Every sensor with its specs";
                case "security": return "Lock, encryption, root check";
                case "features": return "NFC, GPS, USB-OTG and more";
                default: return "User and system apps";
            }
        } catch (Throwable t) {
            return "";
        }
    }

    public void onShow() {
        List<View> v = new ArrayList<>();
        v.add(root.findViewById(R.id.infoTitle));
        v.add(root.findViewById(R.id.infoSubtitle));
        v.add(root.findViewById(R.id.infoSearchBox));
        v.addAll(rows);
        UI.staggerIn(v, 40, 55);
    }
}
