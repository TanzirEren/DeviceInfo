package android.device.info.app.util;

import android.content.Context;
import android.content.SharedPreferences;

/** Small wrapper around SharedPreferences for the editable profile and usage stats. */
public final class Prefs {

    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("device_info_prefs", Context.MODE_PRIVATE);
    }

    public String name() { return sp.getString("name", "Olivia Rhye"); }
    public String handle() { return sp.getString("handle", "@Oliviar_"); }
    public String rating() { return sp.getString("rating", "4.9"); }
    public String posts() { return sp.getString("posts", "125"); }
    public String followers() { return sp.getString("followers", "12.4K"); }
    public int avatar() { return sp.getInt("avatar", 0); }
    public boolean following() { return sp.getBoolean("following", false); }
    public boolean bookmarked() { return sp.getBoolean("bookmarked", false); }
    public boolean gridMode() { return sp.getBoolean("grid", true); }
    public int launches() { return sp.getInt("launches", 0); }
    public long totalSeconds() { return sp.getLong("total_seconds", 0L); }

    public String firstName() {
        String n = name().trim();
        int sp = n.indexOf(' ');
        return sp > 0 ? n.substring(0, sp) : (n.isEmpty() ? "friend" : n);
    }

    public void saveProfile(String name, String handle, String rating, String posts, String followers, int avatar) {
        sp.edit().putString("name", name).putString("handle", handle).putString("rating", rating)
                .putString("posts", posts).putString("followers", followers).putInt("avatar", avatar).apply();
    }

    public void setFollowing(boolean v) { sp.edit().putBoolean("following", v).apply(); }
    public void setBookmarked(boolean v) { sp.edit().putBoolean("bookmarked", v).apply(); }
    public void setGridMode(boolean v) { sp.edit().putBoolean("grid", v).apply(); }
    public void addLaunch() { sp.edit().putInt("launches", launches() + 1).apply(); }
    public void addSeconds(long s) { sp.edit().putLong("total_seconds", totalSeconds() + s).apply(); }
}
