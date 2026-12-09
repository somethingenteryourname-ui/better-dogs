package dev.betterdogs;

/** What a tamed dog is currently told to do. */
public enum DogMode {
    FOLLOW("Following you"),
    SIT("Resting"),
    STAY("Staying in this area"),
    ROAM("Roaming free"),
    GUARD("Guarding this spot"),
    SNIFF("Sniffing out a trail");

    public final String label;

    DogMode(String label) {
        this.label = label;
    }

    public static DogMode byId(int id) {
        DogMode[] v = values();
        return id >= 0 && id < v.length ? v[id] : FOLLOW;
    }
}
