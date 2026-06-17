package com.orbedit.net;

import com.orbedit.core.Permissions;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.structure.BlueprintRegistry;
import com.orbedit.structure.Blueprints;
import com.orbedit.we.WorldEditAdapter;
import com.orbedit.we.WorldEditUnavailableException;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

import java.io.File;

/** Client -> server: load a saved blueprint and paste it at the player (with rotation/mirror). */
public class PasteBlueprintMessage implements IMessage {
    private String name;
    private int rotation;
    private boolean mirror;

    public PasteBlueprintMessage() {}

    public PasteBlueprintMessage(String name, int rotation, boolean mirror) {
        this.name = name;
        this.rotation = rotation;
        this.mirror = mirror;
    }

    public String getName() {
        return name;
    }

    public int getRotation() {
        return rotation;
    }

    public boolean isMirror() {
        return mirror;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeUTF8String(buf, name);
        buf.writeInt(rotation);
        buf.writeBoolean(mirror);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        name = ByteBufUtils.readUTF8String(buf);
        rotation = buf.readInt();
        mirror = buf.readBoolean();
    }

    public static class Handler implements IMessageHandler<PasteBlueprintMessage, IMessage> {
        @Override
        public IMessage onMessage(final PasteBlueprintMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    paste(player, msg.name, msg.rotation, msg.mirror);
                }
            });
            return null;
        }

        private void paste(EntityPlayerMP player, String name, int rotation, boolean mirror) {
            if (!Permissions.canEdit(player)) {
                reply(player, "You don't have permission to use OrbEdit.");
                return;
            }
            BlueprintRegistry registry = new BlueprintRegistry(Blueprints.DIR);
            String safe = registry.safeName(name);
            if (!registry.exists(safe)) {
                reply(player, "No blueprint named '" + safe + "'.");
                return;
            }
            File schematic = registry.schematicFile(safe);
            WorldEditAdapter adapter = new WorldEditAdapter(player);
            try {
                int blocks = adapter.pasteSchematic(schematic, rotation, mirror);
                reply(player, "Pasted '" + safe + "' (" + blocks + " blocks) -- //undo to revert.");
            } catch (WorldEditUnavailableException e) {
                reply(player, e.getMessage());
            }
        }

        private void reply(EntityPlayerMP player, String message) {
            player.addChatComponentMessage(new ChatComponentText("[OrbEdit] " + message));
        }
    }
}
