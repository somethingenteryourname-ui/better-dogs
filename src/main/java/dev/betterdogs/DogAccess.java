package dev.betterdogs;

/** Implemented on WolfEntity by {@code WolfEntityMixin}. */
public interface DogAccess {
    DogData bd$data();

    /** Synced bit-packed state (see {@link DogData#pack()}), readable on the client. */
    int bd$synced();

    void bd$setSynced(int value);

    static DogData data(Object wolf) {
        return ((DogAccess) wolf).bd$data();
    }

    static int synced(Object wolf) {
        return ((DogAccess) wolf).bd$synced();
    }
}
