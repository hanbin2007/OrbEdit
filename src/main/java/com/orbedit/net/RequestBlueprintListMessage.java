package com.orbedit.net;

import com.orbedit.core.Permissions;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.structure.BlueprintRegistry;
import com.orbedit.structure.Blueprints;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

/** Client -> server: request the list of saved blueprints. Server replies with BlueprintListMessage. */
public class RequestBlueprintListMessage implements IMessage {
    public RequestBlueprintListMessage() {}

    @Override
    public void toBytes(ByteBuf buf) {
        // no payload
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        // no payload
    }

    public static class Handler implements IMessageHandler<RequestBlueprintListMessage, IMessage> {
        @Override
        public IMessage onMessage(RequestBlueprintListMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    if (!Permissions.canEdit(player)) {
                        return;
                    }
                    BlueprintRegistry registry = new BlueprintRegistry(Blueprints.DIR);
                    OrbEditNetwork.CHANNEL.sendTo(new BlueprintListMessage(registry.list()), player);
                }
            });
            return null;
        }
    }
}
