package dev.betterdogs;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** The few vanilla calls whose names move between snapshots live here. */
public final class Compat {
    private Compat() {}

    public static World world(Entity e) {
        return e.getEntityWorld();
    }

    public static boolean isClient(World w) {
        return w.isClient();
    }

    public static Vec3d pos(Entity e) {
        return e.getEntityPos();
    }

    /** 0..23999 */
    public static long timeOfDay(World w) {
        return Math.floorMod(w.getTimeOfDay(), 24000L);
    }

    public static boolean isNight(World w) {
        long t = timeOfDay(w);
        return t >= 12800L && t < 23200L;
    }
}
