package dev.betterdogs.entity;

import dev.betterdogs.BetterDogs;
import dev.betterdogs.Compat;
import dev.betterdogs.DogBrain;
import dev.betterdogs.DogData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** A thrown stick that stays on the ground so a dog can fetch it. */
public class ThrownStickEntity extends ThrownItemEntity {
    private static final TrackedData<Boolean> LANDED =
            DataTracker.registerData(ThrownStickEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    @Nullable public UUID claimedBy;
    private int landedTicks;

    public ThrownStickEntity(EntityType<? extends ThrownStickEntity> type, World world) {
        super(type, world);
    }

    public ThrownStickEntity(World world, LivingEntity owner, ItemStack stack) {
        super(BetterDogs.THROWN_STICK, owner, world, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return Items.STICK;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(LANDED, false);
    }

    public boolean isLanded() {
        return this.dataTracker.get(LANDED);
    }

    private void land(Vec3d at) {
        this.dataTracker.set(LANDED, true);
        this.setVelocity(Vec3d.ZERO);
        this.setPosition(at.x, at.y, at.z);
        this.setNoGravity(true);
    }

    @Override
    public void tick() {
        World world = Compat.world(this);
        if (isLanded()) {
            this.baseTick();
            if (!Compat.isClient(world)) {
                landedTicks++;
                if (landedTicks > 20 * 120) dropAsItem();
            }
            return;
        }
        super.tick();
        if (!Compat.isClient(world) && this.isAlive() && this.isTouchingWater()) {
            land(Compat.pos(this).add(0, 0.1, 0));
        }
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        super.onBlockHit(hit);
        if (Compat.isClient(Compat.world(this))) return;
        Vec3d n = Vec3d.of(hit.getSide().getVector()).multiply(0.12);
        land(hit.getPos().add(n));
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        if (Compat.isClient(Compat.world(this))) return;
        Entity e = hit.getEntity();
        Entity owner = this.getOwner();
        if (e instanceof WolfEntity wolf && wolf.isTamed() && owner instanceof LivingEntity lo && wolf.isOwner(lo)) {
            DogData d = DogBrain.data(wolf);
            if (!d.holdingStick && d.latchVictim == null) {
                d.holdingStick = true;   // caught it mid-air!
                d.happyTicks = 160;
                this.discard();
                return;
            }
        }
        land(Compat.pos(this));
    }

    @Override
    public void onPlayerCollision(PlayerEntity player) {
        World world = Compat.world(this);
        if (Compat.isClient(world) || !isLanded() || landedTicks < 15 || claimedBy != null) return;
        if (player.giveItemStack(new ItemStack(Items.STICK))) {
            this.discard();
        }
    }

    private void dropAsItem() {
        World world = Compat.world(this);
        ItemEntity item = new ItemEntity(world, getX(), getY(), getZ(), new ItemStack(Items.STICK));
        world.spawnEntity(item);
        this.discard();
    }
}
