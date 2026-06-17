package com.orbedit.core;

/**
 * Range checks for client-supplied block ids / metadata in the 1.7.10 legacy id space. Pure (no
 * Minecraft types) so it unit-tests headlessly. Used by the server-authoritative message handlers
 * to reject malformed input before it reaches a player's session or WorldEdit.
 */
public final class BlockIds {
    /** Highest valid legacy block id (12-bit id space: 0..4095). */
    public static final int MAX_BLOCK_ID = 4095;
    /** Highest valid block metadata (4-bit data value: 0..15). */
    public static final int MAX_META = 15;

    private BlockIds() {}

    public static boolean isValidId(int id) {
        return id >= 0 && id <= MAX_BLOCK_ID;
    }

    public static boolean isValidMeta(int meta) {
        return meta >= 0 && meta <= MAX_META;
    }
}
