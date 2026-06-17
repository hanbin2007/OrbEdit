package com.orbedit.net;

import com.orbedit.client.ClientBlueprintList;
import com.orbedit.structure.BlueprintMeta;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

import java.util.ArrayList;
import java.util.List;

/** Server -> client: the list of saved blueprints (name + dimensions) for the browser GUI. */
public class BlueprintListMessage implements IMessage {
    private List<BlueprintMeta> entries = new ArrayList<BlueprintMeta>();

    public BlueprintListMessage() {}

    public BlueprintListMessage(List<BlueprintMeta> entries) {
        this.entries = entries;
    }

    public List<BlueprintMeta> getEntries() {
        return entries;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entries.size());
        for (int i = 0; i < entries.size(); i++) {
            BlueprintMeta m = entries.get(i);
            ByteBufUtils.writeUTF8String(buf, m.name);
            buf.writeInt(m.width);
            buf.writeInt(m.height);
            buf.writeInt(m.length);
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        int n = buf.readInt();
        List<BlueprintMeta> list = new ArrayList<BlueprintMeta>();
        for (int i = 0; i < n; i++) {
            String name = ByteBufUtils.readUTF8String(buf);
            int w = buf.readInt();
            int h = buf.readInt();
            int l = buf.readInt();
            list.add(new BlueprintMeta(name, w, h, l, "", 0L));
        }
        entries = list;
    }

    /** Client-side handler — runs on the netty thread; stores into a volatile field for the GUI. */
    public static class Handler implements IMessageHandler<BlueprintListMessage, IMessage> {
        @Override
        public IMessage onMessage(BlueprintListMessage msg, MessageContext ctx) {
            ClientBlueprintList.ENTRIES = msg.getEntries();
            return null;
        }
    }
}
