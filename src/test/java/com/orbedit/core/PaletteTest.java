package com.orbedit.core;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PaletteTest {
    @Test
    public void newPalette_isEmpty() {
        Palette p = new Palette();
        assertTrue(p.isEmpty());
        assertTrue(p.isEmptySlot(0));
        assertEquals(0, p.entries().size());
    }

    @Test
    public void setSlot_storesAndReportsEntry() {
        Palette p = new Palette();
        p.setSlot(2, 35, 14, 3);
        assertFalse(p.isEmptySlot(2));
        assertEquals(35, p.slotId(2));
        assertEquals(14, p.slotMeta(2));
        assertEquals(3, p.slotWeight(2));
        List<Palette.Entry> e = p.entries();
        assertEquals(1, e.size());
        assertEquals(35, e.get(0).blockId);
        assertEquals(14, e.get(0).meta);
        assertEquals(3, e.get(0).weight);
    }

    @Test
    public void setSlot_weightIsAtLeastOne() {
        Palette p = new Palette();
        p.setSlot(1, 1, 0, 0);
        assertEquals(1, p.slotWeight(1));
    }

    @Test
    public void clearSlot_makesItEmpty() {
        Palette p = new Palette();
        p.setSlot(0, 1, 0, 1);
        p.clearSlot(0);
        assertTrue(p.isEmptySlot(0));
        assertTrue(p.isEmpty());
    }

    @Test
    public void setSingle_replacesWholePaletteWithSlotZero() {
        Palette p = new Palette();
        p.setSlot(5, 3, 0, 2);
        p.setSingle(20, 0);
        assertEquals(1, p.entries().size());
        assertEquals(20, p.slotId(0));
        assertEquals(0, p.slotMeta(0));
        assertEquals(1, p.slotWeight(0));
        assertTrue(p.isEmptySlot(5));
    }

    @Test
    public void entries_returnsAllNonEmptyInSlotOrder() {
        Palette p = new Palette();
        p.setSlot(0, 1, 0, 1);
        p.setSlot(3, 4, 0, 2);
        List<Palette.Entry> e = p.entries();
        assertEquals(2, e.size());
        assertEquals(1, e.get(0).blockId);
        assertEquals(4, e.get(1).blockId);
    }
}
