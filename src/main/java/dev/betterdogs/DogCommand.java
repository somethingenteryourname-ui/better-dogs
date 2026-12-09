package dev.betterdogs;

/** Command ids sent from the command wheel to the server. */
public final class DogCommand {
    private DogCommand() {}

    public static final int FOLLOW = 0;
    public static final int SIT = 1;
    public static final int STAY = 2;
    public static final int ROAM = 3;
    public static final int GUARD = 4;
    /** arg = {@link SniffTarget} ordinal */
    public static final int SNIFF = 5;
    /** arg = {@link HuntFilter} ordinal */
    public static final int HUNT = 6;
    public static final int COME = 7;
    public static final int SPEAK = 8;
}
