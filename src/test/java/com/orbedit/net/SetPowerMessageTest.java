package com.orbedit.net;

import com.orbedit.core.Power;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class SetPowerMessageTest {
    @Test
    public void roundTrip_preservesPowerOrdinal() {
        SetPowerMessage out = new SetPowerMessage(Power.COPY);
        ByteBuf buf = Unpooled.buffer();
        out.toBytes(buf);

        SetPowerMessage in = new SetPowerMessage();
        in.fromBytes(buf);

        assertEquals(Power.COPY.ordinal(), in.getPowerOrdinal());
    }
}
