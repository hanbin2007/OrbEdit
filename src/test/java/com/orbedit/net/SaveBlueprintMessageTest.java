package com.orbedit.net;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class SaveBlueprintMessageTest {
    @Test
    public void roundTrip_preservesName() {
        SaveBlueprintMessage out = new SaveBlueprintMessage("my castle");
        ByteBuf buf = Unpooled.buffer();
        out.toBytes(buf);

        SaveBlueprintMessage in = new SaveBlueprintMessage();
        in.fromBytes(buf);

        assertEquals("my castle", in.getName());
    }
}
