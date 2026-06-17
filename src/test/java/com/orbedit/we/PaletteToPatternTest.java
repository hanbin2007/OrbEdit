package com.orbedit.we;

import com.orbedit.core.Palette;
import com.sk89q.worldedit.patterns.Pattern;
import com.sk89q.worldedit.patterns.RandomFillPattern;
import com.sk89q.worldedit.patterns.SingleBlockPattern;
import org.junit.Test;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PaletteToPatternTest {
    @Test
    public void emptyPalette_mapsToNull() {
        assertNull(PaletteToPattern.toPattern(new Palette()));
    }

    @Test
    public void singleEntry_mapsToSingleBlockPattern() {
        Palette p = new Palette();
        p.setSingle(1, 0);
        Pattern pattern = PaletteToPattern.toPattern(p);
        assertTrue(pattern instanceof SingleBlockPattern);
    }

    @Test
    public void multipleEntries_mapToRandomFillPattern() {
        Palette p = new Palette();
        p.setSlot(0, 1, 0, 3);
        p.setSlot(1, 4, 0, 1);
        Pattern pattern = PaletteToPattern.toPattern(p);
        assertTrue(pattern instanceof RandomFillPattern);
    }
}
