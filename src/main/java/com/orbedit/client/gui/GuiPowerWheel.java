package com.orbedit.client.gui;

import com.orbedit.client.ClientPowerState;
import com.orbedit.client.PowerWheelMath;
import com.orbedit.core.Power;
import com.orbedit.net.OrbEditNetwork;
import com.orbedit.net.SetPowerMessage;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

/**
 * Radial power selector. Hold the wheel key to open; move the mouse to a sector; release to select.
 * Sectors clockwise from +x in screen space: 0=FILL, 1=DELETE, 2=COPY, 3=REPLACE.
 * The key code is passed in (not read from OrbEditKeybinds) to avoid a circular dependency.
 */
public class GuiPowerWheel extends GuiScreen {
    private static final Power[] WHEEL = { Power.FILL, Power.DELETE, Power.COPY, Power.REPLACE };
    private static final int RADIUS = 70;
    private static final int DEADZONE = 20;

    private final int keyCode;
    private int hovered = -1;

    public GuiPowerWheel(int keyCode) {
        this.keyCode = keyCode;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void updateScreen() {
        // No key-release event in 1.7.10 — poll the held key; when released, select + close.
        if (!Keyboard.isKeyDown(keyCode)) {
            if (hovered >= 0) {
                Power chosen = WHEEL[hovered];
                ClientPowerState.set(chosen);
                OrbEditNetwork.CHANNEL.sendToServer(new SetPowerMessage(chosen));
            }
            this.mc.displayGuiScreen(null);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int cx = this.width / 2;
        int cy = this.height / 2;
        hovered = PowerWheelMath.sectorAt(mouseX - cx, mouseY - cy, DEADZONE, WHEEL.length);

        drawCenteredString(this.fontRendererObj, "Release to select a power",
            cx, cy - RADIUS - 20, 0xFFAAAAAA);

        for (int i = 0; i < WHEEL.length; i++) {
            double a = i * (Math.PI / 2.0) + (Math.PI / 4.0);
            int lx = cx + (int) (Math.cos(a) * RADIUS);
            int ly = cy + (int) (Math.sin(a) * RADIUS);
            if (i == hovered) {
                Gui.drawRect(lx - 36, ly - 8, lx + 36, ly + 10, 0x80FFFFFF);
            }
            drawCenteredString(this.fontRendererObj, WHEEL[i].name(), lx, ly, 0xFFFFFFFF);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
