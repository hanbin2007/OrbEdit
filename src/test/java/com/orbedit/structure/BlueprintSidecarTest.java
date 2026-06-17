package com.orbedit.structure;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;
import java.io.File;
import static org.junit.Assert.assertEquals;

public class BlueprintSidecarTest {
    @Test
    public void nbtRoundTrip_preservesFields() {
        BlueprintMeta meta = new BlueprintMeta("castle", 24, 31, 18, "zhb", 1700000000000L);
        NBTTagCompound tag = BlueprintSidecar.toNbt(meta);
        BlueprintMeta back = BlueprintSidecar.fromNbt(tag);
        assertEquals("castle", back.name);
        assertEquals(24, back.width);
        assertEquals(31, back.height);
        assertEquals(18, back.length);
        assertEquals("zhb", back.author);
        assertEquals(1700000000000L, back.createdAt);
    }

    @Test
    public void fileRoundTrip_writesAndReads() throws Exception {
        File f = new File(System.getProperty("java.io.tmpdir"),
            "orbedit-sidecar-" + System.nanoTime() + ".obp.nbt");
        BlueprintMeta meta = new BlueprintMeta("tower", 5, 9, 5, "zhb", 42L);
        BlueprintSidecar.write(meta, f);
        BlueprintMeta back = BlueprintSidecar.read(f);
        assertEquals("tower", back.name);
        assertEquals(9, back.height);
        assertEquals(42L, back.createdAt);
        f.delete();
    }
}
