package com.orbedit.core;

/** Build operations OrbEdit exposes: FILL/REPLACE use the palette, DELETE clears, COPY copies. */
public enum Power {
    FILL, DELETE, COPY, REPLACE;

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
