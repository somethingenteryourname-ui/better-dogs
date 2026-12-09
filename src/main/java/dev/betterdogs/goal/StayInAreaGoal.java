package dev.betterdogs.goal;

import dev.betterdogs.DogBrain;
import dev.betterdogs.DogData;
import dev.betterdogs.DogMode;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.util.math.BlockPos;

import java.util.EnumSet;

/** Walks back into the stay/guard area if the dog wandered or chased something out of it. */
public class StayInAreaGoal extends Goal {
    private final WolfEntity wolf;

    public StayInAreaGoal(WolfEntity wolf) {
        this.wolf = wolf;
        this.setControls(EnumSet.of(Control.MOVE));
    }

    private int radius(DogData d) {
        return d.mode == DogMode.GUARD ? DogBrain.GUARD_RADIUS : DogBrain.STAY_RADIUS;
    }

    @Override
    public boolean canStart() {
        DogData d = DogBrain.data(wolf);
        if (!wolf.isTamed() || wolf.isSitting() || d.anchor == null) return false;
        if (d.mode != DogMode.STAY && d.mode != DogMode.GUARD) return false;
        if (wolf.getTarget() != null && d.mode == DogMode.GUARD && wolf.getBlockPos().getSquaredDistance(d.anchor) < 18 * 18) return false;
        int r = radius(d);
        return wolf.getBlockPos().getSquaredDistance(d.anchor) > (double) r * r;
    }

    @Override
    public void start() {
        BlockPos a = DogBrain.data(wolf).anchor;
        if (a != null) wolf.getNavigation().startMovingTo(a.getX() + 0.5, a.getY(), a.getZ() + 0.5, 1.1);
    }

    @Override
    public boolean shouldContinue() {
        DogData d = DogBrain.data(wolf);
        return d.anchor != null && !wolf.getNavigation().isIdle()
                && wolf.getBlockPos().getSquaredDistance(d.anchor) > 9;
    }
}
