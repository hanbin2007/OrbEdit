package com.orbedit.structure;

import org.junit.Test;
import java.io.File;
import java.util.List;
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

    @Test
    public void list_returnsSavedBlueprintsSortedByName() throws Exception {
        File d = tempDir();
        BlueprintRegistry r = new BlueprintRegistry(d);
        new File(d, "castle.schematic").createNewFile();
        BlueprintSidecar.write(new BlueprintMeta("castle", 2, 3, 4, "zhb", 1L), r.sidecarFile("castle"));
        new File(d, "tower.schematic").createNewFile();
        BlueprintSidecar.write(new BlueprintMeta("tower", 5, 6, 7, "zhb", 2L), r.sidecarFile("tower"));
        new File(d, "notes.txt").createNewFile(); // not a .schematic -> ignored

        List<BlueprintMeta> list = r.list();
        assertEquals(2, list.size());
        assertEquals("castle", list.get(0).name);
        assertEquals(3, list.get(0).height);
        assertEquals("tower", list.get(1).name);
        assertEquals(7, list.get(1).length);
    }

    @Test
    public void list_handlesMissingSidecar() throws Exception {
        File d = tempDir();
        BlueprintRegistry r = new BlueprintRegistry(d);
        new File(d, "orphan.schematic").createNewFile(); // no .obp.nbt sidecar
        List<BlueprintMeta> list = r.list();
        assertEquals(1, list.size());
        assertEquals("orphan", list.get(0).name);
        assertEquals(0, list.get(0).width); // unknown dims default to 0
    }

    @Test
    public void list_emptyWhenNoBlueprints() {
        List<BlueprintMeta> list = new BlueprintRegistry(tempDir()).list();
        assertTrue(list.isEmpty());
    }

    @Test
    public void delete_removesSchematicAndSidecar() throws Exception {
        File d = tempDir();
        BlueprintRegistry r = new BlueprintRegistry(d);
        new File(d, "castle.schematic").createNewFile();
        BlueprintSidecar.write(new BlueprintMeta("castle", 1, 1, 1, "", 0L), r.sidecarFile("castle"));
        assertTrue(r.exists("castle"));

        boolean removed = r.delete("castle");

        assertTrue(removed);
        assertFalse(r.exists("castle"));
        assertFalse(r.sidecarFile("castle").exists());
    }

    @Test
    public void delete_missingBlueprintReturnsFalse() {
        BlueprintRegistry r = new BlueprintRegistry(tempDir());
        assertFalse(r.delete("nope"));
    }
}
