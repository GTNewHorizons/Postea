package com.gtnewhorizons.postea.utility;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import org.junit.jupiter.api.Test;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

class HeightMapsTest {

    /// A chunk with empty sections at `sections`, opaque only at positions set through [#setOpaque], with no block
    /// registry behind it.
    private static final class OpacityChunk extends Chunk {

        private static final Block OPAQUE = new OpacityBlock(255);
        private static final Block CLEAR = new OpacityBlock(0);

        private final Set<Long> opaque = new HashSet<>();

        OpacityChunk(int... sections) {
            super(null, 0, 0);
            for (int section : sections) getBlockStorageArray()[section] = new ExtendedBlockStorage(section << 4, true);
        }

        void setOpaque(int x, int y, int z) {
            opaque.add(position(x, y, z));
        }

        @Override
        public Block getBlock(int x, int y, int z) {
            return opaque.contains(position(x, y, z)) ? OPAQUE : CLEAR;
        }

        private static long position(int x, int y, int z) {
            return ((long) y << 8) | (z << 4) | x;
        }
    }

    private static final class OpacityBlock extends Block {

        OpacityBlock(int opacity) {
            super(Material.rock);
            setLightOpacity(opacity);
        }
    }

    @Test
    void anEmptiedColumnGetsHeightZero() {
        OpacityChunk chunk = new OpacityChunk(0);
        chunk.setOpaque(0, 10, 0);
        chunk.heightMap[5 << 4 | 3] = 64;
        RelightQueue relights = new RelightQueue();

        HeightMaps.regenerate(chunk, relights);

        assertEquals(0, chunk.heightMap[5 << 4 | 3]);
        assertEquals(11, chunk.heightMap[0]);
        assertEquals(0, chunk.heightMapMinimum);
        assertEquals(
            new IntOpenHashSet(
                new int[] { RelightQueue.packColumn(3, 5, 0, 64), RelightQueue.packColumn(0, 0, 0, 11) }),
            relights.columns);
    }

    @Test
    void aBlockAtTheTopOfTheWorldGetsHeight256() {
        OpacityChunk chunk = new OpacityChunk(15);
        chunk.setOpaque(7, 255, 9);

        HeightMaps.regenerate(chunk, new RelightQueue());

        assertEquals(256, chunk.heightMap[9 << 4 | 7]);
    }
}
