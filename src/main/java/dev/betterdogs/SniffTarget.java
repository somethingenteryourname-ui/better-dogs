package dev.betterdogs;

/** Things a dog can be told to sniff out. */
public enum SniffTarget {
    VILLAGE("a village"),
    RIVER("a river"),
    SHIPWRECK("a shipwreck"),
    RUINED_PORTAL("a ruined portal"),
    MINESHAFT("a mineshaft"),
    DEATH_SPOT("where you last died"),
    HOME("your bed");

    public final String label;

    SniffTarget(String label) {
        this.label = label;
    }

    public static SniffTarget byId(int id) {
        SniffTarget[] v = values();
        return id >= 0 && id < v.length ? v[id] : VILLAGE;
    }
}
