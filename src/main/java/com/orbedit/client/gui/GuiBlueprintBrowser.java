package com.orbedit.client.gui;

import com.orbedit.client.ClientBlueprintList;
import com.orbedit.net.OrbEditNetwork;
import com.orbedit.net.PasteBlueprintMessage;
import com.orbedit.net.DeleteBlueprintMessage;
import com.orbedit.net.RequestBlueprintListMessage;
import com.orbedit.net.SaveBlueprintMessage;
import com.orbedit.structure.BlueprintMeta;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Mouse;

import java.util.List;

/**
 * Scrollable blueprint browser. Lists saved blueprints (requested from the server on open),
 * lets you pick rotation (0/90/180/270) and X-mirror, and Paste the selected one at your
 * position. A name field + Save button captures your current WorldEdit selection. Opened with B.
 */
public class GuiBlueprintBrowser extends GuiScreen {
    private static final int ROW_H = 14;
    private static final int VISIBLE_ROWS = 7;

    private int listX;
    private int listY;
    private int listW;

    private int rotation = 0;      // 0 / 90 / 180 / 270
    private boolean mirror = false;
    private int selected = -1;     // index into ClientBlueprintList.ENTRIES
    private int scroll = 0;        // first visible row

    private GuiTextField nameField;
    private GuiButton rotationButton;
    private GuiButton mirrorButton;
    private GuiButton deleteButton;
    private boolean confirmingDelete = false;

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        listW = 240;
        listX = this.width / 2 - listW / 2;
        listY = 28;

        int row1Y = listY + VISIBLE_ROWS * ROW_H + 16;
        rotationButton = new GuiButton(0, this.width / 2 - 154, row1Y, 100, 20, rotationLabel());
        mirrorButton = new GuiButton(1, this.width / 2 - 50, row1Y, 100, 20, mirrorLabel());
        this.buttonList.add(rotationButton);
        this.buttonList.add(mirrorButton);
        this.buttonList.add(new GuiButton(2, this.width / 2 + 54, row1Y, 100, 20, "Paste"));

        int saveY = row1Y + 32;
        nameField = new GuiTextField(this.fontRendererObj, this.width / 2 - 154, saveY + 1, 150, 18);
        nameField.setMaxStringLength(32);
        this.buttonList.add(new GuiButton(3, this.width / 2 - 2, saveY, 78, 20, "Save Sel."));
        this.buttonList.add(new GuiButton(4, this.width / 2 + 78, saveY, 76, 20, "Refresh"));
        confirmingDelete = false;
        this.buttonList.add(new GuiButton(5, this.width / 2 - 104, saveY + 26, 100, 20, "Close"));
        deleteButton = new GuiButton(6, this.width / 2 + 4, saveY + 26, 100, 20, deleteLabel());
        this.buttonList.add(deleteButton);

        OrbEditNetwork.CHANNEL.sendToServer(new RequestBlueprintListMessage());
    }

    @Override
    public void updateScreen() {
        nameField.updateCursorCounter();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        List<BlueprintMeta> entries = ClientBlueprintList.ENTRIES;
        int count = entries.size();
        int maxScroll = Math.max(0, count - VISIBLE_ROWS);

        int dWheel = Mouse.getDWheel();
        if (dWheel > 0) {
            scroll--;
        } else if (dWheel < 0) {
            scroll++;
        }
        if (scroll > maxScroll) {
            scroll = maxScroll;
        }
        if (scroll < 0) {
            scroll = 0;
        }
        if (selected >= count) {
            selected = -1;
        }

        drawCenteredString(this.fontRendererObj, "OrbEdit Blueprints", this.width / 2, 10, 0xFFFFFF);

        int listBottom = listY + VISIBLE_ROWS * ROW_H;
        drawRect(listX, listY, listX + listW, listBottom, 0x80000000);

        if (count == 0) {
            drawCenteredString(this.fontRendererObj, "No blueprints yet - save a selection below.",
                this.width / 2, listY + (VISIBLE_ROWS * ROW_H) / 2 - 4, 0xFFAAAAAA);
        }

        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int index = scroll + row;
            if (index >= count) {
                break;
            }
            BlueprintMeta m = entries.get(index);
            int ry = listY + row * ROW_H;
            boolean isSel = index == selected;
            boolean isHover = mouseX >= listX && mouseX < listX + listW && mouseY >= ry && mouseY < ry + ROW_H;
            if (isSel) {
                drawRect(listX, ry, listX + listW, ry + ROW_H, 0x804444FF);
            } else if (isHover) {
                drawRect(listX, ry, listX + listW, ry + ROW_H, 0x40FFFFFF);
            }
            String label = m.name + "  (" + m.width + "x" + m.height + "x" + m.length + ")";
            this.fontRendererObj.drawString(label, listX + 4, ry + 3, isSel ? 0xFFFFFF55 : 0xFFFFFFFF);
        }

        String status = selected >= 0 && selected < count
            ? "Selected: " + entries.get(selected).name
            : "Click a blueprint, then Paste";
        drawCenteredString(this.fontRendererObj, status, this.width / 2, listBottom + 3, 0xFFCCCCCC);

        this.fontRendererObj.drawString("Save current selection as:",
            this.width / 2 - 154, nameField.yPosition - 10, 0xFFAAAAAA);
        nameField.drawTextBox();

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        nameField.mouseClicked(mouseX, mouseY, mouseButton);
        int count = ClientBlueprintList.ENTRIES.size();
        if (mouseX >= listX && mouseX < listX + listW
                && mouseY >= listY && mouseY < listY + VISIBLE_ROWS * ROW_H) {
            int row = (mouseY - listY) / ROW_H;
            int index = scroll + row;
            if (index >= 0 && index < count) {
                if (index != selected) {
                    resetDeleteConfirm();
                }
                selected = index;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (nameField.isFocused() && nameField.textboxKeyTyped(typedChar, keyCode)) {
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        List<BlueprintMeta> entries = ClientBlueprintList.ENTRIES;
        if (button.id != 6) {
            resetDeleteConfirm();
        }
        if (button.id == 0) {
            rotation = (rotation + 90) % 360;
            rotationButton.displayString = rotationLabel();
        } else if (button.id == 1) {
            mirror = !mirror;
            mirrorButton.displayString = mirrorLabel();
        } else if (button.id == 2) {
            if (selected >= 0 && selected < entries.size()) {
                String name = entries.get(selected).name;
                OrbEditNetwork.CHANNEL.sendToServer(new PasteBlueprintMessage(name, rotation, mirror));
                this.mc.displayGuiScreen(null);
            }
        } else if (button.id == 3) {
            String name = nameField.getText().trim();
            if (!name.isEmpty()) {
                OrbEditNetwork.CHANNEL.sendToServer(new SaveBlueprintMessage(name));
                OrbEditNetwork.CHANNEL.sendToServer(new RequestBlueprintListMessage());
                nameField.setText("");
            }
        } else if (button.id == 4) {
            OrbEditNetwork.CHANNEL.sendToServer(new RequestBlueprintListMessage());
        } else if (button.id == 5) {
            this.mc.displayGuiScreen(null);
        } else if (button.id == 6) {
            if (selected >= 0 && selected < entries.size()) {
                if (!confirmingDelete) {
                    confirmingDelete = true;
                    deleteButton.displayString = deleteLabel();
                } else {
                    String name = entries.get(selected).name;
                    OrbEditNetwork.CHANNEL.sendToServer(new DeleteBlueprintMessage(name));
                    OrbEditNetwork.CHANNEL.sendToServer(new RequestBlueprintListMessage());
                    confirmingDelete = false;
                    selected = -1;
                    deleteButton.displayString = deleteLabel();
                }
            }
        }
    }

    private String rotationLabel() {
        return "Rotation: " + rotation + " deg"; // plain ASCII (no degree glyph) for safe source encoding
    }

    private String mirrorLabel() {
        return "Mirror: " + (mirror ? "On" : "Off");
    }

    private String deleteLabel() {
        return confirmingDelete ? "Confirm Delete?" : "Delete";
    }

    private void resetDeleteConfirm() {
        if (confirmingDelete) {
            confirmingDelete = false;
            deleteButton.displayString = deleteLabel();
        }
    }
}
