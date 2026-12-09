package dev.betterdogs.goal;

import dev.betterdogs.Compat;
import dev.betterdogs.DogBrain;
import dev.betterdogs.DogData;
import dev.betterdogs.DogMode;
import dev.betterdogs.DogSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.EnumSet;

/** A roaming dog comes home to its owner when night falls. */
public class NightReturnGoal extends Goal {
    private final WolfEntity wolf;
    private int repath;
    private boolean arrived;

    public NightReturnGoal(WolfEntity wolf) {
        this.wolf = wolf;
        this.setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override
    public boolean canStart() {
        DogData d = DogBrain.data(wolf);
        if (!wolf.isTamed() || wolf.isSitting() || d.mode != DogMode.ROAM || d.latchVictim != null) return false;
        if (!Compat.isNight(Compat.world(wolf))) return false;
        LivingEntity owner = wolf.getOwner();
        return owner != null && Compat.world(owner) == Compat.world(wolf) && wolf.squaredDistanceTo(owner) > 6 * 6;
    }

    @Override
    public boolean shouldContinue() {
        return !arrived && canStart();
    }

    @Override
    public void start() {
        arrived = false;
        repath = 0;
        DogSounds.bark(wolf);
    }

    @Override
    public void stop() {
        arrived = false;
        wolf.getNavigation().stop();
    }

    @Override
    public boolean shouldRunEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity owner = wolf.getOwner();
        if (owner == null || !(Compat.world(wolf) instanceof ServerWorld sw)) return;
        DogData d = DogBrain.data(wolf);
        d.happyTicks = Math.max(d.happyTicks, 20);
        wolf.getLookControl().lookAt(owner, 30F, 30F);
        double dist = wolf.distanceTo(owner);
        if (dist < 3.5) {
            arrived = true;
            d.happyTicks = 160;
            DogSounds.bark(wolf);
            return;
        }
        if (--repath <= 0 || wolf.getNavigation().isIdle()) {
            repath = 15;
            if (dist < 36) {
                wolf.getNavigation().startMovingTo(owner, 1.35);
            } else {
                Vec3d dir = Compat.pos(owner).subtract(Compat.pos(wolf)).multiply(1, 0, 1).normalize();
                int x = (int) Math.floor(wolf.getX() + dir.x * 16);
                int z = (int) Math.floor(wolf.getZ() + dir.z * 16);
                int y = DogBrain.surfaceY(sw, x, z, wolf.getBlockY());
                wolf.getNavigation().startMovingTo(x + 0.5, y, z + 0.5, 1.35);
            }
        }
    }
}
