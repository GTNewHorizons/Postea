package com.gtnewhorizons.postea.mixins.early;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.integrated.IntegratedServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.gtnewhorizons.postea.utility.IDRegistry;

/// Loads and writes the retired id table around a singleplayer server's world loading, as [MixinMinecraftServer] does
/// for a dedicated server. `IntegratedServer` overrides `loadAllWorlds` without calling the superclass, so
/// [MixinMinecraftServer] does not cover it.
@Mixin(IntegratedServer.class)
public abstract class MixinIntegratedServer {

    @Inject(method = "loadAllWorlds", at = @At("HEAD"), require = 1)
    private void postea$beginWorld(CallbackInfo ci) {
        IDRegistry.beginWorld((MinecraftServer) (Object) this);
    }

    @Inject(method = "loadAllWorlds", at = @At("TAIL"), require = 1)
    private void postea$saveTable(CallbackInfo ci) {
        IDRegistry.saveTable();
    }
}
