package com.orbedit.command;

import com.orbedit.core.Power;
import com.orbedit.net.ApplyPowerMessage;
import com.orbedit.net.OrbEditNetwork;
import com.orbedit.net.SetMaterialMessage;
import com.orbedit.net.SetPowerMessage;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;

import java.util.Arrays;
import java.util.List;

/**
 * CLIENT-side command that drives the networked path (registered via ClientCommandHandler):
 *   /oe power <fill|delete|copy>   -> SetPowerMessage
 *   /oe mat <id> <meta>            -> SetMaterialMessage
 *   /oe apply                      -> ApplyPowerMessage
 * Server feedback (block counts / errors) arrives as a chat message from the server.
 * REPLACE arrives in Phase 3 with the palette.
 */
public class OeCommand extends CommandBase {
    @Override
    public String getCommandName() {
        return "oe";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/oe <power <fill|delete|copy> | mat <id> <meta> | apply>";
    }

    @Override
    public List getCommandAliases() { // raw List to match CommandBase's 1.7.10 signature
        return Arrays.asList("orbedit");
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true; // client command; the server gates the actual edit via Permissions
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 0) {
            reply(sender, getCommandUsage(sender));
            return;
        }
        String sub = args[0].toLowerCase();
        try {
            if ("power".equals(sub)) {
                Power power = Power.fromName(args[1]);
                if (power == null) {
                    reply(sender, "Unknown power. Use fill|delete|copy.");
                    return;
                }
                OrbEditNetwork.CHANNEL.sendToServer(new SetPowerMessage(power));
                reply(sender, "power -> " + power.name().toLowerCase());
            } else if ("mat".equals(sub)) {
                OrbEditNetwork.CHANNEL.sendToServer(
                    new SetMaterialMessage(Integer.parseInt(args[1]), Integer.parseInt(args[2])));
                reply(sender, "material -> " + args[1] + ":" + args[2]);
            } else if ("apply".equals(sub)) {
                OrbEditNetwork.CHANNEL.sendToServer(new ApplyPowerMessage());
            } else {
                reply(sender, getCommandUsage(sender));
            }
        } catch (ArrayIndexOutOfBoundsException e) {
            reply(sender, "Missing args. " + getCommandUsage(sender));
        } catch (NumberFormatException e) {
            reply(sender, "id/meta must be integers. " + getCommandUsage(sender));
        }
    }

    private void reply(ICommandSender sender, String message) {
        sender.addChatMessage(new ChatComponentText("[OrbEdit] " + message));
    }
}
