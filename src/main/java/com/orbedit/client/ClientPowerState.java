package com.orbedit.client;

import com.orbedit.core.Power;

/**
 * Client-side mirror of the active power, for the HUD and the power wheel. The server session is
 * still authoritative (updated via SetPowerMessage); this is the client's last-selected value so
 * the HUD can render without a server round-trip.
 */
public final class ClientPowerState {
    private static Power current = Power.FILL;

    private ClientPowerState() {}

    public static Power get() {
        return current;
    }

    public static void set(Power power) {
        current = power;
    }
}
