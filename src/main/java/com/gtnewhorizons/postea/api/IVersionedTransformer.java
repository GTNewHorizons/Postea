package com.gtnewhorizons.postea.api;

import javax.annotation.Nonnull;

/// Upgrades saved chunks, players and custom world storage written under another version of a mod's content.
///
/// Postea stamps everything it saves with [#currentVersion()] under [#key()]. On read, the transformer runs for every
/// stored stamp that differs from [#currentVersion()], older or newer. The transformer decides what a newer version
/// means and throws if it cannot handle it. Data saved before the transformer existed reads as [#UNSTAMPED].
///
/// Register with [VersionedReplacementManager#register(IVersionedTransformer)] by postInit. Transformers run in
/// registration order, before every other Postea pass. One whose output depends on another mod's versioned data
/// must register after that mod.
///
/// Transformers may run off the server thread, several at once for different data: chunks on chunk I/O threads, players
/// on the network thread handling their login, and custom data on whichever thread the owning mod reads it. A
/// transformer must touch no world state beyond the context, and its own state must be safe to read concurrently. Each
/// call has the context's data to itself, and runs after the world's saved id map has been applied.
///
/// Custom world storage offered through [CustomDataReplacementManager] is stamped the same way and reaches
/// [#transformCustomData].
///
/// A transformer that rewrites item stacks extends [VersionedStackTransformer], which covers every `transform`
/// function.
public interface IVersionedTransformer {

    /// Default value when a transformer has not yet stamped a given data store.
    int UNSTAMPED = -1;

    /// The stamp key, unique across all registered transformers, e.g. `"examplemod:idList"`. Must return the same
    /// value for the transformer's lifetime.
    @Nonnull
    String key();

    /// The version the transformer's output is written under. Must return the same value while a world is loaded. A
    /// value that differs between worlds may only change in an `FMLServerAboutToStartEvent` handler.
    int currentVersion();

    /// Brings a chunk stamped at [ChunkTransformContext#storedVersion()] to [#currentVersion()].
    void transformChunk(@Nonnull ChunkTransformContext ctx);

    /// Brings a player's saved data stamped at [PlayerDataTransformContext#storedVersion()] to [#currentVersion()].
    void transformPlayer(@Nonnull PlayerDataTransformContext ctx);

    /// Brings custom world storage stamped at [CustomDataTransformContext#storedVersion()] to [#currentVersion()].
    /// Stacks in such storage may carry a string `id` instead of a numeric one.
    void transformCustomData(@Nonnull CustomDataTransformContext ctx);
}
