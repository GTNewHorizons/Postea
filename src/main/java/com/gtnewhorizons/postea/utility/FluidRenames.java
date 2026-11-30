package com.gtnewhorizons.postea.utility;

import java.util.Map;

import javax.annotation.Nonnull;

public final class FluidRenames {

    private FluidRenames() {}

    /**
     * Adds a rename. Chains are flattened.
     *
     * @throws IllegalArgumentException when a fluid is renamed to itself or to a second fluid, or loops.
     */
    public static void add(@Nonnull Map<String, String> renames, @Nonnull String originalName,
        @Nonnull String fluidName) {
        if (originalName.equals(fluidName)) {
            throw new IllegalArgumentException("Fluid " + originalName + " cannot be renamed to itself");
        }
        String target = renames.getOrDefault(fluidName, fluidName);
        String existing = renames.get(originalName);
        if (existing != null) {
            if (existing.equals(target)) return;
            throw new IllegalArgumentException("Fluid " + originalName + " is already renamed to " + existing);
        }
        if (originalName.equals(target)) {
            throw new IllegalArgumentException(
                "Renaming fluid " + originalName + " to " + fluidName + " would loop back to " + originalName);
        }
        renames.replaceAll((name, renamed) -> renamed.equals(originalName) ? target : renamed);
        renames.put(originalName, target);
    }
}
