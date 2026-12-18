package android.device.info.app.util;

import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.app.admin.DevicePolicyManager;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.ConfigurationInfo;
import android.content.pm.FeatureInfo;
import android.content.pm.PackageManager;
import android.device.info.app.R;
import android.graphics.Point;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.Process;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.util.DisplayMetrics;
import android.util.Size;
import android.util.SizeF;
import android.view.Display;
import android.view.WindowManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Reads everything we know about the device. Every call is wrapped so one bad API never crashes the app. */
public final class DeviceInfoProvider {

    private DeviceInfoProvider() {}

    // ------------------------------------------------------------------ categories

    public static final class Cat {
        public final String id;
        public final String title;
        public final int icon;
        public final boolean live;

        Cat(String id, String title, int icon, boolean live) {
            this.id = id;
            this.title = title;
            this.icon = icon;
            this.live = live;
        }
    }

    public static List<Cat> categories() {
        List<Cat> l = new ArrayList<>();
        l.add(new Cat("device", "Device", R.drawable.gi_device, false));
        l.add(new Cat("system", "System", R.drawable.gi_system, true));
        l.add(new Cat("cpu", "Processor", R.drawable.gi_cpu, true));
        l.add(new Cat("gpu", "Graphics", R.drawable.gi_gpu, false));
        l.add(new Cat("memory", "Memory", R.drawable.gi_memory, true));
        l.add(new Cat("storage", "Storage", R.drawable.gi_storage, false));
        l.add(new Cat("battery", "Battery", R.drawable.gi_battery, true));
        l.add(new Cat("display", "Display", R.drawable.gi_display, false));
        l.add(new Cat("camera", "Cameras", R.drawable.gi_camera, false));
        l.add(new Cat("network", "Network", R.drawable.gi_network, true));
        l.add(new Cat("sensors", "Sensors", R.drawable.gi_sensors, false));
        l.add(new Cat("security", "Security", R.drawable.gi_security, false));
        l.add(new Cat("features", "Hardware features", R.drawable.gi_features, false));
        l.add(new Cat("apps", "Apps", R.drawable.gi_apps, false));
        return l;
    }

    public static Cat cat(String id) {
        for (Cat c : categories()) if (c.id.equals(id)) return c;
        return categories().get(0);
    }

    public static List<Item> category(Context c, String id) {
        List<Item> out = new ArrayList<>();
        try {
            switch (id) {
                case "device": device(c, out); break;
                case "system": system(c, out); break;
                case "cpu": cpu(c, out); break;
                case "gpu": gpu(c, out); break;
                case "memory": memory(c, out); break;
                case "storage": storage(c, out); break;
                case "battery": battery(c, out); break;
                case "display": display(c, out); break;
                case "camera": camera(c, out); break;
                case "network": network(c, out); break;
                case "sensors": sensors(c, out); break;
                case "security": security(c, out); break;
                case "features": features(c, out); break;
                case "apps": apps(c, out); break;
                default: break;
            }
        } catch (Throwable t) {
            out.add(Item.of("Error", String.valueOf(t.getMessage())));
        }
        return out;
    }

    /** Plain-text report of every category, for sharing. */
    public static String fullReport(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append("Device info report\n");
        sb.append(DateFormat.getDateTimeInstance().format(new Date())).append("\n");
        for (Cat cat : categories()) {
            sb.append("\n== ").append(cat.title.toUpperCase(Locale.US)).append(" ==\n");
            for (Item i : category(c, cat.id)) {
                if (i.header) sb.append("-- ").append(i.label).append("\n");
                else sb.append(i.label).append(": ").append(i.value).append("\n");
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ helpers

    static String readLine(String path) {
        try (BufferedReader r = new BufferedReader(new FileReader(path))) {
            String s = r.readLine();
            return s == null ? null : s.trim();
        } catch (Throwable t) {
            return null;
        }
    }

    static long readLong(String path) {
        String s = readLine(path);
        if (s == null) return -1;
        try {
            return Long.parseLong(s);
        } catch (Throwable t) {
            return -1;
        }
    }

    static String grepFile(String path, String key) {
        try (BufferedReader r = new BufferedReader(new FileReader(path))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.startsWith(key)) {
                    int i = line.indexOf(':');
                    return i >= 0 ? line.substring(i + 1).trim() : line;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    static String exec(String... cmd) {
        try {
            java.lang.Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String s = r.readLine();
                return s == null ? null : s.trim();
            }
        } catch (Throwable t) {
            return null;
        }
    }

    static String yn(boolean b) { return b ? "Yes" : "No"; }

    static String or(String s, String def) { return s == null || s.isEmpty() ? def : s; }

    // ------------------------------------------------------------------ device / system

    private static void device(Context c, List<Item> o) {
        o.add(Item.header("Identity"));
        String name = null;
        try {
            name = Settings.Global.getString(c.getContentResolver(), "device_name");
        } catch (Throwable ignored) {
        }
        o.add(Item.of("Device name", or(name, Build.MODEL)));
        o.add(Item.of("Model", Build.MODEL));
        o.add(Item.of("Manufacturer", Build.MANUFACTURER));
        o.add(Item.of("Brand", Build.BRAND));
        o.add(Item.of("Product", Build.PRODUCT));
        o.add(Item.of("Device", Build.DEVICE));
        o.add(Item.of("Board", Build.BOARD));
        o.add(Item.of("Hardware", Build.HARDWARE));
        if (Build.VERSION.SDK_INT >= 31) {
            o.add(Item.of("SoC manufacturer", Build.SOC_MANUFACTURER));
            o.add(Item.of("SoC model", Build.SOC_MODEL));
        }
        String aid = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ANDROID_ID);
        o.add(Item.of("Android ID", aid));
        o.add(Item.header("Build"));
        o.add(Item.of("Build ID", Build.ID));
        o.add(Item.of("Display ID", Build.DISPLAY));
        o.add(Item.of("Build type", Build.TYPE));
        o.add(Item.of("Build tags", Build.TAGS));
        o.add(Item.of("Build user", Build.USER));
        o.add(Item.of("Build host", Build.HOST));
        o.add(Item.of("Build time", DateFormat.getDateTimeInstance().format(new Date(Build.TIME))));
        o.add(Item.of("Bootloader", Build.BOOTLOADER));
        o.add(Item.of("Fingerprint", Build.FINGERPRINT));
    }

    private static void system(Context c, List<Item> o) {
        o.add(Item.header("Android"));
        o.add(Item.of("Version", Build.VERSION.RELEASE));
        o.add(Item.of("API level", Build.VERSION.SDK_INT));
        o.add(Item.of("Codename", Build.VERSION.CODENAME));
        o.add(Item.of("Security patch", Build.VERSION.SECURITY_PATCH));
        o.add(Item.of("Incremental", Build.VERSION.INCREMENTAL));
        o.add(Item.of("Project Treble", or(exec("getprop", "ro.treble.enabled"), "n/a")));
        o.add(Item.of("Verified boot", or(exec("getprop", "ro.boot.verifiedbootstate"), "n/a")));
        o.add(Item.header("Kernel & runtime"));
        o.add(Item.of("Kernel", System.getProperty("os.version")));
        o.add(Item.of("Architecture", System.getProperty("os.arch")));
        o.add(Item.of("Baseband", Build.getRadioVersion()));
        o.add(Item.of("Java VM", System.getProperty("java.vm.name") + " " + System.getProperty("java.vm.version")));
        o.add(Item.header("Region & time"));
        o.add(Item.of("Language", Locale.getDefault().getDisplayName()));
        o.add(Item.of("Time zone", TimeZone.getDefault().getID()));
        o.add(Item.of("Uptime", Fmt.duration(SystemClock.elapsedRealtime())));
        o.add(Item.of("Awake time", Fmt.duration(SystemClock.uptimeMillis())));
        o.add(Item.header("Services"));
        try {
            String v = c.getPackageManager().getPackageInfo("com.google.android.gms", 0).versionName;
            o.add(Item.of("Google Play services", v));
        } catch (Throwable t) {
            o.add(Item.of("Google Play services", "Not installed"));
        }
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ConfigurationInfo ci = am.getDeviceConfigurationInfo();
        o.add(Item.of("OpenGL ES (reported)", ci.getGlEsVersion()));
        o.add(Item.of("Low-RAM device", yn(am.isLowRamDevice())));
    }

    // ------------------------------------------------------------------ cpu / gpu

    public static int cores() {
        return Math.max(1, Runtime.getRuntime().availableProcessors());
    }

    public static long coreFreq(int i, String file) {
        return readLong("/sys/devices/system/cpu/cpu" + i + "/cpufreq/" + file);
    }

    /** Average current / max frequency across online cores, or -1 if unreadable. */
    public static float cpuFreqRatio() {
        float sum = 0;
        int n = 0;
        for (int i = 0; i < cores(); i++) {
            long cur = coreFreq(i, "scaling_cur_freq");
            long max = coreFreq(i, "cpuinfo_max_freq");
            if (cur > 0 && max > 0) {
                sum += (float) cur / max;
                n++;
            }
        }
        return n == 0 ? -1f : sum / n;
    }

    private static void cpu(Context c, List<Item> o) {
        o.add(Item.header("Processor"));
        String model = or(grepFile("/proc/cpuinfo", "Hardware"), or(grepFile("/proc/cpuinfo", "model name"), Build.HARDWARE));
        o.add(Item.of("Chipset", model));
        o.add(Item.of("Cores", cores()));
        StringBuilder abis = new StringBuilder();
        for (String a : Build.SUPPORTED_ABIS) {
            if (abis.length() > 0) abis.append(", ");
            abis.append(a);
        }
        o.add(Item.of("Supported ABIs", abis.toString()));
        o.add(Item.of("64-bit app process", yn(Process.is64Bit())));
        String feat = grepFile("/proc/cpuinfo", "Features");
        if (feat != null) o.add(Item.of("Features", feat));
        o.add(Item.header("Cores (live)"));
        for (int i = 0; i < cores(); i++) {
            long cur = coreFreq(i, "scaling_cur_freq");
            long min = coreFreq(i, "cpuinfo_min_freq");
            long max = coreFreq(i, "cpuinfo_max_freq");
            String gov = readLine("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_governor");
            String v;
            if (max <= 0) {
                v = "Frequency not readable";
            } else {
                v = (cur > 0 ? Fmt.mhz(cur) : "idle") + "  (" + Fmt.mhz(min) + " - " + Fmt.mhz(max) + ")";
                if (gov != null) v += "  " + gov;
            }
            o.add(Item.of("Core " + i, v));
        }
    }

    private static String[] glCache;

    /** [renderer, vendor, version]. Call off the main thread the first time. */
    public static synchronized String[] glInfo() {
        if (glCache != null) return glCache;
        String[] out = {"n/a", "n/a", "n/a"};
        EGLDisplay dpy = null;
        EGLSurface surf = null;
        EGLContext ctx = null;
        try {
            dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            int[] ver = new int[2];
            EGL14.eglInitialize(dpy, ver, 0, ver, 1);
            int[] attr = {EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE};
            EGLConfig[] cfg = new EGLConfig[1];
            int[] num = new int[1];
            EGL14.eglChooseConfig(dpy, attr, 0, cfg, 0, 1, num, 0);
            if (num[0] > 0) {
                int[] ctxAttr = {EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE};
                ctx = EGL14.eglCreateContext(dpy, cfg[0], EGL14.EGL_NO_CONTEXT, ctxAttr, 0);
                int[] sAttr = {EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE};
                surf = EGL14.eglCreatePbufferSurface(dpy, cfg[0], sAttr, 0);
                if (EGL14.eglMakeCurrent(dpy, surf, surf, ctx)) {
                    out[0] = or(GLES20.glGetString(GLES20.GL_RENDERER), "n/a");
                    out[1] = or(GLES20.glGetString(GLES20.GL_VENDOR), "n/a");
                    out[2] = or(GLES20.glGetString(GLES20.GL_VERSION), "n/a");
                }
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                if (dpy != null) {
                    EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                    if (surf != null) EGL14.eglDestroySurface(dpy, surf);
                    if (ctx != null) EGL14.eglDestroyContext(dpy, ctx);
                }
            } catch (Throwable ignored) {
            }
        }
        glCache = out;
        return out;
    }

    private static void gpu(Context c, List<Item> o) {
        String[] g = glInfo();
        o.add(Item.header("OpenGL ES"));
        o.add(Item.of("Renderer", g[0]));
        o.add(Item.of("Vendor", g[1]));
        o.add(Item.of("Version", g[2]));
        PackageManager pm = c.getPackageManager();
        o.add(Item.header("Vulkan"));
        o.add(Item.of("Vulkan support", yn(pm.hasSystemFeature("android.hardware.vulkan.version"))));
        for (FeatureInfo f : pm.getSystemAvailableFeatures()) {
            if ("android.hardware.vulkan.version".equals(f.name)) {
                int v = f.version;
                o.add(Item.of("Vulkan version", ((v >> 22) & 0x3ff) + "." + ((v >> 12) & 0x3ff) + "." + (v & 0xfff)));
            }
            if ("android.hardware.vulkan.level".equals(f.name)) o.add(Item.of("Vulkan level", f.version));
        }
    }

    // ------------------------------------------------------------------ memory / storage

    public static final class Mem {
        public long total, avail, threshold;
        public boolean low;
        public float usedFraction() { return total <= 0 ? 0 : (float) (total - avail) / total; }
    }

    public static Mem mem(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        Mem m = new Mem();
        m.total = mi.totalMem;
        m.avail = mi.availMem;
        m.threshold = mi.threshold;
        m.low = mi.lowMemory;
        return m;
    }

    private static long kb(String key) {
        String v = grepFile("/proc/meminfo", key);
        if (v == null) return -1;
        try {
            return Long.parseLong(v.replace("kB", "").trim()) * 1024L;
        } catch (Throwable t) {
            return -1;
        }
    }

    private static void memory(Context c, List<Item> o) {
        Mem m = mem(c);
        o.add(Item.header("RAM"));
        o.add(Item.of("Total", Fmt.size(c, m.total)));
        o.add(Item.of("Available", Fmt.size(c, m.avail)));
        o.add(Item.of("Used", Fmt.size(c, m.total - m.avail) + "  (" + Fmt.pct(m.usedFraction()) + ")"));
        o.add(Item.of("Low-memory threshold", Fmt.size(c, m.threshold)));
        o.add(Item.of("System is low on memory", yn(m.low)));
        long cached = kb("Cached");
        if (cached > 0) o.add(Item.of("Cached", Fmt.size(c, cached)));
        long st = kb("SwapTotal"), sf = kb("SwapFree");
        o.add(Item.header("Swap / zRAM"));
        o.add(Item.of("Swap total", st >= 0 ? Fmt.size(c, st) : "n/a"));
        o.add(Item.of("Swap free", sf >= 0 ? Fmt.size(c, sf) : "n/a"));
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        o.add(Item.header("This app"));
        o.add(Item.of("Heap limit", Fmt.size(c, Runtime.getRuntime().maxMemory())));
        o.add(Item.of("Heap in use", Fmt.size(c, Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory())));
        o.add(Item.of("Memory class", am.getMemoryClass() + " MB"));
        o.add(Item.of("Large memory class", am.getLargeMemoryClass() + " MB"));
    }

    public static final class Space {
        public long total, free;
        public long used() { return total - free; }
        public float usedFraction() { return total <= 0 ? 0 : (float) used() / total; }
    }

    public static Space space(File f) {
        Space s = new Space();
        try {
            StatFs fs = new StatFs(f.getPath());
            s.total = fs.getTotalBytes();
            s.free = fs.getAvailableBytes();
        } catch (Throwable ignored) {
        }
        return s;
    }

    public static Space internal() {
        return space(Environment.getDataDirectory());
    }

    private static void storage(Context c, List<Item> o) {
        Space in = internal();
        o.add(Item.header("Internal storage"));
        o.add(Item.of("Total", Fmt.size(c, in.total)));
        o.add(Item.of("Used", Fmt.size(c, in.used()) + "  (" + Fmt.pct(in.usedFraction()) + ")"));
        o.add(Item.of("Free", Fmt.size(c, in.free)));
        Space sys = space(Environment.getRootDirectory());
        o.add(Item.of("System partition", Fmt.size(c, sys.total)));
        o.add(Item.of("Emulated (shared) storage", Environment.isExternalStorageEmulated() ? "Yes" : "No"));
        o.add(Item.header("Removable storage"));
        File[] dirs = c.getExternalFilesDirs(null);
        boolean sd = false;
        if (dirs != null) {
            for (File d : dirs) {
                if (d != null && Environment.isExternalStorageRemovable(d)) {
                    Space s = space(d);
                    o.add(Item.of("SD card", Fmt.size(c, s.free) + " free of " + Fmt.size(c, s.total)));
                    sd = true;
                }
            }
        }
        if (!sd) o.add(Item.of("SD card", "Not found"));
        o.add(Item.header("Paths"));
        o.add(Item.of("Data", Environment.getDataDirectory().getPath()));
        o.add(Item.of("App data", c.getFilesDir().getPath()));
        o.add(Item.of("External state", Environment.getExternalStorageState()));
    }

    // ------------------------------------------------------------------ battery

    public static final class Batt {
        public float level;
        public boolean charging, present;
        public float tempC;
        public int voltage, plugged, statusInt, healthInt;
        public String status, health, plug, tech;
        public int cycles = -1;
    }

    public static Batt battery(Context c) {
        Batt b = new Batt();
        Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i == null) {
            b.status = "Unknown";
            b.health = "Unknown";
            b.plug = "Unknown";
            b.tech = "n/a";
            return b;
        }
        int lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        b.level = scale > 0 && lvl >= 0 ? (float) lvl / scale : 0f;
        b.statusInt = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        b.charging = b.statusInt == BatteryManager.BATTERY_STATUS_CHARGING || b.statusInt == BatteryManager.BATTERY_STATUS_FULL;
        b.healthInt = i.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
        b.plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        b.tempC = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
        b.voltage = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
        b.present = i.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true);
        b.tech = or(i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY), "n/a");
        b.cycles = i.getIntExtra("android.os.extra.CYCLE_COUNT", -1);
        switch (b.statusInt) {
            case BatteryManager.BATTERY_STATUS_CHARGING: b.status = "Charging"; break;
            case BatteryManager.BATTERY_STATUS_DISCHARGING: b.status = "Discharging"; break;
            case BatteryManager.BATTERY_STATUS_FULL: b.status = "Full"; break;
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: b.status = "Not charging"; break;
            default: b.status = "Unknown";
        }
        switch (b.healthInt) {
            case BatteryManager.BATTERY_HEALTH_GOOD: b.health = "Good"; break;
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: b.health = "Overheat"; break;
            case BatteryManager.BATTERY_HEALTH_DEAD: b.health = "Dead"; break;
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: b.health = "Over voltage"; break;
            case BatteryManager.BATTERY_HEALTH_COLD: b.health = "Cold"; break;
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE: b.health = "Failure"; break;
            default: b.health = "Unknown";
        }
        if ((b.plugged & BatteryManager.BATTERY_PLUGGED_AC) != 0) b.plug = "AC charger";
        else if ((b.plugged & BatteryManager.BATTERY_PLUGGED_USB) != 0) b.plug = "USB";
        else if ((b.plugged & BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0) b.plug = "Wireless";
        else b.plug = "On battery";
        return b;
    }

    /** Battery current in mA (positive = charging on most phones). 0 if unavailable. */
    public static int currentMa(Context c) {
        try {
            BatteryManager bm = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
            long v = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            if (v == Long.MIN_VALUE || v == 0) return 0;
            // Most devices report microamps, a few report milliamps.
            return Math.abs(v) > 20000 ? (int) (v / 1000) : (int) v;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** Design capacity in mAh (via the hidden PowerProfile), or -1. */
    public static double designCapacity(Context c) {
        try {
            Class<?> k = Class.forName("com.android.internal.os.PowerProfile");
            Constructor<?> ctor = k.getConstructor(Context.class);
            Object pp = ctor.newInstance(c);
            Method m = k.getMethod("getBatteryCapacity");
            return (Double) m.invoke(pp);
        } catch (Throwable t) {
            return -1;
        }
    }

    private static void battery(Context c, List<Item> o) {
        Batt b = battery(c);
        o.add(Item.header("Status"));
        o.add(Item.of("Level", Fmt.pct(b.level)));
        o.add(Item.of("State", b.status));
        o.add(Item.of("Power source", b.plug));
        o.add(Item.of("Health", b.health));
        o.add(Item.header("Electrical"));
        o.add(Item.of("Temperature", Fmt.f1(b.tempC) + " \u00B0C"));
        o.add(Item.of("Voltage", b.voltage + " mV"));
        int ma = currentMa(c);
        o.add(Item.of("Current", ma == 0 ? "n/a" : ma + " mA"));
        BatteryManager bm = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
        try {
            long cc = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
            if (cc > 0) o.add(Item.of("Remaining charge", (cc / 1000) + " mAh"));
        } catch (Throwable ignored) {
        }
        double design = designCapacity(c);
        o.add(Item.of("Design capacity", design > 0 ? Math.round(design) + " mAh" : "n/a"));
        o.add(Item.header("Details"));
        o.add(Item.of("Technology", b.tech));
        o.add(Item.of("Battery present", yn(b.present)));
        o.add(Item.of("Charge cycles", b.cycles >= 0 ? String.valueOf(b.cycles) : "n/a"));
        if (Build.VERSION.SDK_INT >= 28 && b.charging) {
            long t = bm.computeChargeTimeRemaining();
            if (t > 0) o.add(Item.of("Time to full", Fmt.duration(t)));
        }
    }

    // ------------------------------------------------------------------ display

    private static Display defaultDisplay(Context c) {
        return ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay();
    }

    private static void display(Context c, List<Item> o) {
        Display d = defaultDisplay(c);
        DisplayMetrics dm = new DisplayMetrics();
        d.getRealMetrics(dm);
        Point p = new Point();
        d.getRealSize(p);
        o.add(Item.header("Screen"));
        o.add(Item.of("Resolution", dm.widthPixels + " x " + dm.heightPixels + " px"));
        double wi = dm.widthPixels / dm.xdpi, hi = dm.heightPixels / dm.ydpi;
        o.add(Item.of("Diagonal size", Fmt.f1((float) Math.sqrt(wi * wi + hi * hi)) + " inch"));
        o.add(Item.of("Density", dm.densityDpi + " dpi  (" + Fmt.f1(dm.density) + "x)"));
        o.add(Item.of("Physical DPI", Math.round(dm.xdpi) + " x " + Math.round(dm.ydpi)));
        float ratio = (float) Math.max(dm.widthPixels, dm.heightPixels) / Math.min(dm.widthPixels, dm.heightPixels);
        o.add(Item.of("Aspect ratio", Fmt.f1(ratio) + " : 1"));
        o.add(Item.of("Font scale", String.valueOf(c.getResources().getConfiguration().fontScale)));
        o.add(Item.header("Refresh"));
        o.add(Item.of("Current refresh rate", Fmt.f1(d.getRefreshRate()) + " Hz"));
        StringBuilder modes = new StringBuilder();
        List<Integer> seen = new ArrayList<>();
        for (Display.Mode m : d.getSupportedModes()) {
            int hz = Math.round(m.getRefreshRate());
            if (!seen.contains(hz)) seen.add(hz);
        }
        Collections.sort(seen);
        for (int hz : seen) {
            if (modes.length() > 0) modes.append(", ");
            modes.append(hz).append(" Hz");
        }
        o.add(Item.of("Supported rates", modes.toString()));
        o.add(Item.header("Colour & brightness"));
        if (Build.VERSION.SDK_INT >= 26) o.add(Item.of("Wide colour gamut", yn(d.isWideColorGamut())));
        try {
            Display.HdrCapabilities hdr = d.getHdrCapabilities();
            int[] types = hdr == null ? new int[0] : hdr.getSupportedHdrTypes();
            o.add(Item.of("HDR", types.length > 0 ? "Yes (" + types.length + " types)" : "No"));
        } catch (Throwable ignored) {
        }
        try {
            int br = Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS);
            o.add(Item.of("Brightness", Math.round(br / 255f * 100) + "%"));
            int to = Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT);
            o.add(Item.of("Screen timeout", (to / 1000) + " s"));
        } catch (Throwable ignored) {
        }
        o.add(Item.of("Orientation", c.getResources().getConfiguration().orientation == 2 ? "Landscape" : "Portrait"));
    }

    // ------------------------------------------------------------------ camera

    private static void camera(Context c, List<Item> o) throws Exception {
        CameraManager cm = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE);
        String[] ids = cm.getCameraIdList();
        o.add(Item.of("Cameras found", ids.length));
        for (String id : ids) {
            CameraCharacteristics ch = cm.getCameraCharacteristics(id);
            Integer facing = ch.get(CameraCharacteristics.LENS_FACING);
            String f = facing == null ? "Unknown" : (facing == CameraCharacteristics.LENS_FACING_BACK ? "Back"
                    : (facing == CameraCharacteristics.LENS_FACING_FRONT ? "Front" : "External"));
            o.add(Item.header(f + " camera (id " + id + ")"));
            Size px = ch.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE);
            if (px != null) {
                o.add(Item.of("Resolution", Fmt.f1(px.getWidth() * (float) px.getHeight() / 1000000f) + " MP  (" + px.getWidth() + " x " + px.getHeight() + ")"));
            }
            SizeF ph = ch.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
            if (ph != null) o.add(Item.of("Sensor size", Fmt.f1(ph.getWidth()) + " x " + Fmt.f1(ph.getHeight()) + " mm"));
            float[] fl = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
            if (fl != null && fl.length > 0) o.add(Item.of("Focal length", Fmt.f1(fl[0]) + " mm"));
            float[] ap = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES);
            if (ap != null && ap.length > 0) o.add(Item.of("Aperture", "f/" + Fmt.f1(ap[0])));
            Boolean flash = ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
            o.add(Item.of("Flash", yn(flash != null && flash)));
            int[] ois = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION);
            o.add(Item.of("Optical stabilisation", yn(ois != null && ois.length > 1)));
            Float zoom = ch.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM);
            if (zoom != null) o.add(Item.of("Max digital zoom", Fmt.f1(zoom) + "x"));
            Integer lvl = ch.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL);
            if (lvl != null) {
                String[] names = {"Limited", "Full", "Legacy", "Level 3", "External"};
                o.add(Item.of("Camera2 level", lvl >= 0 && lvl < names.length ? names[lvl] : String.valueOf(lvl)));
            }
            Integer ori = ch.get(CameraCharacteristics.SENSOR_ORIENTATION);
            if (ori != null) o.add(Item.of("Sensor orientation", ori + "\u00B0"));
        }
    }

    // ------------------------------------------------------------------ network

    public static final class Net {
        public String type = "Offline";
        public boolean wifi;
        public String ssid = "n/a";
        public int rssi = -127;
        public int linkMbps;
        public float wifiFraction;   // 0..1
    }

    public static Net net(Context c) {
        Net n = new Net();
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network an = cm.getActiveNetwork();
            NetworkCapabilities nc = an == null ? null : cm.getNetworkCapabilities(an);
            if (nc != null) {
                if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) { n.type = "Wi-Fi"; n.wifi = true; }
                else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) n.type = "Mobile data";
                else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) n.type = "Ethernet";
                else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) n.type = "VPN";
                else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) n.type = "Bluetooth";
                else n.type = "Connected";
            }
            WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null && wm.isWifiEnabled()) {
                WifiInfo wi = wm.getConnectionInfo();
                if (wi != null && wi.getNetworkId() != -1) {
                    n.rssi = wi.getRssi();
                    n.linkMbps = wi.getLinkSpeed();
                    String s = wi.getSSID();
                    n.ssid = s == null || s.contains("unknown ssid") ? "Hidden (needs location on)" : s.replace("\"", "");
                    n.wifiFraction = Math.max(0f, Math.min(1f, WifiManager.calculateSignalLevel(n.rssi, 100) / 99f));
                }
            }
        } catch (Throwable ignored) {
        }
        return n;
    }

    private static void network(Context c, List<Item> o) {
        Net n = net(c);
        o.add(Item.header("Connection"));
        o.add(Item.of("Active network", n.type));
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
            if (nc != null) {
                o.add(Item.of("Est. downlink", (nc.getLinkDownstreamBandwidthKbps() / 1000) + " Mbps"));
                o.add(Item.of("Est. uplink", (nc.getLinkUpstreamBandwidthKbps() / 1000) + " Mbps"));
                o.add(Item.of("Metered", yn(!nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))));
                o.add(Item.of("Internet validated", yn(nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))));
            }
        } catch (Throwable ignored) {
        }
        o.add(Item.header("Wi-Fi"));
        WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        o.add(Item.of("Wi-Fi enabled", yn(wm != null && wm.isWifiEnabled())));
        if (n.wifi) {
            o.add(Item.of("Network name", n.ssid));
            o.add(Item.of("Signal", n.rssi + " dBm  (" + Fmt.pct(n.wifiFraction) + ")"));
            o.add(Item.of("Link speed", n.linkMbps + " Mbps"));
            try {
                WifiInfo wi = wm.getConnectionInfo();
                int f = wi.getFrequency();
                o.add(Item.of("Frequency", f + " MHz  (" + (f > 4900 ? "5 GHz" : "2.4 GHz") + ")"));
            } catch (Throwable ignored) {
            }
        }
        o.add(Item.header("Addresses"));
        try {
            boolean any = false;
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    String h = a.getHostAddress();
                    int pct = h.indexOf('%');
                    if (pct > 0) h = h.substring(0, pct);
                    o.add(Item.of(ni.getName(), h));
                    any = true;
                }
            }
            if (!any) o.add(Item.of("IP address", "None"));
        } catch (Throwable t) {
            o.add(Item.of("IP address", "n/a"));
        }
        o.add(Item.header("Mobile"));
        TelephonyManager tm = (TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE);
        if (tm != null) {
            o.add(Item.of("Carrier", tm.getNetworkOperatorName()));
            o.add(Item.of("SIM country", tm.getSimCountryIso() == null ? "" : tm.getSimCountryIso().toUpperCase(Locale.US)));
            String[] ss = {"Unknown", "No SIM", "PIN required", "PUK required", "Network locked", "Ready", "Not ready", "Disabled", "Error", "Restricted"};
            int st = tm.getSimState();
            o.add(Item.of("SIM state", st >= 0 && st < ss.length ? ss[st] : String.valueOf(st)));
            o.add(Item.of("Roaming", yn(tm.isNetworkRoaming())));
            String[] pt = {"None", "GSM", "CDMA", "SIP"};
            int ptype = tm.getPhoneType();
            o.add(Item.of("Phone type", ptype >= 0 && ptype < pt.length ? pt[ptype] : "Unknown"));
        }
        o.add(Item.header("Bluetooth"));
        BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
        try {
            o.add(Item.of("Bluetooth", ba == null ? "Not available" : (ba.isEnabled() ? "On" : "Off")));
        } catch (Throwable t) {
            o.add(Item.of("Bluetooth", "n/a"));
        }
    }

    // ------------------------------------------------------------------ sensors / security / features / apps

    public static String sensorType(int t) {
        switch (t) {
            case Sensor.TYPE_ACCELEROMETER: return "Accelerometer";
            case Sensor.TYPE_MAGNETIC_FIELD: return "Magnetometer";
            case Sensor.TYPE_GYROSCOPE: return "Gyroscope";
            case Sensor.TYPE_LIGHT: return "Light";
            case Sensor.TYPE_PRESSURE: return "Barometer";
            case Sensor.TYPE_PROXIMITY: return "Proximity";
            case Sensor.TYPE_GRAVITY: return "Gravity";
            case Sensor.TYPE_LINEAR_ACCELERATION: return "Linear acceleration";
            case Sensor.TYPE_ROTATION_VECTOR: return "Rotation vector";
            case Sensor.TYPE_AMBIENT_TEMPERATURE: return "Ambient temperature";
            case Sensor.TYPE_RELATIVE_HUMIDITY: return "Humidity";
            case Sensor.TYPE_STEP_COUNTER: return "Step counter";
            case Sensor.TYPE_STEP_DETECTOR: return "Step detector";
            case Sensor.TYPE_SIGNIFICANT_MOTION: return "Significant motion";
            case Sensor.TYPE_GAME_ROTATION_VECTOR: return "Game rotation";
            case Sensor.TYPE_HEART_RATE: return "Heart rate";
            default: return "Type " + t;
        }
    }

    private static void sensors(Context c, List<Item> o) {
        SensorManager sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        List<Sensor> list = sm.getSensorList(Sensor.TYPE_ALL);
        o.add(Item.header(list.size() + " sensors"));
        for (Sensor s : list) {
            o.add(Item.of(s.getName(), sensorType(s.getType()) + "  |  " + s.getVendor() + "  |  " + Fmt.f1(s.getPower()) + " mA  |  range " + Fmt.f1(s.getMaximumRange())));
        }
    }

    public static boolean looksRooted() {
        String[] paths = {"/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su", "/system/app/Superuser.apk",
                "/data/adb/magisk", "/system/sd/xbin/su", "/vendor/bin/su"};
        for (String p : paths) {
            if (new File(p).exists()) return true;
        }
        return Build.TAGS != null && Build.TAGS.contains("test-keys");
    }

    private static void security(Context c, List<Item> o) {
        KeyguardManager km = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
        PackageManager pm = c.getPackageManager();
        o.add(Item.header("Lock & biometrics"));
        o.add(Item.of("Screen lock set", yn(km.isDeviceSecure())));
        o.add(Item.of("Fingerprint hardware", yn(pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT))));
        o.add(Item.of("Face unlock hardware", yn(pm.hasSystemFeature("android.hardware.biometrics.face"))));
        o.add(Item.of("Iris hardware", yn(pm.hasSystemFeature("android.hardware.biometrics.iris"))));
        o.add(Item.header("Integrity"));
        DevicePolicyManager dpm = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
        int es = dpm.getStorageEncryptionStatus();
        String[] names = {"Unsupported", "Inactive", "Activating", "Active", "Active (default key)", "Active (per user)"};
        o.add(Item.of("Storage encryption", es >= 0 && es < names.length ? names[es] : String.valueOf(es)));
        o.add(Item.of("Root detected", looksRooted() ? "Possibly" : "No"));
        o.add(Item.of("SELinux", or(exec("getenforce"), "n/a")));
        boolean emu = Build.FINGERPRINT.startsWith("generic") || Build.HARDWARE.contains("goldfish") || Build.HARDWARE.contains("ranchu");
        o.add(Item.of("Running in emulator", yn(emu)));
        o.add(Item.header("Developer"));
        try {
            o.add(Item.of("Developer options", yn(Settings.Global.getInt(c.getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1)));
            o.add(Item.of("USB debugging", yn(Settings.Global.getInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1)));
        } catch (Throwable ignored) {
        }
    }

    private static void features(Context c, List<Item> o) {
        PackageManager pm = c.getPackageManager();
        String[][] f = {
                {"NFC", "android.hardware.nfc"}, {"Bluetooth", "android.hardware.bluetooth"},
                {"Bluetooth LE", "android.hardware.bluetooth_le"}, {"Wi-Fi", "android.hardware.wifi"},
                {"Wi-Fi Direct", "android.hardware.wifi.direct"}, {"Wi-Fi Aware", "android.hardware.wifi.aware"},
                {"GPS", "android.hardware.location.gps"}, {"Telephony", "android.hardware.telephony"},
                {"Camera flash", "android.hardware.camera.flash"}, {"Front camera", "android.hardware.camera.front"},
                {"Fingerprint", "android.hardware.fingerprint"}, {"Accelerometer", "android.hardware.sensor.accelerometer"},
                {"Gyroscope", "android.hardware.sensor.gyroscope"}, {"Compass", "android.hardware.sensor.compass"},
                {"Barometer", "android.hardware.sensor.barometer"}, {"Light sensor", "android.hardware.sensor.light"},
                {"Proximity sensor", "android.hardware.sensor.proximity"}, {"Step counter", "android.hardware.sensor.stepcounter"},
                {"Heart rate", "android.hardware.sensor.heartrate"}, {"USB host (OTG)", "android.hardware.usb.host"},
                {"USB accessory", "android.hardware.usb.accessory"}, {"Infrared", "android.hardware.consumerir"},
                {"Microphone", "android.hardware.microphone"}, {"Low-latency audio", "android.hardware.audio.low_latency"},
                {"Multitouch", "android.hardware.touchscreen.multitouch"}, {"Vulkan", "android.hardware.vulkan.version"},
                {"Ultra-wideband", "android.hardware.uwb"}, {"Secure element", "android.hardware.se.omapi.ese"},
                {"Picture-in-picture", "android.software.picture_in_picture"}, {"Live wallpaper", "android.software.live_wallpaper"},
        };
        o.add(Item.header("Supported hardware"));
        for (String[] row : f) o.add(Item.of(row[0], yn(pm.hasSystemFeature(row[1]))));
        o.add(Item.header("Totals"));
        FeatureInfo[] all = pm.getSystemAvailableFeatures();
        o.add(Item.of("System features", all == null ? 0 : all.length));
    }

    public static int[] appCounts(Context c) {
        int user = 0, sys = 0, updated = 0;
        for (ApplicationInfo ai : c.getPackageManager().getInstalledApplications(0)) {
            if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0) {
                sys++;
                if ((ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) updated++;
            } else {
                user++;
            }
        }
        return new int[]{user, sys, updated};
    }

    private static void apps(Context c, List<Item> o) {
        int[] n = appCounts(c);
        o.add(Item.header("Installed"));
        o.add(Item.of("User apps", n[0]));
        o.add(Item.of("System apps", n[1]));
        o.add(Item.of("Updated system apps", n[2]));
        o.add(Item.of("Total", n[0] + n[1]));
        o.add(Item.header("Tip"));
        o.add(Item.of("App manager", "Open Tools > App Manager to browse them"));
    }
}
