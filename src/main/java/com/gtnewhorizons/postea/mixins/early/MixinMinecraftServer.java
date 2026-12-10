package com.gtnewhorizons.postea.mixins.early;

import net.minecraft.server.MinecraftServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.gtnewhorizons.postea.utility.IDRegistry;

/// Loads the retired id table through [IDRegistry#beginWorld] before a dedicated server loads its worlds, and writes it
/// through [IDRegistry#saveTable] once they have loaded. [MixinIntegratedServer] does the same in singleplayer.
///
/// The table loads here because FML swallows exceptions from `FMLServerAboutToStartEvent` handlers, including the abort
/// of a [cpw.mods.fml.common.StartupQuery].
///
/// A failed write crashes the game before any world saves, so `level.dat` keeps the missing names that the table
/// records. A write during FML's `level.dat` read cannot crash the game, since FML catches the exception there and
/// falls back to `level.dat_old`.
@Mixin(MinecraftServer.class)
public abstract class MixinMinecraftServer {

    @Inject(method = "loadAllWorlds", at = @At("HEAD"), require = 1)
    private void postea$beginWorld(CallbackInfo ci) {
        IDRegistry.beginWorld((MinecraftServer) (Object) this);
    }

    @Inject(method = "loadAllWorlds", at = @At("TAIL"), require = 1)
    private void postea$saveTable(CallbackInfo ci) {
        IDRegistry.saveTable();
    }
}
