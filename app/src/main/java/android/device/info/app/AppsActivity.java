package android.device.info.app;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.device.info.app.util.UI;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Quick tool - App Manager: browse user and system apps, tap one to open its settings page. */
public class AppsActivity extends ToolBase {

    private static final class Entry {
        String name, pkg, version;
        Drawable icon;
        boolean system;
    }

    private final List<Entry> all = new ArrayList<>();
    private final List<Entry> shown = new ArrayList<>();
    private boolean showSystem;
    private TextView userTab, sysTab, count;
    private BaseAdapter adapter;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_apps);
        setupHeader("App Manager", R.drawable.gi_apps);
        userTab = findViewById(R.id.appsUser);
        sysTab = findViewById(R.id.appsSystem);
        count = findViewById(R.id.appsCount);
        ListView list = findViewById(R.id.appsList);
        adapter = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int i) { return shown.get(i); }
            @Override public long getItemId(int i) { return i; }

            @Override
            public View getView(int i, View v, ViewGroup parent) {
                if (v == null) v = LayoutInflater.from(AppsActivity.this).inflate(R.layout.item_app, parent, false);
                Entry e = shown.get(i);
                ((ImageView) v.findViewById(R.id.appIcon)).setImageDrawable(e.icon);
                ((TextView) v.findViewById(R.id.appName)).setText(e.name);
                ((TextView) v.findViewById(R.id.appPkg)).setText(e.pkg);
                ((TextView) v.findViewById(R.id.appVersion)).setText("v" + e.version);
                return v;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                i.setData(Uri.fromParts("package", shown.get(pos).pkg, null));
                try {
                    startActivity(i);
                } catch (Throwable ignored) {
                }
            }
        });
        userTab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setMode(false);
            }
        });
        sysTab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setMode(true);
            }
        });
        UI.pressScale(userTab);
        UI.pressScale(sysTab);

        new Thread(new Runnable() {
            @Override
            public void run() {
                PackageManager pm = getPackageManager();
                final List<Entry> loaded = new ArrayList<>();
                for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                    Entry e = new Entry();
                    e.pkg = ai.packageName;
                    e.name = String.valueOf(pm.getApplicationLabel(ai));
                    e.system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                    try {
                        PackageInfo pi = pm.getPackageInfo(ai.packageName, 0);
                        e.version = pi.versionName == null ? String.valueOf(pi.versionCode) : pi.versionName;
                    } catch (Throwable t) {
                        e.version = "?";
                    }
                    e.icon = pm.getApplicationIcon(ai);
                    loaded.add(e);
                }
                Collections.sort(loaded, new Comparator<Entry>() {
                    @Override
                    public int compare(Entry a, Entry b) {
                        return a.name.toLowerCase(Locale.getDefault()).compareTo(b.name.toLowerCase(Locale.getDefault()));
                    }
                });
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        all.addAll(loaded);
                        setMode(false);
                    }
                });
            }
        }).start();
    }

    private void setMode(boolean system) {
        showSystem = system;
        userTab.setBackgroundResource(system ? R.drawable.bg_pill_soft : R.drawable.bg_pill_primary);
        userTab.setTextColor(system ? 0xFF6D28D9 : 0xFFFFFFFF);
        sysTab.setBackgroundResource(system ? R.drawable.bg_pill_primary : R.drawable.bg_pill_soft);
        sysTab.setTextColor(system ? 0xFFFFFFFF : 0xFF6D28D9);
        shown.clear();
        for (Entry e : all) if (e.system == system) shown.add(e);
        count.setText(shown.size() + (system ? " system apps" : " user apps") + " \u00B7 tap one for its settings");
        adapter.notifyDataSetChanged();
    }
}
