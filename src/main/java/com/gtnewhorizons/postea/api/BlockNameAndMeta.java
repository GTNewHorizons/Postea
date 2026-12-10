package com.gtnewhorizons.postea.api;

import javax.annotation.Nonnull;

/// A block's namespaced id and meta value, as returned by [BlockReplacementManager#transformBlock(String, int)].
public final class BlockNameAndMeta {

    /// The namespaced id of the block.
    public final @Nonnull String name;
    /// The meta value of the block.
    public final int metadata;

    public BlockNameAndMeta(@Nonnull String name, int metadata) {
        this.name = name;
        this.metadata = metadata;
    }
}
