package dev.betterdogs.net;

import dev.betterdogs.BetterDogs;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Client -> server: a command picked on the dog command wheel. */
public record DogCommandPayload(int entityId, int command, int arg) implements CustomPayload {
    public static final CustomPayload.Id<DogCommandPayload> ID = new CustomPayload.Id<>(Identifier.of(BetterDogs.MOD_ID, "dog_command"));
    public static final PacketCodec<RegistryByteBuf, DogCommandPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, DogCommandPayload::entityId,
            PacketCodecs.VAR_INT, DogCommandPayload::command,
            PacketCodecs.VAR_INT, DogCommandPayload::arg,
            DogCommandPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
