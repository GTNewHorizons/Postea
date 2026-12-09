package com.gtnewhorizons.postea.utility;

import static com.gtnewhorizons.postea.utility.TransformerRegistry.getBlockReplacement;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import com.gtnewhorizons.postea.api.ChunkTransformContext;
import com.gtnewhorizons.postea.api.IVersionedTransformer;
import com.gtnewhorizons.postea.api.TriFunction;
import com.gtnewhorizons.postea.api.VersionedReplacementManager;
import com.gtnewhorizons.postea.compat.Compat;
import com.gtnewhorizons.postea.compat.SubChunkAccess;
import com.gtnewhorizons.postea.mixins.interfaces.IChunkMixin;
import com.gtnewhorizons.postea.mixins.interfaces.IMixinNBTTagList;

public class ChunkFixerUtility {

    // This will not change between runs, unless a mod is updated or added.
    public static final int POSTEA_UPDATE_CODE = PosteaUtilities.getModListHash();

    public static boolean hasChunkBeenUpdated(long chunkHash) {
        // We are in a dev env.
        if (POSTEA_UPDATE_CODE == -1) return false;
        return chunkHash == POSTEA_UPDATE_CODE;
    }

    private static final int AIR_ID = 0;

    public static void onChunkRead(Chunk chunk, World world, NBTTagCompound tag) {
        IChunkMixin chunkMixin = (IChunkMixin) chunk;
        RelightQueue relights = RelightQueue.read(tag);
        boolean blockIdsChanged = runVersionedTransformers(chunk, world, tag, relights);
        chunkMixin.Postea$setPosteaCode(tag.hasKey("POSTEA", 4) ? tag.getLong("POSTEA") : -1);
        // This checks if the chunk has been run with the current POSTEA_UPDATE_CODE and skips it if so.
        if (!hasChunkBeenUpdated(chunkMixin.Postea$getPosteaCode())) {
            blockIdsChanged |= runLegacyTransformers(chunk, world, tag, relights);
            chunkMixin.Postea$setPosteaCode(ChunkFixerUtility.POSTEA_UPDATE_CODE);
        }
        if (blockIdsChanged) {
            // SubChunkAccess writes bypass the block counts that ExtendedBlockStorage's setters maintain and that
            // decide whether a section is saved.
            for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
                if (section != null) section.removeInvalidBlocks();
            }
            HeightMaps.regenerate(chunk, relights);
            if (world.provider.hasNoSky) relights.columns.clear();
            chunk.isLightPopulated = false;
        }
        chunkMixin.Postea$setPendingRelights(relights.isEmpty() ? null : relights);
    }

    private static boolean runLegacyTransformers(Chunk chunk, World world, NBTTagCompound tag, RelightQueue relights) {
        List<ConversionInfo> conversionInfoList = adjustTileEntities(tag.getTagList("TileEntities", 10), world, chunk);
        boolean blockIdsChanged = false;

        for (ExtendedBlockStorage ebs : chunk.getBlockStorageArray()) {
            if (ebs == null) continue;
            int sectionY = ebs.getYLocation();
            SubChunkAccess access = Compat.getSubChunkAccess(ebs);

            List<ConversionInfo> filteredList = conversionInfoList.stream()
                .filter(info -> info.y >= sectionY && info.y < (sectionY + 16))
                .collect(Collectors.toList());

            for (ConversionInfo info : filteredList) {
                int localX = info.x & 15;
                int localY = info.y & 15;
                int localZ = info.z & 15;
                int previous = access.getBlockId(localX, localY, localZ);
                ebs.func_150818_a(localX, localY, localZ, info.blockInfo.block);
                ebs.setExtBlockMetadata(localX, localY, localZ, info.blockInfo.metadata);
                int next = Block.getIdFromBlock(info.blockInfo.block);
                blockIdsChanged |= relights.replaced(localX, info.y, localZ, previous, next);
            }

            blockIdsChanged |= transformNormalBlocksInSubChunk(chunk, ebs, world, relights);
        }
        return blockIdsChanged;
    }

    private static boolean runVersionedTransformers(Chunk chunk, World world, NBTTagCompound tag,
        RelightQueue relights) {
        IChunkMixin chunkMixin = (IChunkMixin) chunk;
        NBTTagCompound stamps = VersionStamps.read(tag);
        chunkMixin.Postea$setVersionStamps(stamps == null ? null : (NBTTagCompound) stamps.copy());
        boolean blockIdsChanged = false;
        for (IVersionedTransformer transformer : VersionedReplacementManager.transformers()) {
            int current = transformer.currentVersion();
            int stored = VersionStamps.stored(stamps, transformer.key());
            if (stored == current) continue;
            ChunkTransformContext ctx = new ChunkTransformContext(chunk, world, tag, stored);
            VersionedTransformerLog.announce(transformer, stored, current);
            try {
                transformer.transformChunk(ctx);
            } catch (Throwable t) {
                throw VersionedPass.failure(
                    t,
                    transformer,
                    stored,
                    current,
                    "Chunk",
                    chunk.xPosition + "," + chunk.zPosition + " in dimension " + world.provider.dimensionId);
            }
            chunkMixin.Postea$setVersionedDirty(true);
            blockIdsChanged |= ctx.blockIdsChanged();
            relights.blocks.addAll(ctx.lightChanges());
        }
        return blockIdsChanged;
    }

    public static void onChunkLoaded(Chunk chunk) {
        if (chunk instanceof IChunkMixin iChunkMixin) {
            boolean stale = !hasChunkBeenUpdated(iChunkMixin.Postea$getPosteaCode());
            if (stale) iChunkMixin.Postea$setPosteaCode(ChunkFixerUtility.POSTEA_UPDATE_CODE);
            if (stale || iChunkMixin.Postea$isVersionedDirty()) chunk.setChunkModified();
        }
    }

    public static void onChunkWrite(Chunk chunk, NBTTagCompound tag) {
        if (chunk instanceof IChunkMixin iChunkMixin) {
            tag.setLong("POSTEA", iChunkMixin.Postea$getPosteaCode());
            VersionStamps.write(tag, iChunkMixin.Postea$getVersionStamps(), VersionedReplacementManager.transformers());
            RelightQueue.write(tag, iChunkMixin.Postea$getPendingRelights());
            iChunkMixin.Postea$setVersionedDirty(false);
        }
    }

    /// Replaces the blocks of one section through the registered block transformers, queueing relights in `relights`.
    /// Returns whether any block id changed.
    public static boolean transformNormalBlocksInSubChunk(Chunk chunk, ExtendedBlockStorage ebs, World world,
        RelightQueue relights) {

        int chunkXPos = chunk.xPosition * 16;
        int chunkZPos = chunk.zPosition * 16;

        int sectionY = ebs.getYLocation();

        SubChunkAccess access = Compat.getSubChunkAccess(ebs);
        boolean blockIdsChanged = false;

        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int blockId = access.getBlockId(x, y, z);
                    int metadata = access.getMeta(x, y, z);

                    // Skip air.
                    if (blockId == AIR_ID) continue;

                    BlockConversionInfo output = getBlockReplacement(
                        blockId,
                        metadata,
                        world,
                        x + chunkXPos + 1,
                        y + sectionY,
                        z + chunkZPos + 1);

                    if (output != null) {
                        access.setBlockId(x, y, z, output.blockID);
                        access.setMeta(x, y, z, output.metadata);
                        blockIdsChanged |= relights.replaced(x, y + sectionY, z, blockId, output.blockID);
                    }
                }
            }
        }
        return blockIdsChanged;
    }

    private static List<ConversionInfo> adjustTileEntities(NBTTagList tileEntities, World world, Chunk chunk) {
        List<ConversionInfo> conversionInfo = new ArrayList<>();

        for (int i = 0; i < tileEntities.tagCount(); i++) {
            NBTTagCompound tileEntity = tileEntities.getCompoundTagAt(i);
            String tileEntityId = tileEntity.getString("id");

            // Check if we have a transformer registered for this tile entity ID
            for (TriFunction<NBTTagCompound, World, Chunk, BlockInfo> transformationFunction : TransformerRegistry
                .getTileEntityToNormalBlockTransformerFunction(tileEntityId)) {

                int x = tileEntity.getInteger("x");
                int y = tileEntity.getInteger("y");
                int z = tileEntity.getInteger("z");

                BlockInfo blockInfo = transformationFunction.apply(tileEntity, world, chunk);
                if (blockInfo == null) continue;

                NBTTagCompound newTag;
                if (blockInfo.tileTransformer != null
                    && (newTag = blockInfo.tileTransformer.apply(tileEntity)) != null) {
                    ((IMixinNBTTagList) tileEntities).Postea$replaceCompoundTagAt(i, newTag);
                } else {
                    tileEntities.removeTag(i--);
                }

                conversionInfo.add(new ConversionInfo(x, y, z, blockInfo));
            }
        }

        return conversionInfo;
    }

    private static class ConversionInfo {

        public final int x;
        public final int y;
        public final int z;
        public final BlockInfo blockInfo;

        public ConversionInfo(int x, int y, int z, BlockInfo blockInfo) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.blockInfo = blockInfo;
        }
    }
}
