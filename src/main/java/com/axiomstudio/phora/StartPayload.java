package com.axiomstudio.phora;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Aviso del servidor: empieza la animación (con el tiempo ya pasado). */
public record StartPayload(int elapsedMillis) implements CustomPayload {
    public static final CustomPayload.Id<StartPayload> ID =
            new CustomPayload.Id<>(Identifier.of("phora", "start"));
    public static final PacketCodec<RegistryByteBuf, StartPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_INT, StartPayload::elapsedMillis, StartPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
