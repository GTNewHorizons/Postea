package com.gtnewhorizons.postea.utility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

class RelightQueueTest {

    @Test
    void aSavedQueueReadsBackAndAnEmptyOneRemovesItsKeys() {
        RelightQueue queue = new RelightQueue();
        queue.blocks.add(RelightQueue.pack(15, 255, 15));
        queue.columns.add(RelightQueue.packColumn(15, 15, 0, 256));
        NBTTagCompound level = new NBTTagCompound();

        RelightQueue.write(level, queue);
        RelightQueue read = RelightQueue.read(level);

        assertEquals(queue.blocks, read.blocks);
        assertEquals(queue.columns, read.columns);

        RelightQueue.write(level, new RelightQueue());

        assertTrue(level.hasNoTags());
    }
}
