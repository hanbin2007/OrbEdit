package com.orbedit.structure;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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

    /**
     * Lists every saved blueprint by scanning the directory for *.schematic files, reading each
     * one's .obp.nbt sidecar for dimensions. Sorted by filename. The returned meta's name is the
     * filename stem (the canonical, already-safe name used for paste); dims default to 0 when a
     * sidecar is missing or unreadable.
     */
    public List<BlueprintMeta> list() {
        List<BlueprintMeta> out = new ArrayList<BlueprintMeta>();
        File[] files = dir.listFiles();
        if (files == null) {
            return out;
        }
        Arrays.sort(files);
        for (int i = 0; i < files.length; i++) {
            String fileName = files[i].getName();
            if (!fileName.endsWith(".schematic")) {
                continue;
            }
            String base = fileName.substring(0, fileName.length() - ".schematic".length());
            File sidecar = sidecarFile(base);
            int w = 0;
            int h = 0;
            int l = 0;
            if (sidecar.isFile()) {
                try {
                    BlueprintMeta read = BlueprintSidecar.read(sidecar);
                    w = read.width;
                    h = read.height;
                    l = read.length;
                } catch (IOException e) {
                    // corrupt/unreadable sidecar -> leave dims at 0
                }
            }
            out.add(new BlueprintMeta(base, w, h, l, "", 0L));
        }
        return out;
    }

    /**
     * Deletes a blueprint's .schematic and its .obp.nbt sidecar.
     * @param safeName the already-sanitized name (callers from user input should call safeName() first).
     * @return true if the .schematic existed and was removed.
     */
    public boolean delete(String safeName) {
        File schematic = schematicFile(safeName);
        File sidecar = sidecarFile(safeName);
        boolean existed = schematic.isFile();
        if (existed) {
            schematic.delete();
        }
        if (sidecar.isFile()) {
            sidecar.delete();
        }
        return existed;
    }
}
