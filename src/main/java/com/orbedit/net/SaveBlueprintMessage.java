package com.orbedit.net;

import com.orbedit.core.Permissions;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.structure.BlueprintMeta;
import com.orbedit.structure.BlueprintRegistry;
import com.orbedit.structure.BlueprintSidecar;
import com.orbedit.structure.Blueprints;
import com.orbedit.we.WorldEditAdapter;
import com.orbedit.we.WorldEditUnavailableException;
import com.sk89q.worldedit.regions.Region;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

import java.io.IOException;

/** Client -> server: capture the player's current WorldEdit selection and save it as a blueprint. */
public class SaveBlueprintMessage implements IMessage {
    private String name;

    public SaveBlueprintMessage() {}

    public SaveBlueprintMessage(String name) {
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

    public static class Handler implements IMessageHandler<SaveBlueprintMessage, IMessage> {
        @Override
        public IMessage onMessage(final SaveBlueprintMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    save(player, msg.name);
                }
            });
            return null;
        }

        private void save(EntityPlayerMP player, String name) {
            if (!Permissions.canEdit(player)) {
                reply(player, "You don't have permission to use OrbEdit.");
                return;
            }
            BlueprintRegistry registry = new BlueprintRegistry(Blueprints.DIR);
            String safe = registry.safeName(name);
            WorldEditAdapter adapter = new WorldEditAdapter(player);
            try {
                Region region = adapter.writeSelectionSchematic(registry.schematicFile(safe));
                BlueprintMeta meta = new BlueprintMeta(safe,
                    region.getWidth(), region.getHeight(), region.getLength(),
                    player.getCommandSenderName(), System.currentTimeMillis());
                BlueprintSidecar.write(meta, registry.sidecarFile(safe));
                reply(player, "Saved blueprint '" + safe + "' ("
                    + region.getWidth() + "x" + region.getHeight() + "x" + region.getLength() + ").");
            } catch (WorldEditUnavailableException e) {
                reply(player, e.getMessage());
            } catch (IOException e) {
                reply(player, "Saved blocks but sidecar write failed: " + e.getMessage());
            }
        }

        private void reply(EntityPlayerMP player, String message) {
            player.addChatComponentMessage(new ChatComponentText("[OrbEdit] " + message));
        }
    }
}
