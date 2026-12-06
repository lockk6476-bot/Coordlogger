package com.example.coordlogger.mixin;

import com.example.coordlogger.CoordLoggerClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.DeathMessageS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class DeathPacketMixin {
    @Inject(method = "onDeathMessage", at = @At("TAIL"))
    private void onDeath(DeathMessageS2CPacket packet, CallbackInfo ci) {
        CoordLoggerClient.onDeath();
    }
}
