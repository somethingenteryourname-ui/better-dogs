package dev.betterdogs.test;

import dev.betterdogs.DogBrain;
import dev.betterdogs.client.screen.DogCommandScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.List;

public class BetterDogsClientTest implements FabricClientGameTest {
    private static final String[] VARIANTS = {"pale", "woods", "ashen", "black", "chestnut", "rusty", "spotted", "striped", "snowy"};

    @Override
    public void runTest(ClientGameTestContext ctx) {
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            sp.getClientWorld().waitForChunksRender();
            TestServerContext s = sp.getServer();
            s.runCommand("time set noon");
            s.runCommand("weather clear");
            s.runCommand("gamemode survival @a");
            s.runCommand("tp @a 0.5 ~ 0.5 180 12");
            ctx.waitTicks(10);
            for (int i = 0; i < VARIANTS.length; i++) {
                double x = -6.0 + i * 1.5;
                s.runCommand("execute at @p run summon minecraft:wolf ~" + x + " ~ ~-6 {NoAI:1b,variant:\"minecraft:" + VARIANTS[i] + "\",Rotation:[35f,0f]}");
            }
            ctx.waitTicks(40);
            ctx.takeScreenshot("bd_01_row_wild");

            // tame them all (collars), make a few sit
            s.runOnServer(server -> {
                ServerPlayerEntity p = server.getPlayerManager().getPlayerList().get(0);
                ServerWorld w = p.getEntityWorld();
                List<? extends WolfEntity> wolves = w.getEntitiesByType(EntityType.WOLF, e -> true);
                int k = 0;
                for (WolfEntity wolf : wolves) {
                    wolf.setTamedBy(p);
                    if (k++ % 3 == 0) {
                        wolf.setSitting(true);
                        wolf.setInSittingPose(true);
                    }
                }
            });
            ctx.waitTicks(40);
            ctx.takeScreenshot("bd_02_row_tamed_some_sitting");

            // close-up side view
            s.runCommand("tp @a 3.5 ~ -3.5 120 15");
            ctx.waitTicks(30);
            ctx.takeScreenshot("bd_03_closeup");
            s.runCommand("tp @a -2.0 ~ -4.0 200 25");
            ctx.waitTicks(30);
            ctx.takeScreenshot("bd_04_closeup2");

            // command wheel
            ctx.runOnClient(client -> {
                WolfEntity dog = client.world.getEntitiesByClass(WolfEntity.class, client.player.getBoundingBox().expand(20), e -> true).get(0);
                client.setScreen(new DogCommandScreen(dog));
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("bd_05_command_wheel");
            ctx.runOnClient(client -> client.setScreen(null));
            ctx.waitTicks(5);

            // wild wolf latching on the player's arm
            s.runCommand("tp @a 0.5 ~ 6.5 0 0");
            s.runCommand("execute at @p run summon minecraft:wolf ~ ~ ~3 {variant:\"minecraft:woods\"}");
            ctx.waitTicks(10);
            s.runOnServer(server -> {
                ServerPlayerEntity p = server.getPlayerManager().getPlayerList().get(0);
                ServerWorld w = p.getEntityWorld();
                for (WolfEntity wolf : w.getEntitiesByType(EntityType.WOLF, e -> !e.isTamed())) {
                    DogBrain.tryStartLatch(wolf, p);
                    break;
                }
            });
            ctx.waitTicks(20);
            ctx.takeScreenshot("bd_06_latch_hud");
            ctx.runOnClient(client -> client.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
            ctx.waitTicks(20);
            ctx.takeScreenshot("bd_07_latch_third_person");
            ctx.runOnClient(client -> client.options.setPerspective(Perspective.FIRST_PERSON));

            // ---- behaviour checks ----
            s.runOnServer(server -> {
                ServerPlayerEntity p = server.getPlayerManager().getPlayerList().get(0);
                for (WolfEntity wolf : p.getEntityWorld().getEntitiesByType(EntityType.WOLF, e -> true)) {
                    if (DogBrain.data(wolf).latchVictim != null) DogBrain.endLatch(wolf, true);
                    wolf.discard();
                }
            });
            s.runCommand("gamemode creative @a");
            s.runCommand("tp @a 0.5 ~ 0.5 0 20");
            s.runCommand("execute at @p run summon minecraft:wolf ~2 ~ ~2 {variant:\"minecraft:rusty\"}");
            s.runCommand("execute at @p run summon minecraft:wolf ~-2 ~ ~2 {variant:\"minecraft:chestnut\"}");
            ctx.waitTicks(10);
            s.runOnServer(server -> {
                ServerPlayerEntity p = server.getPlayerManager().getPlayerList().get(0);
                List<? extends WolfEntity> wolves = p.getEntityWorld().getEntitiesByType(EntityType.WOLF, e -> true);
                for (WolfEntity w : wolves) w.setTamedBy(p);
                WolfEntity a = wolves.get(0);
                WolfEntity b = wolves.get(1);
                p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.GOLDEN_APPLE, 2));
                Object r = DogBrain.tryFeed(a, p, net.minecraft.util.Hand.MAIN_HAND);
                System.out.println("BDTEST feed golden result=" + r + " buff=" + DogBrain.data(a).buffLevel + " speed=" + a.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.MOVEMENT_SPEED));
                p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.ROTTEN_FLESH, 2));
                DogBrain.tryFeed(b, p, net.minecraft.util.Hand.MAIN_HAND);
                DogBrain.handleCommand(p, a, dev.betterdogs.DogCommand.HUNT, dev.betterdogs.HuntFilter.HOSTILE.ordinal());
                DogBrain.handleCommand(p, a, dev.betterdogs.DogCommand.SNIFF, dev.betterdogs.SniffTarget.VILLAGE.ordinal());
                System.out.println("BDTEST sniff mode=" + DogBrain.data(a).mode + " pos=" + DogBrain.data(a).sniffPos);
                DogBrain.handleCommand(p, a, dev.betterdogs.DogCommand.SNIFF, dev.betterdogs.SniffTarget.RIVER.ordinal());
                System.out.println("BDTEST river mode=" + DogBrain.data(a).mode + " pos=" + DogBrain.data(a).sniffPos);
                DogBrain.handleCommand(p, a, dev.betterdogs.DogCommand.FOLLOW, 0);
                // a landed stick 7 blocks away for b... b is sick, so a should fetch it
                dev.betterdogs.entity.ThrownStickEntity stick = new dev.betterdogs.entity.ThrownStickEntity(p.getEntityWorld(), p, new net.minecraft.item.ItemStack(net.minecraft.item.Items.STICK));
                stick.setPosition(p.getX(), p.getY() + 1.5, p.getZ() + 7);
                stick.setVelocity(0, -0.2, 0.1);
                p.getEntityWorld().spawnEntity(stick);
            });
            ctx.waitTicks(40);
            ctx.takeScreenshot("bd_08_vomit_and_fetch");
            s.runOnServer(server -> {
                ServerPlayerEntity p = server.getPlayerManager().getPlayerList().get(0);
                for (WolfEntity w : p.getEntityWorld().getEntitiesByType(EntityType.WOLF, e -> true)) {
                    System.out.println("BDTEST t40 wolf " + w.getId() + " stick=" + DogBrain.data(w).holdingStick + " vomit=" + DogBrain.data(w).vomitTicks + " mode=" + DogBrain.data(w).mode + " hp=" + w.getHealth());
                }
                System.out.println("BDTEST sticks=" + p.getEntityWorld().getEntitiesByType(dev.betterdogs.BetterDogs.THROWN_STICK, e -> true).size());
            });
            ctx.waitTicks(160);
            ctx.takeScreenshot("bd_09_after_fetch");
            s.runOnServer(server -> {
                ServerPlayerEntity p = server.getPlayerManager().getPlayerList().get(0);
                for (WolfEntity w : p.getEntityWorld().getEntitiesByType(EntityType.WOLF, e -> true)) {
                    System.out.println("BDTEST t200 wolf " + w.getId() + " stick=" + DogBrain.data(w).holdingStick + " dist=" + w.distanceTo(p));
                }
                System.out.println("BDTEST sticks=" + p.getEntityWorld().getEntitiesByType(dev.betterdogs.BetterDogs.THROWN_STICK, e -> true).size()
                        + " items=" + p.getEntityWorld().getEntitiesByType(EntityType.ITEM, e -> true).size());
            });
        }
    }
}
