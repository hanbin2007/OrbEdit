package com.orbedit.client;

/** Pure math for the radial power wheel: maps a mouse offset from center to a sector index. */
public final class PowerWheelMath {
    private PowerWheelMath() {}

    /**
     * @param dx mouseX - centerX
     * @param dy mouseY - centerY (screen coords: +y is DOWN)
     * @param deadzone radius in px around the center that selects nothing
     * @param sectorCount number of equal sectors (e.g. 4)
     * @return sector index 0..sectorCount-1 (sector 0 begins at angle 0 = +x and increases
     *         clockwise in screen space), or -1 if within the deadzone.
     */
    public static int sectorAt(double dx, double dy, double deadzone, int sectorCount) {
        if (dx * dx + dy * dy <= deadzone * deadzone) {
            return -1;
        }
        double angle = Math.atan2(dy, dx);
        double norm = (angle + Math.PI * 2.0) % (Math.PI * 2.0);
        double sectorSize = (Math.PI * 2.0) / sectorCount;
        return (int) (norm / sectorSize) % sectorCount;
    }
}
