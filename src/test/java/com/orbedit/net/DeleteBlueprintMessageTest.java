package com.orbedit.net;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class DeleteBlueprintMessageTest {
    @Test
    public void roundTrip_preservesName() {
        DeleteBlueprintMessage out = new DeleteBlueprintMessage("my castle");
        ByteBuf buf = Unpooled.buffer();
        out.toBytes(buf);

        DeleteBlueprintMessage in = new DeleteBlueprintMessage();
        in.fromBytes(buf);

        assertEquals("my castle", in.getName());
    }
}
