package com.orbedit.core;

/**
 * Server-authoritative per-player OrbEdit state. Mutated and read only on the main server thread
 * (network handlers enqueue mutations via ServerThreadQueue).
 */
public class PlayerSession {
    private Power activePower = Power.FILL;
    private final Palette palette = new Palette();
    private int replaceFromId = 1; // stone

    public PlayerSession() {
        palette.setSingle(1, 0); // default: single stone
    }

    public Power getActivePower() {
        return activePower;
    }

    public void setActivePower(Power power) {
        this.activePower = power;
    }

    /** The player's weighted material palette (mutated in place). */
    public Palette getPalette() {
        return palette;
    }

    public int getReplaceFromId() {
        return replaceFromId;
    }

    public void setReplaceFromId(int id) {
        this.replaceFromId = id;
    }
}
