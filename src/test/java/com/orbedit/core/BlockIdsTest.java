package com.orbedit.core;

import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BlockIdsTest {
    @Test
    public void isValidId_acceptsLegacyRange() {
        assertTrue(BlockIds.isValidId(0));
        assertTrue(BlockIds.isValidId(1));
        assertTrue(BlockIds.isValidId(4095));
    }

    @Test
    public void isValidId_rejectsOutOfRange() {
        assertFalse(BlockIds.isValidId(-1));
        assertFalse(BlockIds.isValidId(4096));
        assertFalse(BlockIds.isValidId(99999));
    }

    @Test
    public void isValidMeta_acceptsNibble() {
        assertTrue(BlockIds.isValidMeta(0));
        assertTrue(BlockIds.isValidMeta(15));
    }

    @Test
    public void isValidMeta_rejectsOutOfRange() {
        assertFalse(BlockIds.isValidMeta(-1));
        assertFalse(BlockIds.isValidMeta(16));
    }
}
