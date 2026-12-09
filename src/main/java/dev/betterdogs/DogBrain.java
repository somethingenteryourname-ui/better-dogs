package dev.betterdogs;

import com.mojang.datafixers.util.Pair;
import dev.betterdogs.net.LatchStatePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** All the server-side dog behaviour that isn't an AI goal. */
public final class DogBrain {
    private DogBrain() {}

    /** victim player -> wolf currently biting their arm */
    public static final Map<UUID, WolfEntity> LATCHES = new HashMap<>();

    public static final int GOLDEN_TICKS = 20 * 60 * 3;      // 3 minutes
    public static final int ENCHANTED_TICKS = 20 * 60 * 8;   // 8 minutes
    public static final double FERAL_PACK_CHANCE = 0.35;
    public static final int STAY_RADIUS = 20;
    public static final int GUARD_RADIUS = 8;

    private static final Identifier SPEED_ID = Identifier.of(BetterDogs.MOD_ID, "buff_speed");
    private static final Identifier DAMAGE_ID = Identifier.of(BetterDogs.MOD_ID, "buff_damage");
    private static final Identifier ARMOR_ID = Identifier.of(BetterDogs.MOD_ID, "buff_armor");
    private static final Identifier HEALTH_ID = Identifier.of(BetterDogs.MOD_ID, "buff_health");
    private static final Identifier KNOCKBACK_ID = Identifier.of(BetterDogs.MOD_ID, "buff_knockback");

    // ------------------------------------------------------------------ helpers

    public static DogData data(WolfEntity wolf) {
        return DogAccess.data(wolf);
    }

    public static String name(WolfEntity wolf) {
        return wolf.hasCustomName() ? wolf.getName().getString() : "Your dog";
    }

    private static void tell(PlayerEntity player, String msg, Formatting color) {
        player.sendMessage(Text.literal(msg).formatted(color), true);
    }

    @Nullable
    public static ServerPlayerEntity ownerPlayer(WolfEntity wolf) {
        LivingEntity owner = wolf.getOwner();
        return owner instanceof ServerPlayerEntity p ? p : null;
    }

    public static Vec3d mouthPos(WolfEntity wolf) {
        Vec3d fwd = Vec3d.fromPolar(0, wolf.bodyYaw);
        return Compat.pos(wolf).add(fwd.multiply(0.55 * wolf.getScale())).add(0, 0.55 * wolf.getScale(), 0);
    }

    // ------------------------------------------------------------------ per tick

    public static void tick(WolfEntity wolf) {
        World world = Compat.world(wolf);
        if (!(world instanceof ServerWorld sw)) return;
        DogData d = data(wolf);

        if (wolf.isTamed()) {
            d.feral = false;
            if (wolf.isSitting() && d.mode != DogMode.SIT) {
                setMode(wolf, DogMode.SIT);   // vanilla right-click made it sit
            } else if (!wolf.isSitting() && d.mode == DogMode.SIT) {
                setMode(wolf, DogMode.FOLLOW);
            }
        } else if (!d.spawnChecked) {
            d.spawnChecked = true;
        }

        if (d.happyTicks > 0) d.happyTicks--;
        if (d.sniffAnimTicks > 0) d.sniffAnimTicks--;
        if (d.latchCooldown > 0) d.latchCooldown--;
        if (d.sniffMessageCooldown > 0) d.sniffMessageCooldown--;

        // buff
        if (d.buffTicks > 0) {
            d.buffTicks--;
            ensureBuffModifiers(wolf, d.buffLevel);
            if (wolf.age % 6 == 0) {
                ParticleEffect p = d.buffLevel >= 2 ? ParticleTypes.ENCHANT : ParticleTypes.WAX_ON;
                sw.spawnParticles(p, wolf.getX(), wolf.getY() + 0.6, wolf.getZ(), 2, 0.3, 0.3, 0.3, 0.02);
            }
            if (d.buffTicks == 0) clearBuff(wolf);
        } else if (d.buffLevel != 0) {
            clearBuff(wolf);
        }

        // food poisoning
        if (d.pendingVomitTicks > 0 && --d.pendingVomitTicks == 0) startVomit(wolf);
        if (d.vomitTicks > 0) {
            d.vomitTicks--;
            wolf.getNavigation().stop();
            if (d.vomitTicks % 3 == 0 && d.vomitTicks < 40) {
                Vec3d m = mouthPos(wolf);
                ItemStack chunk = new ItemStack(d.vomitTicks % 2 == 0 ? Items.ROTTEN_FLESH : Items.BEETROOT);
                sw.spawnParticles(new ItemStackParticleEffect(ParticleTypes.ITEM, chunk), m.x, m.y - 0.1, m.z, 4, 0.05, 0.02, 0.05, 0.08);
                sw.spawnParticles(ParticleTypes.SNEEZE, m.x, m.y - 0.1, m.z, 2, 0.05, 0.02, 0.05, 0.02);
            }
        }

        if (d.latchVictim != null) tickLatch(wolf, sw, d);

        d.returningForNight = d.mode == DogMode.ROAM && Compat.isNight(world);

        int packed = d.pack();
        if (packed != DogAccess.synced(wolf)) ((DogAccess) wolf).bd$setSynced(packed);
    }

    // ------------------------------------------------------------------ commands

    public static void setMode(WolfEntity wolf, DogMode mode) {
        DogData d = data(wolf);
        d.mode = mode;
        if (mode != DogMode.SNIFF) {
            d.sniffTarget = null;
            d.sniffPos = null;
        }
        wolf.setSitting(mode == DogMode.SIT);
        if (mode == DogMode.STAY || mode == DogMode.GUARD) {
            d.anchor = wolf.getBlockPos();
            wolf.setPositionTarget(d.anchor, mode == DogMode.STAY ? STAY_RADIUS : GUARD_RADIUS);
        } else {
            d.anchor = null;
            wolf.clearPositionTarget();
        }
        if (mode == DogMode.SIT) wolf.getNavigation().stop();
    }

    public static void handleCommand(ServerPlayerEntity player, WolfEntity wolf, int command, int arg) {
        if (!wolf.isTamed() || !wolf.isOwner(player)) return;
        if (Compat.world(wolf) != Compat.world(player) || wolf.squaredDistanceTo(player) > 64 * 64) return;
        DogData d = data(wolf);
        String n = name(wolf);
        d.happyTicks = Math.max(d.happyTicks, 30);
        switch (command) {
            case DogCommand.FOLLOW -> {
                setMode(wolf, DogMode.FOLLOW);
                tell(player, n + " is following you.", Formatting.GREEN);
            }
            case DogCommand.SIT -> {
                setMode(wolf, DogMode.SIT);
                tell(player, n + " lies down to rest.", Formatting.GREEN);
            }
            case DogCommand.STAY -> {
                setMode(wolf, DogMode.STAY);
                tell(player, n + " will stay within " + STAY_RADIUS + " blocks of here.", Formatting.GREEN);
            }
            case DogCommand.ROAM -> {
                setMode(wolf, DogMode.ROAM);
                tell(player, n + " runs off to explore. It'll come back to you at night.", Formatting.GREEN);
            }
            case DogCommand.GUARD -> {
                setMode(wolf, DogMode.GUARD);
                tell(player, n + " is guarding this spot.", Formatting.GREEN);
            }
            case DogCommand.SNIFF -> startSniff(player, wolf, SniffTarget.byId(arg));
            case DogCommand.HUNT -> {
                d.hunt = HuntFilter.byId(arg);
                String extra = d.hunt == HuntFilter.OFF ? "" :
                        (d.buffLevel > 0 ? "" : " (needs a golden apple buff first)");
                tell(player, n + " will hunt: " + d.hunt.label + extra, d.hunt == HuntFilter.OFF ? Formatting.GRAY : Formatting.GOLD);
            }
            case DogCommand.COME -> {
                setMode(wolf, DogMode.FOLLOW);
                wolf.getNavigation().startMovingTo(player, 1.3);
                bark(wolf);
            }
            case DogCommand.SPEAK -> bark(wolf);
            default -> { }
        }
        int packed = d.pack();
        ((DogAccess) wolf).bd$setSynced(packed);
    }

    public static void bark(WolfEntity wolf) {
        DogSounds.bark(wolf);
    }

    // ------------------------------------------------------------------ sniffing

    public static void startSniff(ServerPlayerEntity player, WolfEntity wolf, SniffTarget target) {
        ServerWorld sw = (ServerWorld) Compat.world(wolf);
        BlockPos origin = wolf.getBlockPos();
        BlockPos found = null;
        try {
            switch (target) {
                case VILLAGE -> found = sw.locateStructure(StructureTags.VILLAGE, origin, 64, false);
                case SHIPWRECK -> found = sw.locateStructure(StructureTags.SHIPWRECK, origin, 64, false);
                case RUINED_PORTAL -> found = sw.locateStructure(StructureTags.RUINED_PORTAL, origin, 64, false);
                case MINESHAFT -> found = sw.locateStructure(StructureTags.MINESHAFT, origin, 48, false);
                case RIVER -> {
                    Pair<BlockPos, RegistryEntry<Biome>> r = sw.locateBiome(b -> b.isIn(BiomeTags.IS_RIVER), origin, 3200, 32, 64);
                    found = r == null ? null : r.getFirst();
                }
                case DEATH_SPOT -> found = player.getLastDeathPos()
                        .filter(g -> g.dimension().equals(sw.getRegistryKey()))
                        .map(g -> g.pos()).orElse(null);
                case HOME -> found = DogSounds.respawnPos(player, sw);
            }
        } catch (Exception e) {
            BetterDogs.LOGGER.warn("Sniff search failed", e);
        }
        String n = name(wolf);
        if (found == null) {
            DogSounds.whine(wolf);
            tell(player, n + " can't pick up a scent of " + target.label + " around here.", Formatting.RED);
            return;
        }
        if (found.getSquaredDistance(origin) < 10 * 10) {
            bark(wolf);
            tell(player, n + " says " + target.label + " is right here!", Formatting.GREEN);
            return;
        }
        setMode(wolf, DogMode.SNIFF);
        DogData d = data(wolf);
        d.sniffTarget = target;
        d.sniffPos = found;
        d.sniffAnimTicks = 40;
        bark(wolf);
        int dist = (int) Math.sqrt(found.getSquaredDistance(origin.getX(), found.getY(), origin.getZ()));
        tell(player, n + " caught the scent of " + target.label + " (" + dist + " blocks away). Follow it!", Formatting.AQUA);
    }

    public static String direction(PlayerEntity viewer, BlockPos to) {
        double dx = to.getX() + 0.5 - viewer.getX();
        double dz = to.getZ() + 0.5 - viewer.getZ();
        float angle = (float) (MathHelper.atan2(dz, dx) * (180F / Math.PI)) - 90F;
        float rel = MathHelper.wrapDegrees(angle - viewer.getYaw());
        String[] arrows = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
        int idx = Math.floorMod(Math.round(rel / 45F), 8);
        return arrows[idx];
    }

    public static void sniffProgress(WolfEntity wolf, @Nullable PlayerEntity owner) {
        DogData d = data(wolf);
        if (owner == null || d.sniffPos == null || d.sniffTarget == null) return;
        if (d.sniffMessageCooldown > 0) return;
        d.sniffMessageCooldown = 40;
        double dx = d.sniffPos.getX() - owner.getX();
        double dz = d.sniffPos.getZ() - owner.getZ();
        int dist = (int) Math.sqrt(dx * dx + dz * dz);
        tell(owner, "🐾 " + name(wolf) + " is tracking " + d.sniffTarget.label + " " + direction(owner, d.sniffPos) + " " + dist + " blocks", Formatting.AQUA);
    }

    public static void sniffFound(WolfEntity wolf) {
        DogData d = data(wolf);
        PlayerEntity owner = ownerPlayer(wolf);
        if (owner != null && d.sniffTarget != null) {
            tell(owner, name(wolf) + " found " + d.sniffTarget.label + "!", Formatting.GREEN);
        }
        bark(wolf);
        d.happyTicks = 100;
        setMode(wolf, DogMode.FOLLOW);
    }

    public static int surfaceY(ServerWorld sw, int x, int z, int fallback) {
        if (!sw.isChunkLoaded(x >> 4, z >> 4)) return fallback;
        return sw.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    // ------------------------------------------------------------------ feeding

    private static boolean isBadFood(ItemStack stack) {
        return stack.isOf(Items.ROTTEN_FLESH) || stack.isOf(Items.SPIDER_EYE) || stack.isOf(Items.POISONOUS_POTATO)
                || stack.isOf(Items.PUFFERFISH) || stack.isOf(Items.CHICKEN) || stack.isOf(Items.SUSPICIOUS_STEW);
    }

    /** Returns null to let vanilla handle the interaction. */
    @Nullable
    public static ActionResult tryFeed(WolfEntity wolf, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (!wolf.isTamed() || !wolf.isOwner(player)) return null;
        FoodComponent food = stack.get(DataComponentTypes.FOOD);
        if (food == null) return null;
        boolean golden = stack.isOf(Items.GOLDEN_APPLE);
        boolean enchanted = stack.isOf(Items.ENCHANTED_GOLDEN_APPLE);
        boolean bad = isBadFood(stack);
        if (!golden && !enchanted && !bad && wolf.getHealth() >= wolf.getMaxHealth() && wolf.isBreedingItem(stack)) {
            return null; // full health + meat: vanilla love mode / breeding
        }
        World world = Compat.world(wolf);
        if (Compat.isClient(world)) return ActionResult.SUCCESS;
        ServerWorld sw = (ServerWorld) world;
        DogData d = data(wolf);

        ItemStack eaten = stack.copyWithCount(1);
        stack.decrementUnlessCreative(1, player);
        Vec3d m = mouthPos(wolf);
        sw.spawnParticles(new ItemStackParticleEffect(ParticleTypes.ITEM, eaten), m.x, m.y, m.z, 10, 0.15, 0.1, 0.15, 0.06);
        sw.playSound(null, wolf.getX(), wolf.getY(), wolf.getZ(), SoundEvents.ENTITY_FOX_EAT, SoundCategory.NEUTRAL, 1.0F, 0.9F + wolf.getRandom().nextFloat() * 0.2F);

        if (golden || enchanted) {
            int level = enchanted ? 2 : 1;
            applyBuff(wolf, level, enchanted ? ENCHANTED_TICKS : GOLDEN_TICKS);
            wolf.heal(enchanted ? 40F : 8F);
            sw.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, wolf.getX(), wolf.getY() + 0.7, wolf.getZ(), enchanted ? 40 : 15, 0.4, 0.5, 0.4, 0.3);
            String what = enchanted ? "SUPER buffed" : "buffed";
            int mins = (enchanted ? ENCHANTED_TICKS : GOLDEN_TICKS) / 1200;
            tell(player, name(wolf) + " is " + what + " for " + mins + " minutes! Use the command wheel to pick what it hunts.", Formatting.GOLD);
            d.happyTicks = 80;
        } else if (bad) {
            d.pendingVomitTicks = 30;
            tell(player, name(wolf) + " doesn't look so good...", Formatting.YELLOW);
        } else {
            wolf.heal(Math.max(2F, food.nutrition() * 1.5F));
            sw.spawnParticles(ParticleTypes.HEART, wolf.getX(), wolf.getY() + 0.9, wolf.getZ(), 2, 0.3, 0.2, 0.3, 0.0);
            d.happyTicks = 60;
        }
        return ActionResult.SUCCESS;
    }

    private static void startVomit(WolfEntity wolf) {
        DogData d = data(wolf);
        if (!(Compat.world(wolf) instanceof ServerWorld sw)) return;
        d.vomitTicks = 50;
        wolf.setSitting(false);
        wolf.damage(sw, wolf.getDamageSources().generic(), 4.0F);
        wolf.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 120, 1));
        sw.playSound(null, wolf.getX(), wolf.getY(), wolf.getZ(), SoundEvents.ENTITY_PLAYER_BURP, SoundCategory.NEUTRAL, 1.0F, 0.45F);
        sw.playSound(null, wolf.getX(), wolf.getY(), wolf.getZ(), SoundEvents.ENTITY_LLAMA_SPIT, SoundCategory.NEUTRAL, 1.0F, 0.6F);
    }

    // ------------------------------------------------------------------ buffs

    public static void applyBuff(WolfEntity wolf, int level, int ticks) {
        DogData d = data(wolf);
        if (level >= d.buffLevel) {
            d.buffLevel = level;
            d.buffTicks = Math.max(d.buffTicks, ticks);
        } else {
            d.buffTicks = Math.max(d.buffTicks, ticks / 2);
        }
        removeModifiers(wolf);
        ensureBuffModifiers(wolf, d.buffLevel);
    }

    private static void mod(WolfEntity wolf, RegistryEntry<EntityAttribute> attr, Identifier id, double value, EntityAttributeModifier.Operation op) {
        EntityAttributeInstance inst = wolf.getAttributeInstance(attr);
        if (inst == null || inst.hasModifier(id)) return;
        inst.addTemporaryModifier(new EntityAttributeModifier(id, value, op));
    }

    private static void ensureBuffModifiers(WolfEntity wolf, int level) {
        if (level <= 0) return;
        boolean big = level >= 2;
        mod(wolf, EntityAttributes.MOVEMENT_SPEED, SPEED_ID, big ? 1.0 : 0.5, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        mod(wolf, EntityAttributes.ATTACK_DAMAGE, DAMAGE_ID, big ? 12.0 : 4.0, EntityAttributeModifier.Operation.ADD_VALUE);
        mod(wolf, EntityAttributes.ARMOR, ARMOR_ID, big ? 12.0 : 4.0, EntityAttributeModifier.Operation.ADD_VALUE);
        mod(wolf, EntityAttributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID, big ? 0.9 : 0.4, EntityAttributeModifier.Operation.ADD_VALUE);
        if (big) mod(wolf, EntityAttributes.MAX_HEALTH, HEALTH_ID, 20.0, EntityAttributeModifier.Operation.ADD_VALUE);
    }

    private static void removeModifiers(WolfEntity wolf) {
        remove(wolf, EntityAttributes.MOVEMENT_SPEED, SPEED_ID);
        remove(wolf, EntityAttributes.ATTACK_DAMAGE, DAMAGE_ID);
        remove(wolf, EntityAttributes.ARMOR, ARMOR_ID);
        remove(wolf, EntityAttributes.KNOCKBACK_RESISTANCE, KNOCKBACK_ID);
        remove(wolf, EntityAttributes.MAX_HEALTH, HEALTH_ID);
    }

    private static void remove(WolfEntity wolf, RegistryEntry<EntityAttribute> attr, Identifier id) {
        EntityAttributeInstance inst = wolf.getAttributeInstance(attr);
        if (inst != null) inst.removeModifier(id);
    }

    public static void clearBuff(WolfEntity wolf) {
        DogData d = data(wolf);
        boolean had = d.buffLevel > 0;
        d.buffLevel = 0;
        d.buffTicks = 0;
        removeModifiers(wolf);
        if (wolf.getHealth() > wolf.getMaxHealth()) wolf.setHealth(wolf.getMaxHealth());
        if (had) {
            ServerPlayerEntity owner = ownerPlayer(wolf);
            if (owner != null && owner.squaredDistanceTo(wolf) < 64 * 64) {
                tell(owner, name(wolf) + "'s golden apple buff wore off.", Formatting.GRAY);
            }
        }
    }

    /** Should a buffed dog hunt this mob? */
    public static boolean canHunt(WolfEntity wolf, LivingEntity target) {
        DogData d = data(wolf);
        if (d.buffLevel <= 0 || d.hunt == HuntFilter.OFF) return false;
        if (target == wolf || !target.isAlive() || target instanceof PlayerEntity) return false;
        if (target instanceof MerchantEntity || target instanceof CreeperEntity) return false;
        if (target instanceof net.minecraft.entity.passive.IronGolemEntity || target instanceof net.minecraft.entity.passive.SnowGolemEntity) return false;
        if (target instanceof TameableEntity t && t.isTamed()) return false;
        if (target instanceof AbstractHorseEntity h && h.isTame()) return false;
        if (target instanceof WolfEntity) return false;
        if (wolf.squaredDistanceTo(target) > 24 * 24) return false;
        boolean undead = target.getType().isIn(EntityTypeTags.UNDEAD);
        boolean hostile = target instanceof Monster;
        boolean passive = target instanceof AnimalEntity;
        return switch (d.hunt) {
            case UNDEAD -> undead;
            case HOSTILE -> hostile;
            case PASSIVE -> passive;
            case ALL -> undead || hostile || passive;
            default -> false;
        };
    }

    public static boolean canGuardAttack(WolfEntity wolf, LivingEntity target) {
        DogData d = data(wolf);
        if (d.mode != DogMode.GUARD || d.anchor == null) return false;
        if (!(target instanceof Monster) || target instanceof CreeperEntity) return false;
        return target.getBlockPos().getSquaredDistance(d.anchor) < 16 * 16;
    }

    // ------------------------------------------------------------------ wild packs

    public static void onNaturalSpawn(WolfEntity wolf) {
        DogData d = data(wolf);
        d.spawnChecked = true;
        if (wolf.isTamed()) return;
        World world = Compat.world(wolf);
        // join the mood of a pack that's already nearby, otherwise roll for this pack
        for (WolfEntity other : world.getEntitiesByClass(WolfEntity.class, wolf.getBoundingBox().expand(16), w -> w != wolf && !w.isTamed())) {
            DogData od = data(other);
            if (od.spawnChecked) {
                d.feral = od.feral;
                return;
            }
        }
        d.feral = wolf.getRandom().nextDouble() < FERAL_PACK_CHANCE;
    }

    public static boolean isFeral(WolfEntity wolf) {
        return !wolf.isTamed() && data(wolf).feral;
    }

    // ------------------------------------------------------------------ latch bite

    public static boolean tryStartLatch(WolfEntity wolf, ServerPlayerEntity player) {
        DogData d = data(wolf);
        if (wolf.isTamed() || wolf.isBaby() || d.latchCooldown > 0 || d.latchVictim != null) return false;
        if (player.isCreative() || player.isSpectator() || !player.isAlive()) return false;
        WolfEntity existing = LATCHES.get(player.getUuid());
        if (existing != null && existing.isAlive() && existing != wolf) return false;
        ServerWorld sw = (ServerWorld) Compat.world(wolf);
        d.latchVictim = player.getUuid();
        d.latchProgress = 0;
        d.latchTicks = 0;
        LATCHES.put(player.getUuid(), wolf);
        DogSounds.growl(wolf);
        player.damage(sw, wolf.getDamageSources().mobAttack(wolf), (float) wolf.getAttributeValue(EntityAttributes.ATTACK_DAMAGE));
        player.setVelocity(Vec3d.ZERO);
        player.velocityModified = true;
        ServerPlayNetworking.send(player, new LatchStatePayload(true, 0F, wolf.getId()));
        return true;
    }

    private static void tickLatch(WolfEntity wolf, ServerWorld sw, DogData d) {
        Entity e = sw.getEntity(d.latchVictim);
        if (!(e instanceof ServerPlayerEntity p) || !p.isAlive() || !wolf.isAlive() || wolf.isTamed()
                || p.isCreative() || p.isSpectator() || p.squaredDistanceTo(wolf) > 6 * 6) {
            endLatch(wolf, false);
            return;
        }
        d.latchTicks++;
        d.latchProgress = Math.max(0F, d.latchProgress - 0.6F);

        // hang off the player's right arm, facing them
        float yaw = p.getYaw();
        Vec3d fwd = Vec3d.fromPolar(0, yaw);
        Vec3d right = new Vec3d(-fwd.z, 0, fwd.x);
        Vec3d at = Compat.pos(p).add(fwd.multiply(0.72)).add(right.multiply(0.42));
        float face = MathHelper.wrapDegrees(yaw + 180F);
        wolf.refreshPositionAndAngles(at.x, p.getY() + 0.05, at.z, face, 0F);
        wolf.setBodyYaw(face);
        wolf.setHeadYaw(face);
        wolf.setVelocity(Vec3d.ZERO);
        wolf.getNavigation().stop();
        wolf.setTarget(p);

        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 15, 3, false, false, false));

        if (d.latchTicks % 20 == 0) {
            float dmg = 1.5F + (float) wolf.getAttributeValue(EntityAttributes.ATTACK_DAMAGE) * 0.25F;
            p.damage(sw, wolf.getDamageSources().mobAttack(wolf), dmg);
            p.setVelocity(Vec3d.ZERO);
            p.velocityModified = true;
            Vec3d m = mouthPos(wolf);
            sw.spawnParticles(ParticleTypes.DAMAGE_INDICATOR, m.x, m.y + 0.3, m.z, 2, 0.1, 0.1, 0.1, 0.0);
        }
        if (d.latchTicks % 28 == 0) DogSounds.growl(wolf);
        if (d.latchTicks % 2 == 0) {
            ServerPlayNetworking.send(p, new LatchStatePayload(true, d.latchProgress / 100F, wolf.getId()));
        }
        if (d.latchProgress >= 100F) endLatch(wolf, true);
    }

    public static void onShake(ServerPlayerEntity player) {
        WolfEntity wolf = LATCHES.get(player.getUuid());
        if (wolf == null) return;
        DogData d = data(wolf);
        if (d.latchVictim == null) {
            LATCHES.remove(player.getUuid());
            return;
        }
        d.latchProgress += 7.5F;
        player.swingHand(Hand.MAIN_HAND, true);
        if (d.latchProgress >= 100F) endLatch(wolf, true);
    }

    /** The player hit the wolf that's biting them. */
    public static void onLatchedWolfHit(WolfEntity wolf, Entity attacker) {
        DogData d = data(wolf);
        if (d.latchVictim != null && attacker != null && d.latchVictim.equals(attacker.getUuid())) {
            d.latchProgress += 25F;
            if (d.latchProgress >= 100F) endLatch(wolf, true);
        }
    }

    public static void endLatch(WolfEntity wolf, boolean shookOff) {
        DogData d = data(wolf);
        UUID victim = d.latchVictim;
        d.latchVictim = null;
        d.latchProgress = 0;
        d.latchCooldown = shookOff ? 140 : 60;
        if (victim == null) return;
        if (LATCHES.get(victim) == wolf) LATCHES.remove(victim);
        World world = Compat.world(wolf);
        if (!(world instanceof ServerWorld sw)) return;
        Entity e = sw.getEntity(victim);
        if (e instanceof ServerPlayerEntity p) {
            ServerPlayNetworking.send(p, new LatchStatePayload(false, 0F, wolf.getId()));
            if (shookOff) {
                Vec3d away = Compat.pos(wolf).subtract(Compat.pos(p)).normalize();
                wolf.setVelocity(away.x * 0.7, 0.35, away.z * 0.7);
                wolf.velocityModified = true;
                DogSounds.whine(wolf);
                p.sendMessage(Text.literal("You shook it off!").formatted(Formatting.GREEN), true);
            }
        }
    }
}
