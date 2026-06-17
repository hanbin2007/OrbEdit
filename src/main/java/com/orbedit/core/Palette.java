package com.orbedit.core;

import java.util.ArrayList;
import java.util.List;

/**
 * A 16-slot (4x4) weighted material set. Each slot is empty or holds a block id + metadata + weight.
 * Pure data — no Minecraft/WorldEdit types (so it unit-tests headlessly). The WE pattern mapping lives
 * in we/PaletteToPattern.
 */
public class Palette {
    public static final int SIZE = 16;

    /** One non-empty slot's data. */
    public static final class Entry {
        public final int blockId;
        public final int meta;
        public final int weight;

        public Entry(int blockId, int meta, int weight) {
            this.blockId = blockId;
            this.meta = meta;
            this.weight = weight;
        }
    }

    private final int[] ids = new int[SIZE];     // -1 = empty
    private final int[] metas = new int[SIZE];
    private final int[] weights = new int[SIZE]; // >= 1 when non-empty

    public Palette() {
        for (int i = 0; i < SIZE; i++) {
            ids[i] = -1;
        }
    }

    public boolean isEmptySlot(int i) {
        return ids[i] < 0;
    }

    public void setSlot(int i, int blockId, int meta, int weight) {
        ids[i] = blockId;
        metas[i] = meta;
        weights[i] = Math.max(1, weight);
    }

    public void clearSlot(int i) {
        ids[i] = -1;
    }

    public int slotId(int i) {
        return ids[i];
    }

    public int slotMeta(int i) {
        return metas[i];
    }

    public int slotWeight(int i) {
        return weights[i];
    }

    /** Replace the whole palette with a single block in slot 0 (used by /oe mat). */
    public void setSingle(int blockId, int meta) {
        for (int i = 0; i < SIZE; i++) {
            ids[i] = -1;
        }
        setSlot(0, blockId, meta, 1);
    }

    /** @return whether every slot is empty. */
    public boolean isEmpty() {
        for (int i = 0; i < SIZE; i++) {
            if (ids[i] >= 0) {
                return false;
            }
        }
        return true;
    }

    /** @return the non-empty slots as Entry objects, in slot order. */
    public List<Entry> entries() {
        List<Entry> out = new ArrayList<Entry>();
        for (int i = 0; i < SIZE; i++) {
            if (ids[i] >= 0) {
                out.add(new Entry(ids[i], metas[i], weights[i]));
            }
        }
        return out;
    }
}
