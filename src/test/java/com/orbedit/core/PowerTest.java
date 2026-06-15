package com.orbedit.core;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class PowerTest {
    @Test
    public void fromName_isCaseInsensitive() {
        assertEquals(Power.FILL, Power.fromName("fill"));
        assertEquals(Power.FILL, Power.fromName("FILL"));
        assertEquals(Power.COPY, Power.fromName("Copy"));
    }

    @Test
    public void fromName_unknownOrNullReturnsNull() {
        assertNull(Power.fromName("explode"));
        assertNull(Power.fromName(null));
    }
}
