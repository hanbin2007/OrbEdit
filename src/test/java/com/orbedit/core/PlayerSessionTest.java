package com.orbedit.core;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class PlayerSessionTest {
    @Test
    public void defaults_areFillSingleStonePaletteAndStoneFrom() {
        PlayerSession s = new PlayerSession();
        assertEquals(Power.FILL, s.getActivePower());
        assertNotNull(s.getPalette());
        // default palette is a single stone entry
        assertEquals(1, s.getPalette().entries().size());
        assertEquals(1, s.getPalette().slotId(0));
        assertEquals(1, s.getReplaceFromId());
    }

    @Test
    public void setters_updateState() {
        PlayerSession s = new PlayerSession();
        s.setActivePower(Power.REPLACE);
        s.setReplaceFromId(5);
        s.getPalette().setSingle(20, 0);
        assertEquals(Power.REPLACE, s.getActivePower());
        assertEquals(5, s.getReplaceFromId());
        assertEquals(20, s.getPalette().slotId(0));
    }
}
