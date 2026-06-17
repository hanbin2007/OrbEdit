package com.orbedit.net;

import com.orbedit.core.BlockIds;
import com.orbedit.core.Permissions;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.core.SessionManager;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

/** Client -> server: set the player's material as a single-entry palette (used by /oe mat). */
public class SetMaterialMessage implements IMessage {
    private int blockId;
    private int meta;

    public SetMaterialMessage() {}

    public SetMaterialMessage(int blockId, int meta) {
        this.blockId = blockId;
        this.meta = meta;
    }

    public int getBlockId() {
        return blockId;
    }

    public int getMeta() {
        return meta;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(blockId);
        buf.writeInt(meta);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        blockId = buf.readInt();
        meta = buf.readInt();
    }

    public static class Handler implements IMessageHandler<SetMaterialMessage, IMessage> {
        @Override
        public IMessage onMessage(final SetMaterialMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    if (!Permissions.canEdit(player)) {
                        return;
                    }
                    if (!BlockIds.isValidId(msg.blockId)) {
                        reply(player, "Invalid block id " + msg.blockId + " (must be 0-" + BlockIds.MAX_BLOCK_ID + ").");
                        return;
                    }
                    if (!BlockIds.isValidMeta(msg.meta)) {
                        reply(player, "Invalid metadata " + msg.meta + " (must be 0-" + BlockIds.MAX_META + ").");
                        return;
                    }
                    SessionManager.INSTANCE.get(player.getUniqueID()).getPalette().setSingle(msg.blockId, msg.meta);
                }
            });
            return null;
        }

        private void reply(EntityPlayerMP player, String message) {
            player.addChatComponentMessage(new ChatComponentText("[OrbEdit] " + message));
        }
    }
}
