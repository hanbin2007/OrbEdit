package com.orbedit.client;

import com.orbedit.core.Palette;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

/**
 * Draws the active power + palette summary just above the hotbar.
 * Registered on MinecraftForge.EVENT_BUS (RenderGameOverlayEvent is a Forge-bus event in 1.7.10).
 */
public class OrbEditHud {
    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.HOTBAR) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            return;
        }
        FontRenderer fr = mc.fontRenderer;
        int slots = filledSlots(ClientPaletteState.PALETTE);
        String text = "OrbEdit: " + ClientPowerState.get().name()
            + "  |  palette: " + slots + (slots == 1 ? " slot" : " slots");
        int width = event.resolution.getScaledWidth();
        int height = event.resolution.getScaledHeight();
        int x = (width - fr.getStringWidth(text)) / 2;
        int y = height - 59;
        fr.drawString(text, x, y, 0xFFFFFF55);
    }

    private static int filledSlots(Palette palette) {
        int n = 0;
        for (int i = 0; i < Palette.SIZE; i++) {
            if (!palette.isEmptySlot(i)) {
                n++;
            }
        }
        return n;
    }
}
