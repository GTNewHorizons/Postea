package com.gtnewhorizons.postea.utility;

import net.minecraft.world.chunk.Chunk;

/// Rebuilds a chunk's height map from the chunk's own storage. `Chunk.generateHeightMap` is client-only and
/// `generateSkylightMap` reaches into the world.
///
/// Block opacity comes from the no-arg `Block.getLightOpacity`. The position-aware overload can read the world, which
/// loads the chunk being transformed again.
///
/// Columns whose height changes are queued in a [RelightQueue] for a sky light recheck.
final class HeightMaps {

    private HeightMaps() {}

    static void regenerate(Chunk chunk, RelightQueue relights) {
        int top = chunk.getTopFilledSegment() + 16;
        chunk.heightMapMinimum = Integer.MAX_VALUE;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                chunk.precipitationHeightMap[x + (z << 4)] = -999;
                int y = top;
                while (y > 0 && chunk.getBlock(x, y - 1, z)
                    .getLightOpacity() == 0) {
                    y--;
                }
                int previous = chunk.heightMap[z << 4 | x];
                if (previous != y)
                    relights.columns.add(RelightQueue.packColumn(x, z, Math.min(previous, y), Math.max(previous, y)));
                chunk.heightMap[z << 4 | x] = y;
                chunk.heightMapMinimum = Math.min(chunk.heightMapMinimum, y);
            }
        }
    }
}
