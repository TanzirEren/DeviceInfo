package android.device.info.app.util;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.device.info.app.R;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/**
 * Permission groups used by the launch gate. Logic follows the original "Foper" gate:
 * photos/videos count as granted on Android 14 when the user picked "Select photos and videos".
 */
public final class PermissionHelper {

    public static final int REQUEST_CODE = 7391;

    public static final class Group {
        public final String id;
        public final String title;
        public final String reason;
        public final int icon;
        public final String[] permissions;

        Group(String id, String title, String reason, int icon, String[] permissions) {
            this.id = id;
            this.title = title;
            this.reason = reason;
            this.icon = icon;
            this.permissions = permissions;
        }
    }

    private PermissionHelper() {}

    public static List<Group> groups() {
        List<Group> list = new ArrayList<>();
        String[] media;
        if (Build.VERSION.SDK_INT >= 34) {
            media = new String[]{"android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO",
                    "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"};
        } else if (Build.VERSION.SDK_INT >= 33) {
            media = new String[]{"android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO"};
        } else {
            media = new String[]{"android.permission.READ_EXTERNAL_STORAGE"};
        }
        list.add(new Group("media", "Photos & Videos", "Storage Analyzer measures your media files",
                R.drawable.gi_photo, media));
        list.add(new Group("phone", "Phone", "Show SIM, carrier and network details",
                R.drawable.gi_phone, new String[]{"android.permission.READ_PHONE_STATE"}));
        list.add(new Group("location", "Location", "Android needs it to reveal Wi-Fi name and signal",
                R.drawable.gi_location, new String[]{"android.permission.ACCESS_FINE_LOCATION",
                "android.permission.ACCESS_COARSE_LOCATION"}));
        return list;
    }

    private static boolean has(Context c, String p) {
        return c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean isGranted(Context c, Group g) {
        switch (g.id) {
            case "media":
                if (Build.VERSION.SDK_INT >= 33) {
                    if (has(c, "android.permission.READ_MEDIA_IMAGES") && has(c, "android.permission.READ_MEDIA_VIDEO")) {
                        return true;
                    }
                    return Build.VERSION.SDK_INT >= 34 && has(c, "android.permission.READ_MEDIA_VISUAL_USER_SELECTED");
                }
                return has(c, "android.permission.READ_EXTERNAL_STORAGE");
            case "location":
                return has(c, "android.permission.ACCESS_FINE_LOCATION") || has(c, "android.permission.ACCESS_COARSE_LOCATION");
            default:
                return has(c, g.permissions[0]);
        }
    }

    public static boolean allGranted(Context c) {
        for (Group g : groups()) {
            if (!isGranted(c, g)) return false;
        }
        return true;
    }

    public static String[] missing(Context c) {
        List<String> out = new ArrayList<>();
        for (Group g : groups()) {
            if (!isGranted(c, g)) {
                for (String p : g.permissions) {
                    if (!has(c, p)) out.add(p);
                }
            }
        }
        return out.toArray(new String[0]);
    }

    /** False when the user ticked "don't ask again" (or the system will not show the dialog any more). */
    public static boolean canAskAgain(Activity a) {
        for (String p : missing(a)) {
            if (a.shouldShowRequestPermissionRationale(p)) return true;
        }
        return false;
    }

    public static boolean hasMedia(Context c) {
        for (Group g : groups()) {
            if (g.id.equals("media")) return isGranted(c, g);
        }
        return false;
    }

    public static boolean hasLocation(Context c) {
        return has(c, "android.permission.ACCESS_FINE_LOCATION") || has(c, "android.permission.ACCESS_COARSE_LOCATION");
    }
}
