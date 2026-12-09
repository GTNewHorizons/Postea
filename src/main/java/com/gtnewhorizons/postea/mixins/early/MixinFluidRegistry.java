package com.gtnewhorizons.postea.mixins.early;

import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.google.common.collect.BiMap;
import com.gtnewhorizons.postea.utility.TransformerRegistry;

@Mixin(value = FluidRegistry.class, remap = false)
@SuppressWarnings("unused")
public abstract class MixinFluidRegistry {

    @Shadow
    static BiMap<String, Fluid> fluids;

    @ModifyVariable(
        method = { "getFluid(Ljava/lang/String;)Lnet/minecraftforge/fluids/Fluid;",
            "isFluidRegistered(Ljava/lang/String;)Z",
            "getFluidStack(Ljava/lang/String;I)Lnet/minecraftforge/fluids/FluidStack;" },
        at = @At("HEAD"),
        argsOnly = true)
    @SuppressWarnings("unused")
    private static String onLookupFluidName(String fluidName) {
        return TransformerRegistry.resolveFluidName(fluidName, fluids);
    }

}
