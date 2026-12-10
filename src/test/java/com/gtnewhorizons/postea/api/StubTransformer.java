package com.gtnewhorizons.postea.api;

import java.util.function.Consumer;

import javax.annotation.Nonnull;

/// An [IVersionedTransformer] at a version the test sets, running the test's custom data transform.
public final class StubTransformer implements IVersionedTransformer {

    private final String key;
    public int version;
    public Consumer<CustomDataTransformContext> customData = ctx -> {};

    public StubTransformer(String key, int version) {
        this.key = key;
        this.version = version;
    }

    @Override
    public @Nonnull String key() {
        return key;
    }

    @Override
    public int currentVersion() {
        return version;
    }

    @Override
    public void transformChunk(@Nonnull ChunkTransformContext ctx) {}

    @Override
    public void transformPlayer(@Nonnull PlayerDataTransformContext ctx) {}

    @Override
    public void transformCustomData(@Nonnull CustomDataTransformContext ctx) {
        customData.accept(ctx);
    }
}
