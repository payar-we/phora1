package com.axiomstudio.phora;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public class PhoraMod implements ModInitializer {
    /** 0:10 a 2:29 del video original. */
    public static final int DURATION_MILLIS = 139_000;

    private long startNanos;
    private boolean running;

    private int elapsed() {
        return (int) ((System.nanoTime() - startNanos) / 1_000_000L);
    }

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(StartPayload.ID, StartPayload.CODEC);

        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
                dispatcher.register(CommandManager.literal("phora")
                        .requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.literal("animacion1")
                                .executes(context -> start(context.getSource())))));

        // Quien entre a mitad ve el video desde el punto actual
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (running) send(handler.player, elapsed());
        });

        // Nadie recibe daño mientras mira
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(running && entity instanceof ServerPlayerEntity));

        // Al terminar (con 2 s de margen) se cierra el servidor
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (running && elapsed() >= DURATION_MILLIS + 2000) {
                running = false;
                server.stop(false);
            }
        });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> running = false);
    }

    private int start(ServerCommandSource source) {
        if (running) {
            source.sendError(Text.literal("La animación ya está en marcha"));
            return 0;
        }
        running = true;
        startNanos = System.nanoTime();
        for (ServerPlayerEntity player : source.getServer().getPlayerManager().getPlayerList()) {
            send(player, 0);
        }
        source.sendFeedback(() -> Text.literal("Momento Phora iniciado. El servidor se cerrará al terminar."), true);
        return 1;
    }

    private void send(ServerPlayerEntity player, int millis) {
        if (ServerPlayNetworking.canSend(player, StartPayload.ID)) {
            ServerPlayNetworking.send(player, new StartPayload(millis));
        }
    }
}
