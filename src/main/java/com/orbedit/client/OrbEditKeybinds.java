package com.orbedit.client;

import com.orbedit.client.gui.GuiPalette;
import com.orbedit.client.gui.GuiBlueprintBrowser;
import com.orbedit.client.gui.GuiPowerWheel;
import com.orbedit.net.ApplyPowerMessage;
import com.orbedit.net.OrbEditNetwork;
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

/** Registers OrbEdit's keybinds and handles them (open palette / open power wheel / apply). Client-only. */
public class OrbEditKeybinds {
    public static final KeyBinding OPEN_PALETTE =
        new KeyBinding("key.orbedit.palette", Keyboard.KEY_P, "key.categories.orbedit");
    public static final KeyBinding OPEN_WHEEL =
        new KeyBinding("key.orbedit.wheel", Keyboard.KEY_R, "key.categories.orbedit");
    public static final KeyBinding APPLY =
        new KeyBinding("key.orbedit.apply", Keyboard.KEY_G, "key.categories.orbedit");
    public static final KeyBinding OPEN_BROWSER =
        new KeyBinding("key.orbedit.browser", Keyboard.KEY_B, "key.categories.orbedit");

    public static void register() {
        ClientRegistry.registerKeyBinding(OPEN_PALETTE);
        ClientRegistry.registerKeyBinding(OPEN_WHEEL);
        ClientRegistry.registerKeyBinding(APPLY);
        ClientRegistry.registerKeyBinding(OPEN_BROWSER);
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (OPEN_PALETTE.isPressed()) {
            Minecraft.getMinecraft().displayGuiScreen(new GuiPalette());
        }
        if (OPEN_WHEEL.isPressed()) {
            Minecraft.getMinecraft().displayGuiScreen(new GuiPowerWheel(OPEN_WHEEL.getKeyCode()));
        }
        if (APPLY.isPressed()) {
            OrbEditNetwork.CHANNEL.sendToServer(new ApplyPowerMessage());
        }
        if (OPEN_BROWSER.isPressed()) {
            Minecraft.getMinecraft().displayGuiScreen(new GuiBlueprintBrowser());
        }
    }
}
