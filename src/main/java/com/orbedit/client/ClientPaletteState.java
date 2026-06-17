package com.orbedit.client;

import com.orbedit.core.Palette;

/**
 * Client-side working palette, edited by GuiPalette and sent to the server via SetPaletteMessage.
 * Persists across GUI opens for the client session. Starts as a single stone (matches the server
 * session default).
 */
public final class ClientPaletteState {
    public static final Palette PALETTE = new Palette();

    static {
        PALETTE.setSingle(1, 0);
    }

    private ClientPaletteState() {}
}
