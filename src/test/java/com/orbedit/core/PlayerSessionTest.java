package com.orbedit.core;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class PlayerSessionTest {
    @Test
    public void defaults_areFillAndStone() {
        PlayerSession s = new PlayerSession();
        assertEquals(Power.FILL, s.getActivePower());
        assertEquals(1, s.getMaterialId());   // 1 = stone
        assertEquals(0, s.getMaterialMeta());
    }

    @Test
    public void setters_updateState() {
        PlayerSession s = new PlayerSession();
        s.setActivePower(Power.COPY);
        s.setMaterial(5, 2);
        assertEquals(Power.COPY, s.getActivePower());
        assertEquals(5, s.getMaterialId());
        assertEquals(2, s.getMaterialMeta());
    }
}
