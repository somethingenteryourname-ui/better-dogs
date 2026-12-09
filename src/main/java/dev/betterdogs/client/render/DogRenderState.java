package dev.betterdogs.client.render;

import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

public class DogRenderState extends LivingEntityRenderState {
    public Identifier texture;
    public float tailAngle;
    public boolean sitting;
    public boolean angry;
    public boolean tamed;
    public float begProgress;
    public float shakeProgress;
    public float wetness = 1.0F;
    @Nullable public DyeColor collarColor;
    public ItemStack bodyArmor = ItemStack.EMPTY;

    // Better Dogs state
    public boolean latching;
    public boolean holdingStick;
    public boolean vomiting;
    public boolean sniffing;
    public boolean happy;
    public boolean softWag;
    public boolean panting;
    public int buffLevel;
    public float attackSwing;
}
