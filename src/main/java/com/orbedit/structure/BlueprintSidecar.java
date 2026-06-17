package com.orbedit.structure;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;

import java.io.File;
import java.io.IOException;

/** Reads/writes a BlueprintMeta to/from an .obp.nbt sidecar file using Minecraft NBT. */
public final class BlueprintSidecar {
    private static final int FORMAT_VERSION = 1;

    private BlueprintSidecar() {}

    public static NBTTagCompound toNbt(BlueprintMeta meta) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("formatVersion", FORMAT_VERSION);
        tag.setString("name", meta.name);
        tag.setInteger("width", meta.width);
        tag.setInteger("height", meta.height);
        tag.setInteger("length", meta.length);
        tag.setString("author", meta.author);
        tag.setLong("createdAt", meta.createdAt);
        return tag;
    }

    public static BlueprintMeta fromNbt(NBTTagCompound tag) {
        return new BlueprintMeta(
            tag.getString("name"),
            tag.getInteger("width"),
            tag.getInteger("height"),
            tag.getInteger("length"),
            tag.getString("author"),
            tag.getLong("createdAt"));
    }

    public static void write(BlueprintMeta meta, File file) throws IOException {
        CompressedStreamTools.write(toNbt(meta), file);
    }

    public static BlueprintMeta read(File file) throws IOException {
        return fromNbt(CompressedStreamTools.read(file));
    }
}
