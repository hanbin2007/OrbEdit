package com.orbedit.net;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PasteBlueprintMessageTest {
    @Test
    public void roundTrip_preservesNameRotationMirror() {
        PasteBlueprintMessage out = new PasteBlueprintMessage("castle", 90, true);
        ByteBuf buf = Unpooled.buffer();
        out.toBytes(buf);

        PasteBlueprintMessage in = new PasteBlueprintMessage();
        in.fromBytes(buf);

        assertEquals("castle", in.getName());
        assertEquals(90, in.getRotation());
        assertTrue(in.isMirror());
    }
}
