package com.gtnewhorizons.postea.api;

import java.util.Locale;

import com.gtnewhorizons.postea.utility.TransformerRegistry;

/**
 * Public API used to rename fluids in saved fluid stacks and in {@link net.minecraftforge.fluids.FluidRegistry} lookups
 * by name.
 */
@SuppressWarnings("unused")
public abstract class FluidStackReplacementManager {

    /**
     * Renames a fluid.
     *
     * @apiNote Postea throws an {@link IllegalStateException} at load complete when a fluid is registered under the old
     *          name. Register renames before anything looks up the old name.
     * @throws IllegalArgumentException when a name is null, empty or not lowercase, when a fluid is renamed to itself
     *                                  or to a second fluid, or when the rename would loop.
     * @throws IllegalStateException    when called after load complete.
     */
    @SuppressWarnings("unused")
    public static void addSimpleReplacement(String originalName, String newName) {
        requireFluidName(originalName);
        requireFluidName(newName);
        TransformerRegistry.addFluidRename(originalName, newName);
    }

    private static void requireFluidName(String name) {
        if (name == null || name.isEmpty()) throw new IllegalArgumentException("Fluid name is null or empty");
        if (!name.equals(name.toLowerCase(Locale.ENGLISH))) {
            throw new IllegalArgumentException("Fluid name " + name + " isn't lowercase");
        }
    }

}
