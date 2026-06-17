package com.orbedit.net;

import com.orbedit.core.Permissions;
import com.orbedit.core.PlayerSession;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.core.SessionManager;
import com.orbedit.we.PaletteToPattern;
import com.orbedit.we.WorldEditAdapter;
import com.orbedit.we.WorldEditUnavailableException;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

/** Client -> server: apply the player's active power to their current WorldEdit selection. */
public class ApplyPowerMessage implements IMessage {
    public ApplyPowerMessage() {}

    @Override
    public void toBytes(ByteBuf buf) {
        // no payload; the server uses the player's stored session state
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        // no payload
    }

    public static class Handler implements IMessageHandler<ApplyPowerMessage, IMessage> {
        @Override
        public IMessage onMessage(ApplyPowerMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    apply(player);
                }
            });
            return null;
        }

        private void apply(EntityPlayerMP player) {
            if (!Permissions.canEdit(player)) {
                reply(player, "You don't have permission to use OrbEdit.");
                return;
            }
            PlayerSession session = SessionManager.INSTANCE.get(player.getUniqueID());
            WorldEditAdapter adapter = new WorldEditAdapter(player);
            try {
                int changed;
                switch (session.getActivePower()) {
                    case FILL: {
                        com.sk89q.worldedit.patterns.Pattern pattern =
                            PaletteToPattern.toPattern(session.getPalette());
                        if (pattern == null) {
                            reply(player, "Your palette is empty.");
                            return;
                        }
                        changed = adapter.fill(pattern);
                        break;
                    }
                    case REPLACE: {
                        com.sk89q.worldedit.patterns.Pattern pattern =
                            PaletteToPattern.toPattern(session.getPalette());
                        if (pattern == null) {
                            reply(player, "Your palette is empty.");
                            return;
                        }
                        java.util.Set<com.sk89q.worldedit.blocks.BaseBlock> from =
                            java.util.Collections.singleton(
                                new com.sk89q.worldedit.blocks.BaseBlock(session.getReplaceFromId(), -1));
                        changed = adapter.replace(from, pattern);
                        break;
                    }
                    case DELETE:
                        changed = adapter.delete();
                        break;
                    case COPY:
                        changed = adapter.copy();
                        break;
                    default:
                        reply(player, "That power isn't wired yet.");
                        return;
                }
                reply(player, session.getActivePower().name().toLowerCase() + " affected " + changed + " blocks.");
            } catch (WorldEditUnavailableException e) {
                reply(player, e.getMessage());
            }
        }

        private void reply(EntityPlayerMP player, String message) {
            player.addChatComponentMessage(new ChatComponentText("[OrbEdit] " + message));
        }
    }
}
