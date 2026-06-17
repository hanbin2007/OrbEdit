package com.orbedit.we;

import com.orbedit.core.Palette;
import com.sk89q.worldedit.blocks.BaseBlock;
import com.sk89q.worldedit.patterns.BlockChance;
import com.sk89q.worldedit.patterns.Pattern;
import com.sk89q.worldedit.patterns.RandomFillPattern;
import com.sk89q.worldedit.patterns.SingleBlockPattern;

import java.util.ArrayList;
import java.util.List;

/**
 * Maps an OrbEdit Palette to a WorldEdit 6.x LEGACY pattern. The legacy patterns.Pattern type works
 * for BOTH EditSession.setBlocks(Region, Pattern) and replaceBlocks(Region, Set, Pattern), so one
 * mapping serves fill and replace.
 */
public final class PaletteToPattern {
    private PaletteToPattern() {}

    /**
     * @return SingleBlockPattern for one entry, weighted RandomFillPattern for several, or null when
     *         the palette is empty (caller should treat null as "nothing to place").
     */
    public static Pattern toPattern(Palette palette) {
        List<Palette.Entry> entries = palette.entries();
        if (entries.isEmpty()) {
            return null;
        }
        if (entries.size() == 1) {
            Palette.Entry e = entries.get(0);
            return new SingleBlockPattern(new BaseBlock(e.blockId, e.meta));
        }
        List<BlockChance> chances = new ArrayList<BlockChance>();
        for (Palette.Entry e : entries) {
            chances.add(new BlockChance(new BaseBlock(e.blockId, e.meta), e.weight));
        }
        return new RandomFillPattern(chances);
    }
}
