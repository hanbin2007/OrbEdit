package com.orbedit.net;

import com.orbedit.core.Palette;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SetPaletteMessageTest {
    @Test
    public void roundTrip_preservesSlots() {
        Palette src = new Palette();
        src.setSlot(0, 1, 0, 3);
        src.setSlot(5, 35, 14, 2);

        SetPaletteMessage out = new SetPaletteMessage(src);
        ByteBuf buf = Unpooled.buffer();
        out.toBytes(buf);

        SetPaletteMessage in = new SetPaletteMessage();
        in.fromBytes(buf);

        Palette dst = new Palette();
        in.applyTo(dst);

        assertEquals(1, dst.slotId(0));
        assertEquals(3, dst.slotWeight(0));
        assertEquals(35, dst.slotId(5));
        assertEquals(14, dst.slotMeta(5));
        assertEquals(2, dst.slotWeight(5));
        assertTrue(dst.isEmptySlot(1));
    }
}
