package com.gtnewhorizons.postea.mixins.interfaces;

import net.minecraft.nbt.NBTTagCompound;

import com.gtnewhorizons.postea.utility.RelightQueue;

public interface IChunkMixin {

    long Postea$getPosteaCode();

    void Postea$setPosteaCode(long posteaID);

    NBTTagCompound Postea$getVersionStamps();

    void Postea$setVersionStamps(NBTTagCompound stamps);

    boolean Postea$isVersionedDirty();

    void Postea$setVersionedDirty(boolean dirty);

    RelightQueue Postea$getPendingRelights();

    void Postea$setPendingRelights(RelightQueue relights);
}
