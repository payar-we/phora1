package com.axiomstudio.phora;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;

public class PhoraClient implements ClientModInitializer {
    /** Mientras sea true no se puede abrir ninguna otra pantalla. */
    public static boolean locked;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(StartPayload.ID, (payload, context) -> {
            MinecraftClient client = context.client();
            if (client.player != null) client.player.closeHandledScreen();
            locked = false;
            client.getSoundManager().stopAll();
            client.setScreen(new PhoraScreen(payload.elapsedMillis()));
            locked = true;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            locked = false;
            client.execute(() -> client.getSoundManager().stopAll());
        });
    }
}
