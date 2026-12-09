package com.gtnewhorizons.postea.utility;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.S21PacketChunkData;
import net.minecraft.server.management.PlayerManager;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.gtnewhorizons.postea.mixins.interfaces.IChunkMixin;

import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

/// Relights what transformers changed, once the changed chunk and its neighbours are loaded.
///
/// Chunk transforms run before the chunk is in the world, often on a chunk I/O thread, where light updates cannot run.
/// Each chunk keeps a [RelightQueue] until the server thread relights it, and a queue still pending when the chunk
/// saves is retried on its next load. Players already sent a relit chunk or one of its neighbours are sent it again,
/// since clients do not recompute light for unchanged blocks.
///
/// Every method runs on the server thread.
public final class PendingRelights {

    private static final int[][] COLUMN_AND_NEIGHBOURS = { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 }, { 0, 0 } };

    private static final Map<World, Set<Chunk>> PENDING = new HashMap<>();

    private PendingRelights() {}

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

    /// Relights the pending positions and columns of `world` whose surroundings are loaded.
    public static void tick(World world) {
        Set<Chunk> chunks = PENDING.get(world);
        if (chunks == null) return;
        LongSet relit = new LongOpenHashSet();
        for (Iterator<Chunk> iterator = chunks.iterator(); iterator.hasNext();) {
            if (relight(world, iterator.next(), relit)) iterator.remove();
        }
        if (chunks.isEmpty()) PENDING.remove(world);
        if (!relit.isEmpty()) resend((WorldServer) world, relit);
    }

    /// Relights what it can of `chunk`'s queue and returns whether none of it remains. A chunk missing any of its eight
    /// neighbours is skipped whole. Adds the chunk and its neighbours to `relit` if anything was relit.
    private static boolean relight(World world, Chunk chunk, LongSet relit) {
        int baseX = chunk.xPosition << 4;
        int baseZ = chunk.zPosition << 4;
        if (!world.checkChunksExist(baseX - 1, 0, baseZ - 1, baseX + 16, 255, baseZ + 16)) return false;
        IChunkMixin mixin = (IChunkMixin) chunk;
        RelightQueue queue = mixin.Postea$getPendingRelights();
        int before = queue.blocks.size() + queue.columns.size();
        for (IntIterator iterator = queue.columns.iterator(); iterator.hasNext();) {
            int column = iterator.nextInt();
            if (!world.doChunksNearChunkExist(baseX | column & 15, 0, baseZ | column >> 4 & 15, 18)) continue;
            relightColumn(world, chunk, column);
            iterator.remove();
        }
        for (IntIterator iterator = queue.blocks.iterator(); iterator.hasNext();) {
            int packed = iterator.nextInt();
            // func_147451_t returns false only when a chunk within 17 blocks of the position is not loaded.
            if (world.func_147451_t(baseX | packed & 15, packed >>> 8, baseZ | packed >> 4 & 15)) iterator.remove();
        }
        if (queue.blocks.size() + queue.columns.size() == before) return false;
        chunk.setChunkModified();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                relit.add(ChunkCoordIntPair.chunkXZ2Int(chunk.xPosition + x, chunk.zPosition + z));
            }
        }
        if (!queue.isEmpty()) return false;
        mixin.Postea$setPendingRelights(null);
        return true;
    }

    /// Resets the sky light of a column whose height changed, then rechecks it and its four neighbours over the
    /// changed range, as `Chunk.relightBlock` does when a block moves the height map.
    private static void relightColumn(World world, Chunk chunk, int column) {
        int x = column & 15;
        int z = column >> 4 & 15;
        int bottom = column >> 8 & 511;
        int top = column >>> 17;
        int height = chunk.heightMap[z << 4 | x];
        for (int y = bottom; y < top; y++) setSkyLight(chunk, x, y, z, y >= height ? 15 : 0);
        int light = 15;
        for (int y = height - 1; y >= 0 && light > 0; y--) {
            light = Math.max(0, light - Math.max(1, chunk.func_150808_b(x, y, z)));
            setSkyLight(chunk, x, y, z, light);
        }
        int worldX = chunk.xPosition << 4 | x;
        int worldZ = chunk.zPosition << 4 | z;
        for (int[] offset : COLUMN_AND_NEIGHBOURS) {
            for (int y = bottom; y < top; y++) {
                world.updateLightByType(EnumSkyBlock.Sky, worldX + offset[0], y, worldZ + offset[1]);
            }
        }
    }

    private static void setSkyLight(Chunk chunk, int x, int y, int z, int light) {
        ExtendedBlockStorage section = chunk.getBlockStorageArray()[y >> 4];
        if (section != null) section.setExtSkylightValue(x, y & 15, z, light);
    }

    /// Sends the chunks in `keys` again to the players already sent them.
    private static void resend(WorldServer world, LongSet keys) {
        PlayerManager watchers = world.getPlayerManager();
        for (LongIterator iterator = keys.iterator(); iterator.hasNext();) {
            long key = iterator.nextLong();
            int chunkX = (int) key;
            int chunkZ = (int) (key >> 32);
            if (!world.getChunkProvider()
                .chunkExists(chunkX, chunkZ)) continue;
            S21PacketChunkData packet = null;
            for (Object entity : world.playerEntities) {
                EntityPlayerMP player = (EntityPlayerMP) entity;
                if (!watchers.isPlayerWatchingChunk(player, chunkX, chunkZ)) continue;
                if (packet == null)
                    packet = new S21PacketChunkData(world.getChunkFromChunkCoords(chunkX, chunkZ), false, 0xFFFF);
                player.playerNetServerHandler.sendPacket(packet);
            }
        }
    }
}
