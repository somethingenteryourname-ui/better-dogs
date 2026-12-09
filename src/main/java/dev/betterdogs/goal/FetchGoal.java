package dev.betterdogs.goal;

import dev.betterdogs.Compat;
import dev.betterdogs.DogBrain;
import dev.betterdogs.DogData;
import dev.betterdogs.DogMode;
import dev.betterdogs.entity.ThrownStickEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

/** Chase a stick the owner threw and bring it back. */
public class FetchGoal extends Goal {
    private final WolfEntity wolf;
    @Nullable private ThrownStickEntity stick;
    private int repath;

    public FetchGoal(WolfEntity wolf) {
        this.wolf = wolf;
        this.setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    private boolean ableToPlay() {
        if (!wolf.isTamed() || wolf.isSitting() || wolf.isLeashed()) return false;
        DogData d = DogBrain.data(wolf);
        return d.mode != DogMode.SIT && d.mode != DogMode.SNIFF && d.latchVictim == null && d.vomitTicks <= 0;
    }

    @Override
    public boolean canStart() {
        if (!ableToPlay()) return false;
        DogData d = DogBrain.data(wolf);
        if (d.holdingStick) return wolf.getOwner() != null;
        stick = findStick();
        return stick != null;
    }

    @Override
    public boolean shouldContinue() {
        if (!ableToPlay()) return false;
        DogData d = DogBrain.data(wolf);
        if (d.holdingStick) {
            LivingEntity owner = wolf.getOwner();
            return owner != null && owner.isAlive() && Compat.world(owner) == Compat.world(wolf);
        }
        return stick != null && stick.isAlive() && wolf.squaredDistanceTo(stick) < 48 * 48;
    }

    @Nullable
    private ThrownStickEntity findStick() {
        LivingEntity owner = wolf.getOwner();
        if (owner == null) return null;
        List<ThrownStickEntity> sticks = Compat.world(wolf).getEntitiesByClass(ThrownStickEntity.class,
                wolf.getBoundingBox().expand(32), s -> s.isAlive() && s.getOwner() == owner
                        && (s.claimedBy == null || s.claimedBy.equals(wolf.getUuid())));
        ThrownStickEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (ThrownStickEntity s : sticks) {
            double dd = wolf.squaredDistanceTo(s);
            if (dd < bestD) {
                bestD = dd;
                best = s;
            }
        }
        return best;
    }

    @Override
    public void start() {
        repath = 0;
        if (stick != null) stick.claimedBy = wolf.getUuid();
        DogBrain.data(wolf).happyTicks = 200;
        wolf.setTarget(null);
    }

    @Override
    public void stop() {
        if (stick != null && stick.isAlive() && wolf.getUuid().equals(stick.claimedBy)) stick.claimedBy = null;
        stick = null;
        wolf.getNavigation().stop();
    }

    @Override
    public boolean shouldRunEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        DogData d = DogBrain.data(wolf);
        World world = Compat.world(wolf);
        d.happyTicks = Math.max(d.happyTicks, 20);
        if (!d.holdingStick) {
            if (stick == null || !stick.isAlive()) return;
            wolf.getLookControl().lookAt(stick, 30F, 30F);
            if (--repath <= 0) {
                repath = 6;
                wolf.getNavigation().startMovingTo(stick.getX(), stick.getY(), stick.getZ(), 1.55);
            }
            double reach = stick.isLanded() ? 2.6 : 1.6;
            if (wolf.squaredDistanceTo(stick) < reach) {
                stick.discard();
                stick = null;
                d.holdingStick = true;
                wolf.playSound(SoundEvents.ENTITY_ITEM_PICKUP, 0.6F, 0.8F);
                repath = 0;
            }
            return;
        }
        LivingEntity owner = wolf.getOwner();
        if (owner == null) return;
        wolf.getLookControl().lookAt(owner, 30F, 30F);
        if (--repath <= 0) {
            repath = 8;
            wolf.getNavigation().startMovingTo(owner, 1.35);
        }
        if (wolf.squaredDistanceTo(owner) < 2.6 * 2.6) {
            d.holdingStick = false;
            if (!Compat.isClient(world)) {
                ItemEntity item = new ItemEntity(world, owner.getX(), owner.getY() + 0.2, owner.getZ(), new ItemStack(Items.STICK));
                item.setPickupDelay(5);
                world.spawnEntity(item);
            }
            wolf.playSound(SoundEvents.ENTITY_ITEM_PICKUP, 0.6F, 1.3F);
            d.happyTicks = 120;
            wolf.getNavigation().stop();
        }
    }
}
