package com.orbedit.core;

/**
 * Build operations OrbEdit exposes. Phase 2 wires FILL/DELETE/COPY through the networked path;
 * REPLACE is added in Phase 3 alongside the palette (which supplies its from-mask).
 */
public enum Power {
    FILL, DELETE, COPY;

    /** Case-insensitive lookup by enum name; returns null if there is no match. */
    public static Power fromName(String name) {
        if (name == null) {
            return null;
        }
        for (Power p : values()) {
            if (p.name().equalsIgnoreCase(name)) {
                return p;
            }
        }
        return null;
    }
}
