package com.gtnewhorizons.postea.api;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.annotation.Nonnull;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.LoaderState;

/// Registry of [IVersionedTransformer]s. See that interface for the execution contract.
public abstract class VersionedReplacementManager {

    private static final List<IVersionedTransformer> TRANSFORMERS = new CopyOnWriteArrayList<>();

    /// Registers a transformer. Throws [IllegalArgumentException] when its key is empty or already registered.
    public static void register(@Nonnull IVersionedTransformer transformer) {
        String key = Objects.requireNonNull(transformer.key(), "key must not be null");
        if (key.isEmpty()) throw new IllegalArgumentException("Versioned transformer key must not be empty");
        if (Loader.instance()
            .hasReachedState(LoaderState.AVAILABLE)) {
            throw new IllegalStateException("Versioned transformers must be registered by postInit at the latest.");
        }
        for (IVersionedTransformer existing : TRANSFORMERS) {
            if (key.equals(existing.key())) {
                throw new IllegalArgumentException("A versioned transformer is already registered for " + key);
            }
        }
        TRANSFORMERS.add(transformer);
    }

    /// The registered transformers in registration order, as an unmodifiable view.
    public static @Nonnull List<IVersionedTransformer> transformers() {
        return Collections.unmodifiableList(TRANSFORMERS);
    }
}
