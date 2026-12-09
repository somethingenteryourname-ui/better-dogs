package dev.betterdogs;

/** Which mobs a golden-apple-buffed dog will hunt. */
public enum HuntFilter {
    OFF("Don't hunt"),
    HOSTILE("Hostile mobs"),
    UNDEAD("Undead mobs only"),
    PASSIVE("Passive mobs only"),
    ALL("Any mob");

    public final String label;

    HuntFilter(String label) {
        this.label = label;
    }

    public static HuntFilter byId(int id) {
        HuntFilter[] v = values();
        return id >= 0 && id < v.length ? v[id] : OFF;
    }
}
