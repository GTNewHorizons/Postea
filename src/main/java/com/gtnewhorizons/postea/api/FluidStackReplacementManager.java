package com.gtnewhorizons.postea.api;

import java.util.Locale;

import com.gtnewhorizons.postea.utility.TransformerRegistry;

/**
 * Public API used to rename fluids via postea's handler system.
 */
@SuppressWarnings("unused")
public abstract class FluidStackReplacementManager {

    /**
     * Renames a fluid in place. Both names are lowercased, like every Forge
     * fluid name, and chained renames resolve to the last name.
     *
     * @apiNote The old name is retired: no fluid may be registered under it again while the rename exists. Register
     *          renames before anything looks up the old name.
     *
     * @param originalName The name of the fluid to rename.
     * @param fluidName    The name of the fluid to rename it to.
     * @throws IllegalArgumentException when a fluid is renamed to itself or to a second fluid, or the rename would
     *                                  loop.
     */
    @SuppressWarnings("unused")
    public static void addSimpleReplacement(String originalName, String fluidName) {
        if (originalName == null) throw new IllegalArgumentException("original name is null");
        if (fluidName == null) throw new IllegalArgumentException("fluid name is null");
        TransformerRegistry
            .addFluidRename(originalName.toLowerCase(Locale.ENGLISH), fluidName.toLowerCase(Locale.ENGLISH));
    }

}
