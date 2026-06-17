package com.orbedit.net;

import com.orbedit.core.BlockIds;
import com.orbedit.core.Palette;
import com.orbedit.core.Permissions;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.core.SessionManager;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

/** Client -> server: replace the player's whole palette (all 16 slots). */
public class SetPaletteMessage implements IMessage {
    private final int[] ids = new int[Palette.SIZE];   // -1 = empty
    private final int[] metas = new int[Palette.SIZE];
    private final int[] weights = new int[Palette.SIZE];

    public SetPaletteMessage() {
        for (int i = 0; i < Palette.SIZE; i++) {
            ids[i] = -1;
        }
    }

    public SetPaletteMessage(Palette palette) {
        for (int i = 0; i < Palette.SIZE; i++) {
            ids[i] = palette.slotId(i);
            metas[i] = palette.slotMeta(i);
            weights[i] = palette.isEmptySlot(i) ? 0 : palette.slotWeight(i);
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        for (int i = 0; i < Palette.SIZE; i++) {
            buf.writeInt(ids[i]);
            buf.writeInt(metas[i]);
            buf.writeInt(weights[i]);
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        for (int i = 0; i < Palette.SIZE; i++) {
            ids[i] = buf.readInt();
            metas[i] = buf.readInt();
            weights[i] = buf.readInt();
        }
    }

    /** Writes this message's slots into the given palette (empty/invalid ids clear the slot). */
    public void applyTo(Palette palette) {
        for (int i = 0; i < Palette.SIZE; i++) {
            if (ids[i] < 0 || !BlockIds.isValidId(ids[i]) || !BlockIds.isValidMeta(metas[i])) {
                palette.clearSlot(i);
            } else {
                palette.setSlot(i, ids[i], metas[i], weights[i]);
            }
        }
    }

    public static class Handler implements IMessageHandler<SetPaletteMessage, IMessage> {
        @Override
        public IMessage onMessage(final SetPaletteMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    if (!Permissions.canEdit(player)) {
                        return;
                    }
                    msg.applyTo(SessionManager.INSTANCE.get(player.getUniqueID()).getPalette());
                }
            });
            return null;
        }
    }
}
