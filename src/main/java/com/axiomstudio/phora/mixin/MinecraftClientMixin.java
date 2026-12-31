package com.axiomstudio.phora.mixin;

import com.axiomstudio.phora.PhoraClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bloquea chat, inventario y menús durante la animación. */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void phora$lock(Screen screen, CallbackInfo info) {
        if (!PhoraClient.locked) return;
        // Pantallas de desconexión: el servidor se ha cerrado, se libera
        if (screen instanceof DisconnectedScreen || screen instanceof ProgressScreen
                || screen instanceof MessageScreen || screen instanceof TitleScreen
                || screen instanceof MultiplayerScreen) {
            PhoraClient.locked = false;
            return;
        }
        info.cancel();
    }
}
