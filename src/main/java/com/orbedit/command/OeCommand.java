package com.orbedit.command;

import com.orbedit.core.Power;
import com.orbedit.net.ApplyPowerMessage;
import com.orbedit.net.OrbEditNetwork;
import com.orbedit.net.SetMaterialMessage;
import com.orbedit.net.SetPowerMessage;
import com.orbedit.net.SetReplaceFromMessage;
import com.orbedit.net.PasteBlueprintMessage;
import com.orbedit.net.SaveBlueprintMessage;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;

import java.util.Arrays;
import java.util.List;

/**
 * CLIENT-side command driving the networked path (registered via ClientCommandHandler):
 *   /oe power <fill|delete|copy|replace>  /oe mat <id> <meta>  /oe from <id>  /oe apply
 */
public class OeCommand extends CommandBase {
    @Override
    public String getCommandName() {
        return "oe";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/oe <power <fill|delete|copy|replace> | mat <id> <meta> | from <id> | apply | save <name> | paste <name> [rotation] [mirror]>";
    }

    @Override
    public List getCommandAliases() {
        return Arrays.asList("orbedit");
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true;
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
                    reply(sender, "Unknown power. Use fill|delete|copy|replace.");
                    return;
                }
                OrbEditNetwork.CHANNEL.sendToServer(new SetPowerMessage(power));
                reply(sender, "power -> " + power.name().toLowerCase());
            } else if ("mat".equals(sub)) {
                OrbEditNetwork.CHANNEL.sendToServer(
                    new SetMaterialMessage(Integer.parseInt(args[1]), Integer.parseInt(args[2])));
                reply(sender, "material -> " + args[1] + ":" + args[2]);
            } else if ("from".equals(sub)) {
                OrbEditNetwork.CHANNEL.sendToServer(new SetReplaceFromMessage(Integer.parseInt(args[1])));
                reply(sender, "replace-from -> " + args[1]);
            } else if ("apply".equals(sub)) {
                OrbEditNetwork.CHANNEL.sendToServer(new ApplyPowerMessage());
            } else if ("save".equals(sub)) {
                OrbEditNetwork.CHANNEL.sendToServer(new SaveBlueprintMessage(args[1]));
                reply(sender, "saving blueprint '" + args[1] + "'...");
            } else if ("paste".equals(sub)) {
                int rotation = args.length > 2 ? Integer.parseInt(args[2]) : 0;
                boolean mirror = args.length > 3 && args[3].equalsIgnoreCase("mirror");
                OrbEditNetwork.CHANNEL.sendToServer(new PasteBlueprintMessage(args[1], rotation, mirror));
                reply(sender, "pasting blueprint '" + args[1] + "'...");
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
