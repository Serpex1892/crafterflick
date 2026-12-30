package dev.crafterflick.mixin;

import dev.crafterflick.CrafterFlick;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.OpenScreenS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the crafter screen from popping up when the mod opened it, so you can keep walking. */
@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {
    @Inject(method = "onOpenScreen", at = @At("HEAD"), cancellable = true)
    private void crafterflick$hideScreen(OpenScreenS2CPacket packet, CallbackInfo ci) {
        // The method first runs on the network thread and is then repeated on the game thread.
        if (!MinecraftClient.getInstance().isOnThread()) return;
        if (CrafterFlick.flicker != null
                && CrafterFlick.flicker.onOpenScreen(packet.getSyncId(), packet.getScreenHandlerType())) {
            ci.cancel();
        }
    }
}
