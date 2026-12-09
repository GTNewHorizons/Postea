package com.gtnewhorizons.postea.utility;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;

/// The relights one chunk owes after transformers replaced its blocks, saved in the chunk's `Level` tag until
/// [PendingRelights] runs them.
///
/// Blocks are chunk-local positions packed by [#pack]. Columns are those whose height map changed, packed by
/// [#packColumn] with the range between the old and new height.
public final class RelightQueue {

    static final String BLOCKS_KEY = "POSTEA_RELIGHT";
    static final String COLUMNS_KEY = "POSTEA_RELIGHT_COLUMNS";

    final IntSet blocks = new IntOpenHashSet();
    final IntSet columns = new IntOpenHashSet();

    /// A chunk-local position packed as `y << 8 | z << 4 | x`.
    public static int pack(int x, int y, int z) {
        return y << 8 | z << 4 | x;
    }

    /// A chunk-local column packed as `top << 17 | bottom << 8 | z << 4 | x`, covering heights `bottom` up to but not
    /// including `top`.
    static int packColumn(int x, int z, int bottom, int top) {
        return top << 17 | bottom << 8 | z << 4 | x;
    }

    /// Whether replacing block `from` with block `to` can change the light around it. An id without a registered
    /// block always can.
    public static boolean changesLight(int from, int to) {
        Block previous = Block.getBlockById(from);
        Block next = Block.getBlockById(to);
        if (Block.getIdFromBlock(previous) != from || Block.getIdFromBlock(next) != to) return true;
        return previous.getLightOpacity() != next.getLightOpacity() || previous.getLightValue() != next.getLightValue();
    }

    /// Queues the position of a replaced block if the replacement can change the light around it, and returns whether
    /// the block id changed.
    boolean replaced(int x, int y, int z, int from, int to) {
        if (from == to) return false;
        if (changesLight(from, to)) blocks.add(pack(x, y, z));
        return true;
    }

    boolean isEmpty() {
        return blocks.isEmpty() && columns.isEmpty();
    }

    /// The queue saved in a chunk's `Level` tag, empty if none was saved.
    static RelightQueue read(NBTTagCompound level) {
        RelightQueue queue = new RelightQueue();
        for (int block : level.getIntArray(BLOCKS_KEY)) queue.blocks.add(block);
        for (int column : level.getIntArray(COLUMNS_KEY)) queue.columns.add(column);
        return queue;
    }

    /// Writes `queue` to a chunk's `Level` tag, or removes its keys when `queue` is null or empty.
    static void write(NBTTagCompound level, RelightQueue queue) {
        write(level, BLOCKS_KEY, queue == null ? null : queue.blocks);
        write(level, COLUMNS_KEY, queue == null ? null : queue.columns);
    }

    private static void write(NBTTagCompound level, String key, IntSet values) {
        if (values == null || values.isEmpty()) level.removeTag(key);
        else level.setIntArray(key, values.toIntArray());
    }
}
