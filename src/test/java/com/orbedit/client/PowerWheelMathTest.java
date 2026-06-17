package com.orbedit.client;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class PowerWheelMathTest {
    // 4 sectors, deadzone radius 20. Screen coords: +x right, +y DOWN.
    // sector 0 starts at angle 0 (+x) and increases clockwise.

    @Test
    public void insideDeadzone_returnsMinusOne() {
        assertEquals(-1, PowerWheelMath.sectorAt(0, 0, 20, 4));
        assertEquals(-1, PowerWheelMath.sectorAt(10, 10, 20, 4));
    }

    @Test
    public void rightIsSector0() {
        assertEquals(0, PowerWheelMath.sectorAt(50, 0, 20, 4));
    }

    @Test
    public void downIsSector1() {
        assertEquals(1, PowerWheelMath.sectorAt(0, 50, 20, 4));
    }

    @Test
    public void leftIsSector2() {
        assertEquals(2, PowerWheelMath.sectorAt(-50, 0, 20, 4));
    }

    @Test
    public void upIsSector3() {
        assertEquals(3, PowerWheelMath.sectorAt(0, -50, 20, 4));
    }

    @Test
    public void justOutsideDeadzone_selects() {
        assertEquals(0, PowerWheelMath.sectorAt(25, 0, 20, 4));
    }
}
