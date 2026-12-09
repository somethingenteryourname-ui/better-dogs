package dev.betterdogs.net;

import dev.betterdogs.BetterDogs;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Server -> client: you are (or are no longer) being bitten, and how close you are to shaking it off. */
public record LatchStatePayload(boolean active, float progress, int wolfId) implements CustomPayload {
    public static final CustomPayload.Id<LatchStatePayload> ID = new CustomPayload.Id<>(Identifier.of(BetterDogs.MOD_ID, "latch_state"));
    public static final PacketCodec<RegistryByteBuf, LatchStatePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.BOOLEAN, LatchStatePayload::active,
            PacketCodecs.FLOAT, LatchStatePayload::progress,
            PacketCodecs.VAR_INT, LatchStatePayload::wolfId,
            LatchStatePayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
