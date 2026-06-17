package com.orbedit.net;

import com.orbedit.core.PlayerSession;
import com.orbedit.core.Permissions;
import com.orbedit.core.Power;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.core.SessionManager;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

/** Client -> server: set the player's active power. */
public class SetPowerMessage implements IMessage {
    private int powerOrdinal;

    public SetPowerMessage() {}

    public SetPowerMessage(Power power) {
        this.powerOrdinal = power.ordinal();
    }

    public int getPowerOrdinal() {
        return powerOrdinal;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(powerOrdinal);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        powerOrdinal = buf.readInt();
    }

    public static class Handler implements IMessageHandler<SetPowerMessage, IMessage> {
        @Override
        public IMessage onMessage(final SetPowerMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    if (!Permissions.canEdit(player)) {
                        return;
                    }
                    Power[] powers = Power.values();
                    if (msg.powerOrdinal < 0 || msg.powerOrdinal >= powers.length) {
                        return;
                    }
                    PlayerSession session = SessionManager.INSTANCE.get(player.getUniqueID());
                    session.setActivePower(powers[msg.powerOrdinal]);
                }
            });
            return null;
        }
    }
}
