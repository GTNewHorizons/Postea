package com.gtnewhorizons.postea.utility;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import com.gtnewhorizons.postea.mixins.interfaces.IChunkMixin;

import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;

/// Relights blocks whose light opacity or emission a versioned transformer changed.
///
/// Chunk transforms run before the chunk is in the world, often on a chunk I/O thread, where light updates cannot run.
/// Each chunk keeps its changed positions until the server thread relights them, which needs every chunk within 17
/// blocks of a position loaded. Positions still pending when the chunk saves are written under [#NBT_KEY] and retried
/// on its next load.
///
/// Every method except [#pack], [#changesLight], [#read], and [#write] runs on the server thread.
public final class PendingRelights {

    static final String NBT_KEY = "POSTEA_RELIGHT";

    private static final Map<World, Set<Chunk>> PENDING = new HashMap<>();

    private PendingRelights() {}

    /// A chunk-local position packed as `y << 8 | z << 4 | x`.
    public static int pack(int x, int y, int z) {
        return y << 8 | z << 4 | x;
    }

    /// Whether replacing block `from` with block `to` can change the light around it. An id without a registered
    /// block always can.
    public static boolean changesLight(int from, int to) {
        Block previous = Block.getBlockById(from);
        Block next = Block.getBlockById(to);
        if (Block.getIdFromBlock(previous) != from || Block.getIdFromBlock(next) != to) return true;
        return previous.getLightOpacity() != next.getLightOpacity() || previous.getLightValue() != next.getLightValue();
    }

    /// The positions saved under [#NBT_KEY] in a chunk's `Level` tag, or null if there are none.
    static IntSet read(NBTTagCompound level) {
        int[] saved = level.getIntArray(NBT_KEY);
        return saved.length == 0 ? null : new IntOpenHashSet(saved);
    }

    /// Writes `pending` under [#NBT_KEY], or removes the key when `pending` is null or empty.
    static void write(NBTTagCompound level, IntSet pending) {
        if (pending == null || pending.isEmpty()) level.removeTag(NBT_KEY);
        else level.setIntArray(NBT_KEY, pending.toIntArray());
    }

    public static void onChunkLoaded(Chunk chunk) {
        if (chunk.worldObj.isRemote || ((IChunkMixin) chunk).Postea$getPendingRelights() == null) return;
        PENDING.computeIfAbsent(chunk.worldObj, world -> new LinkedHashSet<>())
            .add(chunk);
    }

    public static void onChunkUnloaded(Chunk chunk) {
        if (chunk.worldObj.isRemote) return;
        Set<Chunk> chunks = PENDING.get(chunk.worldObj);
        if (chunks != null) chunks.remove(chunk);
    }

    public static void onWorldUnloaded(World world) {
        if (!world.isRemote) PENDING.remove(world);
    }

    public static void clear() {
        PENDING.clear();
    }

    /// Relights the pending positions of `world` whose surroundings are loaded.
    public static void tick(World world) {
        Set<Chunk> chunks = PENDING.get(world);
        if (chunks == null) return;
        for (Iterator<Chunk> iterator = chunks.iterator(); iterator.hasNext();) {
            if (relight(world, iterator.next())) iterator.remove();
        }
        if (chunks.isEmpty()) PENDING.remove(world);
    }

    /// Relights what it can of `chunk`'s pending positions and returns whether none remain. A position relights only
    /// once every chunk within 17 blocks of it is loaded. A chunk missing any of its eight neighbours is skipped whole.
    private static boolean relight(World world, Chunk chunk) {
        int baseX = chunk.xPosition << 4;
        int baseZ = chunk.zPosition << 4;
        if (!world.checkChunksExist(baseX - 1, 0, baseZ - 1, baseX + 16, 255, baseZ + 16)) return false;
        IChunkMixin mixin = (IChunkMixin) chunk;
        IntSet pending = mixin.Postea$getPendingRelights();
        for (IntIterator iterator = pending.iterator(); iterator.hasNext();) {
            int packed = iterator.nextInt();
            // func_147451_t returns false only when a chunk within 17 blocks of the position is not loaded.
            if (world.func_147451_t(baseX | packed & 15, packed >>> 8, baseZ | packed >> 4 & 15)) iterator.remove();
        }
        if (!pending.isEmpty()) return false;
        mixin.Postea$setPendingRelights(null);
        chunk.setChunkModified();
        return true;
    }
}
