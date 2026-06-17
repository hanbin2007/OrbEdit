package com.orbedit.structure;

import org.junit.Test;
import java.io.File;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BlueprintRegistryTest {
    private File tempDir() {
        File d = new File(System.getProperty("java.io.tmpdir"),
            "orbedit-bp-test-" + System.nanoTime());
        return d;
    }

    @Test
    public void constructor_createsDir() {
        File d = tempDir();
        new BlueprintRegistry(d);
        assertTrue(d.isDirectory());
        d.delete();
    }

    @Test
    public void safeName_sanitizesToFilenameChars() {
        BlueprintRegistry r = new BlueprintRegistry(tempDir());
        assertEquals("my_castle", r.safeName("my castle"));
        assertEquals("a_b", r.safeName("a/b"));
        assertEquals("Tower-1_2", r.safeName("Tower-1.2"));
        assertEquals("blueprint", r.safeName(""));
        assertEquals("blueprint", r.safeName(null));
    }

    @Test
    public void filePaths_useSchematicAndSidecarExtensions() {
        File d = tempDir();
        BlueprintRegistry r = new BlueprintRegistry(d);
        assertEquals(new File(d, "castle.schematic"), r.schematicFile("castle"));
        assertEquals(new File(d, "castle.obp.nbt"), r.sidecarFile("castle"));
    }

    @Test
    public void exists_reflectsSchematicFile() throws Exception {
        File d = tempDir();
        BlueprintRegistry r = new BlueprintRegistry(d);
        assertFalse(r.exists("castle"));
        new File(d, "castle.schematic").createNewFile();
        assertTrue(r.exists("castle"));
    }
}
