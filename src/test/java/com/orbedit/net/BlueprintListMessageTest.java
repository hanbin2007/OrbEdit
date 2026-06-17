package com.orbedit.net;

import com.orbedit.structure.BlueprintMeta;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class BlueprintListMessageTest {
    @Test
    public void roundTrip_preservesNamesAndDimensions() {
        List<BlueprintMeta> entries = new ArrayList<BlueprintMeta>();
        entries.add(new BlueprintMeta("castle", 2, 3, 4, "", 0L));
        entries.add(new BlueprintMeta("tower", 5, 6, 7, "", 0L));

        BlueprintListMessage out = new BlueprintListMessage(entries);
        ByteBuf buf = Unpooled.buffer();
        out.toBytes(buf);

        BlueprintListMessage in = new BlueprintListMessage();
        in.fromBytes(buf);

        assertEquals(2, in.getEntries().size());
        assertEquals("castle", in.getEntries().get(0).name);
        assertEquals(3, in.getEntries().get(0).height);
        assertEquals("tower", in.getEntries().get(1).name);
        assertEquals(7, in.getEntries().get(1).length);
    }

    @Test
    public void roundTrip_emptyList() {
        BlueprintListMessage out = new BlueprintListMessage(new ArrayList<BlueprintMeta>());
        ByteBuf buf = Unpooled.buffer();
        out.toBytes(buf);

        BlueprintListMessage in = new BlueprintListMessage();
        in.fromBytes(buf);

        assertEquals(0, in.getEntries().size());
    }
}
