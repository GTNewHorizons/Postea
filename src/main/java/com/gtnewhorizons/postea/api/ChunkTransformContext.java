package com.gtnewhorizons.postea.api;

import java.util.function.Consumer;

import javax.annotation.Nonnull;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.gtnewhorizons.postea.compat.Compat;
import com.gtnewhorizons.postea.compat.SubChunkAccess;
import com.gtnewhorizons.postea.utility.NbtItemStacks;
import com.gtnewhorizons.postea.utility.NbtLists;
import com.gtnewhorizons.postea.utility.PendingRelights;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;

/// A chunk's block storage and raw `Level` tag, as handed to [IVersionedTransformer#transformChunk].
///
/// The tag is as read from disk, before tile entities and entities are parsed. Coordinates are chunk-local (`0..15`,
/// `y 0..255`), and block ids and metadata are the world's numeric values at full EndlessIDs width. The world is not
/// loaded, so block access through [#world()] is not possible. When a transformer changes a block id, Postea
/// recomputes the height map after all transformers ran. A changed block with a different light opacity or emission
/// is relit once the chunk and its neighbours are loaded. Light values come from the block alone, not its metadata or
/// tile entity.
public final class ChunkTransformContext {

    private final Chunk chunk;
    private final World world;
    private final NBTTagCompound levelTag;
    private final int storedVersion;
    private final SubChunkAccess[] sections = new SubChunkAccess[16];
    private boolean blockIdsChanged;
    private final IntSet lightChanges = new IntOpenHashSet();

    public ChunkTransformContext(@Nonnull Chunk chunk, @Nonnull World world, @Nonnull NBTTagCompound levelTag,
        int storedVersion) {
        this.chunk = chunk;
        this.world = world;
        this.levelTag = levelTag;
        this.storedVersion = storedVersion;
    }

    public @Nonnull Chunk chunk() {
        return chunk;
    }

    public @Nonnull World world() {
        return world;
    }

    public int chunkX() {
        return chunk.xPosition;
    }

    public int chunkZ() {
        return chunk.zPosition;
    }

    /// The chunk's `Level` tag. Changes to its `TileEntities` and `Entities` lists are loaded by the game.
    public @Nonnull NBTTagCompound levelTag() {
        return levelTag;
    }

    public @Nonnull NBTTagList tileEntityTags() {
        return NbtLists.compoundList(levelTag, "TileEntities");
    }

    public @Nonnull NBTTagList entityTags() {
        return NbtLists.compoundList(levelTag, "Entities");
    }

    /// The version stamped under the transformer's key when the chunk was saved, or [IVersionedTransformer#UNSTAMPED].
    public int storedVersion() {
        return storedVersion;
    }

    /// The block id at a chunk-local position, or 0 for a missing section.
    public int getBlockId(int x, int y, int z) {
        SubChunkAccess access = section(y >> 4, false);
        return access == null ? 0 : access.getBlockId(x, y & 15, z);
    }

    public int getMetadata(int x, int y, int z) {
        SubChunkAccess access = section(y >> 4, false);
        return access == null ? 0 : access.getMeta(x, y & 15, z);
    }

    /// Sets the block at a chunk-local position, creating the section when a non-air block goes into a missing one.
    public void setBlock(int x, int y, int z, int blockId, int metadata) {
        SubChunkAccess access = section(y >> 4, blockId != 0);
        if (access == null) return;
        int previous = access.getBlockId(x, y & 15, z);
        if (previous != blockId) {
            blockIdsChanged = true;
            if (PendingRelights.changesLight(previous, blockId)) lightChanges.add(PendingRelights.pack(x, y, z));
        }
        access.setBlockId(x, y & 15, z, blockId);
        access.setMeta(x, y & 15, z, metadata);
    }

    /// Visits every non-air block of every present section.
    public void forEachBlock(@Nonnull BlockVisitor visitor) {
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        for (int index = 0; index < storage.length; index++) {
            if (storage[index] == null) continue;
            SubChunkAccess access = section(index, false);
            int base = index << 4;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        int id = access.getBlockId(x, y, z);
                        if (id != 0) visitor.visit(x, base + y, z, id, access.getMeta(x, y, z));
                    }
                }
            }
        }
    }

    /// Visits every serialized item stack held by the chunk's tile entities and entities. See
    /// [NbtItemStacks#forEach].
    public void forEachItemStackTag(@Nonnull Consumer<NBTTagCompound> visitor) {
        NbtItemStacks.forEach(tileEntityTags(), visitor);
        NbtItemStacks.forEach(entityTags(), visitor);
    }

    /// Whether a block id, not only metadata, was rewritten.
    public boolean blockIdsChanged() {
        return blockIdsChanged;
    }

    /// The positions of changed blocks whose light opacity or emission differs, packed by [PendingRelights#pack].
    public @Nonnull IntSet lightChanges() {
        return lightChanges;
    }

    private SubChunkAccess section(int index, boolean create) {
        if (index < 0 || index >= sections.length) return null;
        if (sections[index] == null) {
            ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
            if (storage[index] == null) {
                if (!create) return null;
                storage[index] = new ExtendedBlockStorage(index << 4, !world.provider.hasNoSky);
            }
            sections[index] = Compat.getSubChunkAccess(storage[index]);
        }
        return sections[index];
    }

    @FunctionalInterface
    public interface BlockVisitor {

        void visit(int x, int y, int z, int blockId, int metadata);
    }
}
