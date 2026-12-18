package android.device.info.app;

import android.content.Context;
import android.device.info.app.util.Fmt;
import android.device.info.app.util.UI;
import android.device.info.app.views.BubbleLevelView;
import android.device.info.app.views.CompassView;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Feature 4 - Sensor Lab: spirit level, compass, light meter and proximity, all live. */
public class SensorLabActivity extends ToolBase implements SensorEventListener {

    private SensorManager sm;
    private Sensor accel, mag, light, prox;
    private BubbleLevelView bubble;
    private CompassView compass;
    private TextView levelText, compassText, lightValue, lightText, proxText;
    private View lightBar, proxRing;
    private ImageView proxIcon;
    private final float[] gravity = new float[3];
    private final float[] geomagnetic = new float[3];
    private boolean haveG, haveM;
    private final float[] rot = new float[9];
    private final float[] orient = new float[3];
    private float smoothLight = -1;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_sensor);
        setupHeader("Sensor Lab", R.drawable.gi_compass);
        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        mag = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        light = sm.getDefaultSensor(Sensor.TYPE_LIGHT);
        prox = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY);

        bubble = findViewById(R.id.slBubble);
        compass = findViewById(R.id.slCompass);
        levelText = findViewById(R.id.slLevelText);
        compassText = findViewById(R.id.slCompassText);
        lightValue = findViewById(R.id.slLightValue);
        lightText = findViewById(R.id.slLightText);
        proxText = findViewById(R.id.slProxText);
        lightBar = findViewById(R.id.slLightBar);
        proxRing = findViewById(R.id.slProxRing);
        proxIcon = findViewById(R.id.slProxIcon);
        lightBar.setPivotX(0f);
        lightBar.setScaleX(0f);

        if (accel == null) levelText.setText("No accelerometer");
        if (mag == null || accel == null) compassText.setText("No magnetometer");
        if (light == null) { lightValue.setText("-"); lightText.setText("No light sensor"); }
        if (prox == null) proxText.setText("No proximity sensor");
        UI.pulse(proxRing, 1.12f, 1800);

        List<View> anim = new ArrayList<>();
        anim.add(findViewById(R.id.slLevelCard));
        anim.add(findViewById(R.id.slCompassCard));
        anim.add(findViewById(R.id.slLightCard));
        anim.add(findViewById(R.id.slProxCard));
        UI.staggerIn(anim, 100, 110);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (accel != null) sm.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME);
        if (mag != null) sm.registerListener(this, mag, SensorManager.SENSOR_DELAY_GAME);
        if (light != null) sm.registerListener(this, light, SensorManager.SENSOR_DELAY_UI);
        if (prox != null) sm.registerListener(this, prox, SensorManager.SENSOR_DELAY_NORMAL);
    }

    @Override
    protected void onPause() {
        sm.unregisterListener(this);
        super.onPause();
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        switch (e.sensor.getType()) {
            case Sensor.TYPE_ACCELEROMETER:
                for (int i = 0; i < 3; i++) gravity[i] = gravity[i] * 0.85f + e.values[i] * 0.15f;
                haveG = true;
                bubble.setGravity(gravity[0], gravity[1]);
                double ax = Math.toDegrees(Math.atan2(gravity[0], gravity[2]));
                double ay = Math.toDegrees(Math.atan2(gravity[1], gravity[2]));
                if (bubble.isLevel() && Math.abs(gravity[2]) > 8f) {
                    levelText.setText("Perfectly level \u2714");
                    levelText.setTextColor(0xFF16A34A);
                } else {
                    levelText.setText(String.format(Locale.US, "X %.1f\u00B0   Y %.1f\u00B0", ax, ay));
                    levelText.setTextColor(0xFF1B1530);
                }
                updateCompass();
                break;
            case Sensor.TYPE_MAGNETIC_FIELD:
                for (int i = 0; i < 3; i++) geomagnetic[i] = geomagnetic[i] * 0.85f + e.values[i] * 0.15f;
                haveM = true;
                updateCompass();
                break;
            case Sensor.TYPE_LIGHT:
                float lux = e.values[0];
                smoothLight = smoothLight < 0 ? lux : smoothLight * 0.7f + lux * 0.3f;
                lightValue.setText(Math.round(smoothLight) + " lx");
                float frac = (float) Math.min(1.0, Math.log10(smoothLight + 1) / 5.0);
                lightBar.animate().scaleX(Math.max(0.02f, frac)).setDuration(250).start();
                lightText.setText(smoothLight < 10 ? "Dark room" : smoothLight < 200 ? "Indoor light" : smoothLight < 5000 ? "Bright room" : "Sunlight!");
                break;
            case Sensor.TYPE_PROXIMITY:
                boolean near = e.values[0] < Math.min(5f, e.sensor.getMaximumRange());
                proxText.setText((near ? "Near" : "Far") + " (" + Fmt.f1(e.values[0]) + " cm)");
                proxIcon.animate().scaleX(near ? 1.35f : 1f).scaleY(near ? 1.35f : 1f).setDuration(220).start();
                proxIcon.setAlpha(near ? 0.6f : 1f);
                break;
            default:
                break;
        }
    }

    private void updateCompass() {
        if (!haveG || !haveM) return;
        if (SensorManager.getRotationMatrix(rot, null, gravity, geomagnetic)) {
            SensorManager.getOrientation(rot, orient);
            float az = (float) ((Math.toDegrees(orient[0]) + 360.0) % 360.0);
            compass.setAzimuth(az);
            String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
            compassText.setText(dirs[Math.round(az / 45f) % 8] + "  " + Math.round(az) + "\u00B0");
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
