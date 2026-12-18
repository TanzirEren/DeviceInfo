package android.device.info.app.util;

/** One row of device information (or a section header). */
public final class Item {
    public final String label;
    public final String value;
    public final boolean header;

    private Item(String label, String value, boolean header) {
        this.label = label;
        this.value = value == null || value.isEmpty() ? "n/a" : value;
        this.header = header;
    }

    public static Item of(String label, String value) {
        return new Item(label, value, false);
    }

    public static Item of(String label, long value) {
        return new Item(label, String.valueOf(value), false);
    }

    public static Item header(String title) {
        return new Item(title, "", true);
    }
}
