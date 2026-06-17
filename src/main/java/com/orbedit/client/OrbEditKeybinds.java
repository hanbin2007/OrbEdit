package com.orbedit.client;

import com.orbedit.client.gui.GuiPalette;
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

/** Registers OrbEdit's keybinds and opens the palette GUI when pressed. Client-only. */
public class OrbEditKeybinds {
    public static final KeyBinding OPEN_PALETTE =
        new KeyBinding("key.orbedit.palette", Keyboard.KEY_P, "key.categories.orbedit");

    public static void register() {
        ClientRegistry.registerKeyBinding(OPEN_PALETTE);
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (OPEN_PALETTE.isPressed()) {
            Minecraft.getMinecraft().displayGuiScreen(new GuiPalette());
        }
    }
}
