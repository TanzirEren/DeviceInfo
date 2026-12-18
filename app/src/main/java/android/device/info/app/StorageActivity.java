package android.device.info.app;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.device.info.app.util.DeviceInfoProvider;
import android.device.info.app.util.Fmt;
import android.device.info.app.util.PermissionHelper;
import android.device.info.app.util.UI;
import android.device.info.app.views.DonutChartView;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Feature 3 - Storage Analyzer: donut chart of photos, videos, other and free space plus the biggest files. */
public class StorageActivity extends ToolBase {

    private static final int C_PHOTOS = 0xFFEC4899, C_VIDEOS = 0xFF8B5CF6, C_OTHER = 0xFFF59E0B, C_FREE = 0xFFE4DCFA;

    private static final class Big {
        final String name;
        final long size;

        Big(String n, long s) {
            name = n;
            size = s;
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_storage);
        setupHeader("Storage Analyzer", R.drawable.gi_pie);
        List<View> anim = new ArrayList<>();
        anim.add(findViewById(R.id.stHero));
        anim.add(findViewById(R.id.stStatus));
        anim.add(findViewById(R.id.stTitleVideos));
        anim.add(findViewById(R.id.stVideos));
        anim.add(findViewById(R.id.stTitlePhotos));
        anim.add(findViewById(R.id.stPhotos));
        UI.staggerIn(anim, 80, 80);

        final Context app = getApplicationContext();
        final boolean allowed = PermissionHelper.hasMedia(this);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Big> photos = new ArrayList<>();
                final List<Big> videos = new ArrayList<>();
                final long[] totals = new long[2];
                if (allowed) {
                    totals[0] = scan(app.getContentResolver(), MediaStore.Images.Media.EXTERNAL_CONTENT_URI, photos);
                    totals[1] = scan(app.getContentResolver(), MediaStore.Video.Media.EXTERNAL_CONTENT_URI, videos);
                }
                final DeviceInfoProvider.Space sp = DeviceInfoProvider.internal();
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!isFinishing()) show(allowed, sp, totals, photos, videos);
                    }
                });
            }
        }).start();
    }

    /** Sums sizes and keeps the five largest entries. */
    private long scan(ContentResolver cr, Uri uri, List<Big> top) {
        long total = 0;
        Cursor c = null;
        try {
            c = cr.query(uri, new String[]{MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE}, null, null, null);
            if (c != null) {
                while (c.moveToNext()) {
                    String name = c.getString(0);
                    long size = c.getLong(1);
                    total += size;
                    if (top.size() < 5 || size > top.get(top.size() - 1).size) {
                        int pos = 0;
                        while (pos < top.size() && top.get(pos).size >= size) pos++;
                        top.add(pos, new Big(name == null ? "(unnamed)" : name, size));
                        if (top.size() > 5) top.remove(top.size() - 1);
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        return total;
    }

    private void show(boolean allowed, DeviceInfoProvider.Space sp, long[] totals, List<Big> photos, List<Big> videos) {
        long used = sp.used();
        long other = Math.max(0, used - totals[0] - totals[1]);
        float[] vals = {totals[0], totals[1], other, Math.max(1, sp.free)};
        int[] cols = {C_PHOTOS, C_VIDEOS, C_OTHER, C_FREE};
        ((DonutChartView) findViewById(R.id.stDonut)).setData(vals, cols, Fmt.pct(sp.usedFraction()), Fmt.size(this, sp.free) + " free");

        LinearLayout legend = findViewById(R.id.stLegend);
        legend.removeAllViews();
        String[] names = {"Photos", "Videos", "Apps & other", "Free"};
        long[] sizes = {totals[0], totals[1], other, sp.free};
        LayoutInflater inf = LayoutInflater.from(this);
        for (int i = 0; i < 4; i++) {
            View row = inf.inflate(R.layout.item_legend, legend, false);
            row.findViewById(R.id.lgDot).setBackgroundTintList(ColorStateList.valueOf(cols[i]));
            ((TextView) row.findViewById(R.id.lgLabel)).setText(names[i]);
            ((TextView) row.findViewById(R.id.lgValue)).setText(Fmt.size(this, sizes[i]));
            legend.addView(row);
            UI.slideInFromLeft(row, 300 + i * 90L);
        }
        TextView status = findViewById(R.id.stStatus);
        status.setText(allowed ? "Scan complete \u00B7 " + Fmt.size(this, totals[0] + totals[1]) + " of photos and videos"
                : "Allow Photos & Videos access to see your media breakdown");
        fill((LinearLayout) findViewById(R.id.stVideos), videos);
        fill((LinearLayout) findViewById(R.id.stPhotos), photos);
    }

    private void fill(LinearLayout card, List<Big> items) {
        card.removeAllViews();
        LayoutInflater inf = LayoutInflater.from(this);
        if (items.isEmpty()) {
            View row = inf.inflate(R.layout.item_info_row, card, false);
            ((TextView) row.findViewById(R.id.rowLabel)).setText("Nothing found");
            ((TextView) row.findViewById(R.id.rowValue)).setText("-");
            card.addView(row);
            return;
        }
        for (Big b : items) {
            View row = inf.inflate(R.layout.item_info_row, card, false);
            TextView l = row.findViewById(R.id.rowLabel);
            l.setText(b.name);
            l.setSingleLine(true);
            l.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            ((TextView) row.findViewById(R.id.rowValue)).setText(Fmt.size(this, b.size));
            card.addView(row);
        }
    }
}
