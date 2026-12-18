package android.device.info.app.util;

import android.content.Context;
import android.os.Build;
import android.os.SystemClock;

import java.util.Calendar;
import java.util.Locale;
import java.util.Random;

/** Rule-based brain of Pixy, the always-smiling buddy. Knows the user's tag, the time and how long they have been here. */
public final class BuddyBrain {

    private static final Random RND = new Random();

    private static final String[] JOKES = {
            "Why did the phone go to school? To get smarter! \uD83D\uDCF1",
            "I told my phone a joke... it had no response. It must be on silent! \uD83D\uDE04",
            "Why was the RAM so calm? It had plenty of space to think! \uD83E\uDDE0",
            "What do you call a phone that sings? A Cell-o! \uD83C\uDFB6",
            "Why do batteries make bad liars? Their stories always run out of charge! \uD83D\uDD0B"
    };

    private static final String[] TIPS = {
            "Tip: dim the screen a bit to make your battery last longer!",
            "Tip: restart your phone once a week. It loves a fresh start!",
            "Tip: keep your battery between 20% and 80% to keep it healthy.",
            "Tip: Storage Analyzer in Tools shows what is eating your space.",
            "Tip: Sensor Lab has a compass and a spirit level. Try it!",
            "Tip: tap me any time to chat!",
            "Tip: hot phone? Take off the case and let it cool down."
    };

    private BuddyBrain() {}

    public static String greeting(Prefs p) {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String part;
        String emoji;
        if (h < 5) { part = "Still awake"; emoji = "\uD83C\uDF19"; }
        else if (h < 12) { part = "Good morning"; emoji = "\u2600\uFE0F"; }
        else if (h < 17) { part = "Good afternoon"; emoji = "\uD83C\uDF24\uFE0F"; }
        else if (h < 21) { part = "Good evening"; emoji = "\uD83C\uDF06"; }
        else { part = "Good night"; emoji = "\uD83C\uDF1B"; }
        return part + ", " + p.handle() + "! " + emoji;
    }

    public static String timeEmoji() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return h >= 6 && h < 18 ? "sun" : "moon";
    }

    /** A message that depends on how long the app has been open and how often it was used. */
    public static String usageLine(Prefs p, long sessionSeconds) {
        long m = sessionSeconds / 60;
        if (m >= 1 && m < 2) return "We have been together for a whole minute! \uD83C\uDF89";
        if (m >= 5 && m < 6) return "5 minutes already, " + p.firstName() + "! Time flies! \u23F3";
        if (m >= 10 && m < 11) return "10 minutes! You really love device info, don't you? \uD83D\uDE0D";
        if (m >= 30 && m < 31) return "Half an hour together. Stretch time, " + p.firstName() + "! \uD83E\uDD38";
        int launches = p.launches();
        long totalMin = p.totalSeconds() / 60;
        switch (RND.nextInt(5)) {
            case 0: return "This is visit number " + launches + "! You came back for me \uD83E\uDD7A";
            case 1: return "You have spent " + (totalMin < 1 ? "a few seconds" : totalMin + " min") + " with me in total. Yay!";
            default: return TIPS[RND.nextInt(TIPS.length)];
        }
    }

    public static String batteryLine(Context c) {
        DeviceInfoProvider.Batt b = DeviceInfoProvider.battery(c);
        int pct = Math.round(b.level * 100);
        if (b.charging && pct >= 100) return "Battery is full! You can unplug now \uD83D\uDD0C";
        if (b.charging) return "Charging... " + pct + "% \u26A1 yum!";
        if (pct <= 15) return "Battery is at " + pct + "%. Feed me a charger please! \uD83E\uDEAB";
        if (b.tempC >= 40) return "Phew, the battery is " + Fmt.f1(b.tempC) + "\u00B0C. Let it cool down!";
        return "Battery is " + pct + "%. All good! \uD83D\uDE0A";
    }

    public static String tabLine(int tab, Prefs p) {
        switch (tab) {
            case 0: return "Home sweet home! \uD83C\uDFE0";
            case 1: return "Every detail about your phone lives here \uD83D\uDD0D";
            case 2: return "Power tools! Pick one, " + p.firstName() + " \uD83D\uDE80";
            default: return "Looking good, " + p.handle() + "! \uD83D\uDE0E";
        }
    }

    /** Answers a chat message. */
    public static String reply(Context c, Prefs p, String raw, long sessionSeconds) {
        String q = raw.toLowerCase(Locale.US).trim();
        if (q.isEmpty()) return "Say something, I am listening! \uD83D\uDE04";
        if (has(q, "hello", "hi", "hey", "yo", "salam", "hola")) {
            return "Hi " + p.firstName() + "! " + "I'm Pixy and I'm always smiling \uD83D\uDE04 Ask me about your battery, RAM, storage or anything!";
        }
        if (has(q, "who are you", "your name", "what are you")) {
            return "I'm Pixy, the happy buddy living inside Device info. I run around and keep you company \uD83C\uDFC3";
        }
        if (has(q, "my name", "who am i", "my tag", "handle")) {
            return "You are " + p.name() + ", also known as " + p.handle() + "! \u2728";
        }
        if (has(q, "battery", "charge", "power")) {
            DeviceInfoProvider.Batt b = DeviceInfoProvider.battery(c);
            return "Battery: " + Fmt.pct(b.level) + ", " + b.status.toLowerCase(Locale.US) + ", health " + b.health.toLowerCase(Locale.US)
                    + ", " + Fmt.f1(b.tempC) + "\u00B0C, " + b.voltage + " mV. " + batteryLine(c);
        }
        if (has(q, "ram", "memory")) {
            DeviceInfoProvider.Mem m = DeviceInfoProvider.mem(c);
            return "RAM: " + Fmt.size(c, m.total - m.avail) + " used of " + Fmt.size(c, m.total) + " (" + Fmt.pct(m.usedFraction()) + "). "
                    + (m.usedFraction() > 0.85f ? "That's quite full, try closing some apps!" : "Plenty of room \uD83D\uDC4D");
        }
        if (has(q, "storage", "space", "disk")) {
            DeviceInfoProvider.Space s = DeviceInfoProvider.internal();
            return "Storage: " + Fmt.size(c, s.used()) + " used, " + Fmt.size(c, s.free) + " free of " + Fmt.size(c, s.total) + ".";
        }
        if (has(q, "cpu", "processor", "core", "chip")) {
            return "You have " + DeviceInfoProvider.cores() + " CPU cores. Open Info > Processor to see them live!";
        }
        if (has(q, "model", "device", "phone", "brand")) {
            return "You are holding a " + Build.MANUFACTURER + " " + Build.MODEL + ". Nice one! \uD83D\uDCF1";
        }
        if (has(q, "android", "version", "update", "patch")) {
            return "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + "), security patch " + Build.VERSION.SECURITY_PATCH + ".";
        }
        if (has(q, "wifi", "wi-fi", "network", "internet")) {
            DeviceInfoProvider.Net n = DeviceInfoProvider.net(c);
            return "You are on: " + n.type + (n.wifi ? " (" + n.rssi + " dBm)" : "") + ". Try the speed test in Tools > Network!";
        }
        if (has(q, "uptime", "restart", "reboot")) {
            return "Your phone has been awake for " + Fmt.duration(SystemClock.elapsedRealtime()) + ".";
        }
        if (has(q, "time", "date", "today")) {
            return "It is " + java.text.DateFormat.getDateTimeInstance().format(new java.util.Date()) + " \u23F0";
        }
        if (has(q, "joke", "funny", "laugh")) return JOKES[RND.nextInt(JOKES.length)];
        if (has(q, "tip", "advice", "help")) return TIPS[RND.nextInt(TIPS.length)];
        if (has(q, "thank", "thanks", "love", "cute", "good")) return "Aww, you're the best, " + p.firstName() + "! \uD83E\uDD70";
        if (has(q, "bye", "goodbye", "see you")) return "Bye bye " + p.handle() + "! I'll be right here, smiling \uD83D\uDE04";
        if (has(q, "how are you", "how r u")) return "I'm always happy! Especially when you open the app \uD83D\uDE0A";
        if (has(q, "session", "using", "usage")) {
            return "This session: " + (sessionSeconds / 60) + " min. Total: " + (p.totalSeconds() / 60) + " min over " + p.launches() + " visits.";
        }
        return "Hmm, I don't know that one yet \uD83E\uDD14 Try: battery, ram, storage, cpu, model, wifi, uptime or a joke!";
    }

    private static boolean has(String q, String... keys) {
        for (String k : keys) {
            if (k.length() <= 3) {
                // short words must match as whole words (so "hi" does not match "this")
                for (String w : q.split("[^a-z0-9]+")) {
                    if (w.equals(k)) return true;
                }
            } else if (q.contains(k)) {
                return true;
            }
        }
        return false;
    }
}
