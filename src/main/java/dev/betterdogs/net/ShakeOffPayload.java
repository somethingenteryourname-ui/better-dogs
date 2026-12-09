package dev.betterdogs.net;

import dev.betterdogs.BetterDogs;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Client -> server: one press of the shake-off key while a wolf is biting you. */
public record ShakeOffPayload() implements CustomPayload {
    public static final ShakeOffPayload INSTANCE = new ShakeOffPayload();
    public static final CustomPayload.Id<ShakeOffPayload> ID = new CustomPayload.Id<>(Identifier.of(BetterDogs.MOD_ID, "shake_off"));
    public static final PacketCodec<RegistryByteBuf, ShakeOffPayload> CODEC = PacketCodec.unit(INSTANCE);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
