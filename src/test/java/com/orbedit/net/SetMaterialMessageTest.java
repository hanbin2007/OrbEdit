package com.orbedit.net;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class SetMaterialMessageTest {
    @Test
    public void roundTrip_preservesBlockIdAndMeta() {
        SetMaterialMessage out = new SetMaterialMessage(35, 14); // wool, red
        ByteBuf buf = Unpooled.buffer();
        out.toBytes(buf);

        SetMaterialMessage in = new SetMaterialMessage();
        in.fromBytes(buf);

        assertEquals(35, in.getBlockId());
        assertEquals(14, in.getMeta());
    }
}
