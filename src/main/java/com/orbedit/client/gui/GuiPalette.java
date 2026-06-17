package com.orbedit.client.gui;

import com.orbedit.client.ClientPaletteState;
import com.orbedit.core.Palette;
import com.orbedit.core.Power;
import com.orbedit.net.ApplyPowerMessage;
import com.orbedit.net.OrbEditNetwork;
import com.orbedit.net.SetPaletteMessage;
import com.orbedit.net.SetPowerMessage;
import net.minecraft.block.Block;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import org.lwjgl.input.Keyboard;

/**
 * Palette grid: a 4x4 set of weighted block slots.
 *   Left-click a slot  -> set it to the block you are holding
 *   Right-click a slot  -> bump its weight (1..9, wraps)
 *   Shift + left-click  -> clear the slot
 * Apply Fill / Apply Replace send the palette to the server and run that power on your selection.
 */
public class GuiPalette extends GuiScreen {
    private static final int COLS = 4;
    private static final int ROWS = 4;
    private static final int SLOT = 20;

    private int gridX;
    private int gridY;

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        gridX = this.width / 2 - (COLS * SLOT) / 2;
        gridY = this.height / 2 - (ROWS * SLOT) / 2;
        int by = gridY + ROWS * SLOT + 12;
        this.buttonList.add(new GuiButton(0, this.width / 2 - 154, by, 100, 20, "Apply Fill"));
        this.buttonList.add(new GuiButton(1, this.width / 2 - 50, by, 100, 20, "Apply Replace"));
        this.buttonList.add(new GuiButton(2, this.width / 2 + 54, by, 100, 20, "Close"));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(this.fontRendererObj, "OrbEdit Palette", this.width / 2, gridY - 28, 0xFFFFFF);
        drawCenteredString(this.fontRendererObj,
            "L-click: set held block   R-click: weight   Shift+L: clear",
            this.width / 2, gridY - 16, 0xFFAAAAAA);

        Palette p = ClientPaletteState.PALETTE;
        for (int i = 0; i < Palette.SIZE; i++) {
            int x = gridX + (i % COLS) * SLOT;
            int y = gridY + (i / COLS) * SLOT;
            drawRect(x, y, x + SLOT - 2, y + SLOT - 2, 0xFF555555);
            if (!p.isEmptySlot(i)) {
                ItemStack stack = stackFor(p.slotId(i), p.slotMeta(i));
                if (stack != null) {
                    GuiScreen.itemRender.renderItemIntoGUI(
                        this.fontRendererObj, this.mc.getTextureManager(), stack, x + 1, y + 1);
                }
                this.fontRendererObj.drawString(
                    Integer.toString(p.slotWeight(i)), x + SLOT - 8, y + SLOT - 10, 0xFFFFFF55);
            }
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        int slot = slotAt(mouseX, mouseY);
        if (slot >= 0) {
            Palette p = ClientPaletteState.PALETTE;
            if (mouseButton == 0 && isShiftDown()) {
                p.clearSlot(slot);
            } else if (mouseButton == 0) {
                int[] held = heldBlock();
                if (held != null) {
                    int weight = p.isEmptySlot(slot) ? 1 : p.slotWeight(slot);
                    p.setSlot(slot, held[0], held[1], weight);
                }
            } else if (mouseButton == 1 && !p.isEmptySlot(slot)) {
                int weight = p.slotWeight(slot) + 1;
                if (weight > 9) {
                    weight = 1;
                }
                p.setSlot(slot, p.slotId(slot), p.slotMeta(slot), weight);
            }
            return;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0) {
            apply(Power.FILL);
        } else if (button.id == 1) {
            apply(Power.REPLACE);
        } else if (button.id == 2) {
            this.mc.displayGuiScreen(null);
        }
    }

    private void apply(Power power) {
        OrbEditNetwork.CHANNEL.sendToServer(new SetPaletteMessage(ClientPaletteState.PALETTE));
        OrbEditNetwork.CHANNEL.sendToServer(new SetPowerMessage(power));
        OrbEditNetwork.CHANNEL.sendToServer(new ApplyPowerMessage());
        this.mc.displayGuiScreen(null);
    }

    private int slotAt(int mx, int my) {
        for (int i = 0; i < Palette.SIZE; i++) {
            int x = gridX + (i % COLS) * SLOT;
            int y = gridY + (i / COLS) * SLOT;
            if (mx >= x && mx < x + SLOT - 2 && my >= y && my < y + SLOT - 2) {
                return i;
            }
        }
        return -1;
    }

    private int[] heldBlock() {
        ItemStack stack = this.mc.thePlayer.inventory.getCurrentItem();
        if (stack == null) {
            return null;
        }
        Block block = Block.getBlockFromItem(stack.getItem());
        if (block == null || block == Blocks.air) {
            return null;
        }
        return new int[] { Block.getIdFromBlock(block), stack.getItemDamage() };
    }

    private static ItemStack stackFor(int id, int meta) {
        Block block = Block.getBlockById(id);
        if (block == null || block == Blocks.air) {
            return null;
        }
        return new ItemStack(block, 1, meta);
    }

    private static boolean isShiftDown() {
        return Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
    }
}
