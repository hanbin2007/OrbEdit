package com.orbedit.net;

import com.orbedit.core.ServerThreadQueue;
import com.orbedit.core.SessionManager;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

/** Client -> server: set the block id that REPLACE matches as its "from". */
public class SetReplaceFromMessage implements IMessage {
    private int fromId;

    public SetReplaceFromMessage() {}

    public SetReplaceFromMessage(int fromId) {
        this.fromId = fromId;
    }

    public int getFromId() {
        return fromId;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(fromId);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        fromId = buf.readInt();
    }

    public static class Handler implements IMessageHandler<SetReplaceFromMessage, IMessage> {
        @Override
        public IMessage onMessage(final SetReplaceFromMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    SessionManager.INSTANCE.get(player.getUniqueID()).setReplaceFromId(msg.fromId);
                }
            });
            return null;
        }
    }
}
