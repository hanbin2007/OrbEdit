package com.orbedit.structure;

/** Metadata for a saved blueprint (stored in the .obp.nbt sidecar). Pure value object. */
public class BlueprintMeta {
    public final String name;
    public final int width;
    public final int height;
    public final int length;
    public final String author;
    public final long createdAt;

    public BlueprintMeta(String name, int width, int height, int length, String author, long createdAt) {
        this.name = name;
        this.width = width;
        this.height = height;
        this.length = length;
        this.author = author;
        this.createdAt = createdAt;
    }
}
