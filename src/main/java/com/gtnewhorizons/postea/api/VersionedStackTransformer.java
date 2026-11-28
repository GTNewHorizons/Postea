package com.gtnewhorizons.postea.api;

import java.util.function.Consumer;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.nbt.NBTTagCompound;

/// A versioned transformer that rewrites every saved item stack, in chunks, player data and custom world storage alike.
/// A subclass that also rewrites blocks overrides [#transformChunk] and calls `super`.
///
/// Each `transform` function calls [#stackTransform] just once, to obtain the transform consumer before iterating
/// over all item stacks.
public abstract class VersionedStackTransformer implements IVersionedTransformer {

    /// The rewrite applied to each stack tag in data stamped at `storedVersion`, or null when that data needs none. In
    /// custom world storage the rewrite also receives stacks whose `id` is a string name. A rewrite that matches only
    /// numeric ids leaves those stacks unchanged.
    protected abstract @Nullable Consumer<NBTTagCompound> stackTransform(int storedVersion);

    @Override
    public void transformChunk(@Nonnull ChunkTransformContext ctx) {
        Consumer<NBTTagCompound> transform = stackTransform(ctx.storedVersion());
        if (transform != null) ctx.forEachItemStackTag(transform);
    }

    @Override
    public void transformPlayer(@Nonnull PlayerDataTransformContext ctx) {
        Consumer<NBTTagCompound> transform = stackTransform(ctx.storedVersion());
        if (transform != null) ctx.forEachItemStackTag(transform);
    }

    @Override
    public void transformCustomData(@Nonnull CustomDataTransformContext ctx) {
        Consumer<NBTTagCompound> transform = stackTransform(ctx.storedVersion());
        if (transform != null) ctx.forEachItemStackTag(transform);
    }
}
