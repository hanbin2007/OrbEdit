package com.orbedit.net;

import com.orbedit.core.Permissions;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.structure.BlueprintRegistry;
import com.orbedit.structure.Blueprints;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

/** Client -> server: delete a saved blueprint (its .schematic + .obp.nbt sidecar). */
public class DeleteBlueprintMessage implements IMessage {
    private String name;

    public DeleteBlueprintMessage() {}

    public DeleteBlueprintMessage(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeUTF8String(buf, name);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        name = ByteBufUtils.readUTF8String(buf);
    }

    public static class Handler implements IMessageHandler<DeleteBlueprintMessage, IMessage> {
        @Override
        public IMessage onMessage(final DeleteBlueprintMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    delete(player, msg.name);
                }
            });
            return null;
        }

        private void delete(EntityPlayerMP player, String name) {
            if (!Permissions.canEdit(player)) {
                reply(player, "You don't have permission to use OrbEdit.");
                return;
            }
            BlueprintRegistry registry = new BlueprintRegistry(Blueprints.DIR);
            String safe = registry.safeName(name);
            if (registry.delete(safe)) {
                reply(player, "Deleted blueprint '" + safe + "'.");
            } else {
                reply(player, "No blueprint named '" + safe + "'.");
            }
        }

        private void reply(EntityPlayerMP player, String message) {
            player.addChatComponentMessage(new ChatComponentText("[OrbEdit] " + message));
        }
    }
}
