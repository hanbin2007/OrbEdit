package com.orbedit.core;

/**
 * Server-authoritative per-player OrbEdit state. Mutated and read only on the main server thread
 * (network handlers enqueue mutations via ServerThreadQueue).
 */
public class PlayerSession {
    private Power activePower = Power.FILL;
    private int materialId = 1; // stone
    private int materialMeta = 0;

    public Power getActivePower() {
        return activePower;
    }

    public void setActivePower(Power power) {
        this.activePower = power;
    }

    public int getMaterialId() {
        return materialId;
    }

    public int getMaterialMeta() {
        return materialMeta;
    }

    public void setMaterial(int id, int meta) {
        this.materialId = id;
        this.materialMeta = meta;
    }
}
