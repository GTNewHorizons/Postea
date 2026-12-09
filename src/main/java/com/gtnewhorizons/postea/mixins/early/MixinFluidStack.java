package com.gtnewhorizons.postea.mixins.early;

import net.minecraftforge.fluids.FluidStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.gtnewhorizons.postea.utility.TransformerRegistry;

@Mixin(value = FluidStack.class, remap = false)
@SuppressWarnings("unused")
public abstract class MixinFluidStack {

    /**
     * Renames the fluid as it's read, leaving the saved tag unchanged so client and server item NBT stay in sync.
     */
    @ModifyVariable(method = "loadFluidStackFromNBT", at = @At("STORE"), ordinal = 0)
    @SuppressWarnings("unused")
    private static String onReadFluidName(String fluidName) {
        return TransformerRegistry.renameFluid(fluidName);
    }

}
