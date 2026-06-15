package com.orbedit.command;

import com.orbedit.we.WorldEditAdapter;
import com.orbedit.we.WorldEditUnavailableException;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

import java.util.Arrays;
import java.util.List;

/**
 * Temporary command to validate the WorldEdit adapter. Removed once the GUI lands (Phase 4).
 * Usage:
 *   /oe_debug fill <blockId> <meta>
 *   /oe_debug delete
 *   /oe_debug replace <fromId> <toId> <toMeta>
 *   /oe_debug copy
 */
public class DebugCommand extends CommandBase {

    @Override
    public String getCommandName() {
        return "oe_debug";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/oe_debug <fill|delete|replace|copy> [args]";
    }

    @Override
    public List getCommandAliases() { // raw List to match CommandBase's 1.7.10 signature
        return Arrays.asList("oedbg");
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2; // op-only
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (!(sender instanceof EntityPlayerMP)) {
            sender.addChatMessage(new ChatComponentText("Players only."));
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) sender;
        if (args.length == 0) {
            reply(sender, getCommandUsage(sender));
            return;
        }
        WorldEditAdapter adapter = new WorldEditAdapter(player);
        try {
            String op = args[0].toLowerCase();
            int changed;
            if ("fill".equals(op)) {
                changed = adapter.fill(Integer.parseInt(args[1]), Integer.parseInt(args[2]));
            } else if ("delete".equals(op)) {
                changed = adapter.delete();
            } else if ("replace".equals(op)) {
                changed = adapter.replace(Integer.parseInt(args[1]), Integer.parseInt(args[2]), Integer.parseInt(args[3]));
            } else if ("copy".equals(op)) {
                changed = adapter.copy();
            } else {
                reply(sender, getCommandUsage(sender));
                return;
            }
            reply(sender, "OK: " + op + " affected " + changed + " blocks.");
        } catch (WorldEditUnavailableException e) {
            reply(sender, e.getMessage());
        } catch (ArrayIndexOutOfBoundsException e) {
            reply(sender, "Missing args. " + getCommandUsage(sender));
        } catch (NumberFormatException e) {
            reply(sender, "Block ids/metadata must be integers. " + getCommandUsage(sender));
        }
    }

    private void reply(ICommandSender sender, String msg) {
        sender.addChatMessage(new ChatComponentText("[OrbEdit] " + msg));
    }
}
