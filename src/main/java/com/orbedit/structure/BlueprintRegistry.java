package com.orbedit.structure;

import java.io.File;

/**
 * Resolves blueprint file paths within a directory and sanitizes user-supplied names. Pure file
 * path logic (no Minecraft/WorldEdit types) so it unit-tests headlessly. The live directory comes
 * from Blueprints.DIR (resolved at preInit); tests pass their own temp dir.
 */
public class BlueprintRegistry {
    private final File dir;

    public BlueprintRegistry(File dir) {
        this.dir = dir;
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    /** Sanitize a user-supplied name to safe filename characters (letters, digits, '-', '_'). */
    public String safeName(String name) {
        if (name == null) {
            return "blueprint";
        }
        String s = name.trim().replaceAll("[^A-Za-z0-9_-]", "_");
        return s.isEmpty() ? "blueprint" : s;
    }

    public File schematicFile(String safeName) {
        return new File(dir, safeName + ".schematic");
    }

    public File sidecarFile(String safeName) {
        return new File(dir, safeName + ".obp.nbt");
    }

    public boolean exists(String safeName) {
        return schematicFile(safeName).isFile();
    }
}
