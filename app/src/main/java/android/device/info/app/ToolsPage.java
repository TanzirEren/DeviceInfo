package android.device.info.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.device.info.app.util.DeviceInfoProvider;
import android.device.info.app.util.UI;
import android.device.info.app.views.AuroraView;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Five power features plus quick tools. */
public class ToolsPage {

    private final MainActivity act;
    private final View root;
    private final List<View> animated = new ArrayList<>();
    private CameraManager cam;
    private String torchId;
    private boolean torchOn;
    private TextView torchSub;
    private ImageView torchIcon;
    private final CameraManager.TorchCallback torchCallback = new CameraManager.TorchCallback() {
        @Override
        public void onTorchModeChanged(String cameraId, boolean enabled) {
            if (cameraId.equals(torchId)) {
                torchOn = enabled;
                renderTorch();
            }
        }
    };

    public ToolsPage(MainActivity a, View root) {
        this.act = a;
        this.root = root;
        UI.statusSpacer(a, root.findViewById(R.id.toolsStatus));
        buildFeatures();
        buildQuick();
        setupTorch();
    }

    private void buildFeatures() {
        LinearLayout list = root.findViewById(R.id.featureList);
        LayoutInflater inf = LayoutInflater.from(act);
        Object[][] f = {
                {"Live Monitor", "Real-time CPU, RAM, battery heat and network graphs", R.drawable.gi_monitor, 0, MonitorActivity.class},
                {"Battery Doctor", "Health score, charging speed, smart tips", R.drawable.gi_battery, 1, BatteryActivity.class},
                {"Storage Analyzer", "See what is filling your phone", R.drawable.gi_pie, 2, StorageActivity.class},
                {"Sensor Lab", "Spirit level, compass, light and proximity", R.drawable.gi_compass, 3, SensorLabActivity.class},
                {"Network & Speed Test", "Signal meter, IPs and a live speed gauge", R.drawable.gi_network, 0, NetworkActivity.class},
        };
        for (Object[] row : f) {
            View v = inf.inflate(R.layout.item_feature, list, false);
            ((TextView) v.findViewById(R.id.featureTitle)).setText((String) row[0]);
            ((TextView) v.findViewById(R.id.featureDesc)).setText((String) row[1]);
            ((ImageView) v.findViewById(R.id.featureIcon)).setImageResource((Integer) row[2]);
            AuroraView au = v.findViewById(R.id.featureAurora);
            au.setPalette((Integer) row[3]);
            au.setDim(0.16f);
            final Class<?> target = (Class<?>) row[4];
            UI.pressScale(v);
            v.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    UI.haptic(view);
                    act.startActivity(new Intent(act, target));
                }
            });
            list.addView(v);
            animated.add(v);
        }
    }

    private void buildQuick() {
        GridLayout g = root.findViewById(R.id.quickGrid);
        LayoutInflater inf = LayoutInflater.from(act);
        int m = UI.dpi(act, 6);
        Object[][] q = {
                {"Flashlight", "Tap to toggle", R.drawable.gi_flashlight, "torch"},
                {"Screen Test", "Find dead pixels", R.drawable.gi_screen, "screen"},
                {"App Manager", "Browse installed apps", R.drawable.gi_apps, "apps"},
                {"Share Report", "Send all specs", R.drawable.gi_share, "share"},
                {"Copy Report", "To clipboard", R.drawable.gi_copy, "copy"},
                {"Ask Pixy", "Chat with your buddy", R.drawable.gi_chat, "chat"},
        };
        for (Object[] row : q) {
            View v = inf.inflate(R.layout.item_quick, g, false);
            ((TextView) v.findViewById(R.id.quickTitle)).setText((String) row[0]);
            TextView sub = v.findViewById(R.id.quickSub);
            sub.setText((String) row[1]);
            ImageView icon = v.findViewById(R.id.quickIcon);
            icon.setImageResource((Integer) row[2]);
            final String key = (String) row[3];
            if (key.equals("torch")) {
                torchSub = sub;
                torchIcon = icon;
            }
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.setMargins(m, m, m, m);
            v.setLayoutParams(lp);
            UI.pressScale(v);
            v.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    UI.haptic(view);
                    quick(key);
                }
            });
            g.addView(v);
            animated.add(v);
        }
    }

    private void quick(String key) {
        switch (key) {
            case "torch": toggleTorch(); break;
            case "screen": act.startActivity(new Intent(act, ScreenTestActivity.class)); break;
            case "apps": act.startActivity(new Intent(act, AppsActivity.class)); break;
            case "share": act.shareReport(); break;
            case "copy":
                ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("Device info report", DeviceInfoProvider.fullReport(act)));
                act.buddy().say("Report copied! Paste it anywhere \uD83D\uDCCB", 3000);
                break;
            default: act.openChat(); break;
        }
    }

    private void setupTorch() {
        try {
            cam = (CameraManager) act.getSystemService(Context.CAMERA_SERVICE);
            for (String id : cam.getCameraIdList()) {
                CameraCharacteristics ch = cam.getCameraCharacteristics(id);
                Boolean flash = ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer facing = ch.get(CameraCharacteristics.LENS_FACING);
                if (flash != null && flash && facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    torchId = id;
                    break;
                }
            }
            if (torchId != null) cam.registerTorchCallback(torchCallback, null);
            else torchSub.setText("No flash found");
        } catch (Throwable t) {
            if (torchSub != null) torchSub.setText("Unavailable");
        }
    }

    private void toggleTorch() {
        if (torchId == null || cam == null) {
            act.buddy().say("This phone has no flashlight \uD83E\uDD7A", 3000);
            return;
        }
        try {
            cam.setTorchMode(torchId, !torchOn);
        } catch (CameraAccessException e) {
            act.buddy().say("The camera is busy right now.", 3000);
        } catch (Throwable ignored) {
        }
    }

    private void renderTorch() {
        if (torchSub == null) return;
        torchSub.setText(torchOn ? "ON - tap to turn off" : "Tap to toggle");
        torchIcon.animate().scaleX(1.25f).scaleY(1.25f).setDuration(150).withEndAction(new Runnable() {
            @Override
            public void run() {
                torchIcon.animate().scaleX(1f).scaleY(1f).setDuration(250).start();
            }
        }).start();
        torchIcon.setAlpha(torchOn ? 1f : 0.85f);
    }

    public void onShow() {
        UI.staggerIn(animated, 80, 70);
    }

    public void destroy() {
        try {
            if (cam != null && torchId != null) cam.unregisterTorchCallback(torchCallback);
        } catch (Throwable ignored) {
        }
    }
}
