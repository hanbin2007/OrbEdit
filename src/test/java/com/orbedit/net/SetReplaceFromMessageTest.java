package com.orbedit.net;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class SetReplaceFromMessageTest {
    @Test
    public void roundTrip_preservesFromId() {
        SetReplaceFromMessage out = new SetReplaceFromMessage(12);
        ByteBuf buf = Unpooled.buffer();
        out.toBytes(buf);

        SetReplaceFromMessage in = new SetReplaceFromMessage();
        in.fromBytes(buf);

        assertEquals(12, in.getFromId());
    }
}
