package com.orbedit.net;

import com.orbedit.OrbEdit;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;

/** OrbEdit's client->server message channel. Initialize once in preInit (both sides). */
public final class OrbEditNetwork {
    public static final SimpleNetworkWrapper CHANNEL =
        NetworkRegistry.INSTANCE.newSimpleChannel(OrbEdit.MODID);

    private static int nextId = 0;

    private OrbEditNetwork() {}

    /** Registers all messages. */
    public static void init() {
        CHANNEL.registerMessage(SetPowerMessage.Handler.class, SetPowerMessage.class, nextId++, Side.SERVER);
        CHANNEL.registerMessage(SetMaterialMessage.Handler.class, SetMaterialMessage.class, nextId++, Side.SERVER);
        CHANNEL.registerMessage(ApplyPowerMessage.Handler.class, ApplyPowerMessage.class, nextId++, Side.SERVER);
        CHANNEL.registerMessage(SetPaletteMessage.Handler.class, SetPaletteMessage.class, nextId++, Side.SERVER);
        CHANNEL.registerMessage(SetReplaceFromMessage.Handler.class, SetReplaceFromMessage.class, nextId++, Side.SERVER);
        CHANNEL.registerMessage(SaveBlueprintMessage.Handler.class, SaveBlueprintMessage.class, nextId++, Side.SERVER);
        CHANNEL.registerMessage(PasteBlueprintMessage.Handler.class, PasteBlueprintMessage.class, nextId++, Side.SERVER);
        CHANNEL.registerMessage(BlueprintListMessage.Handler.class, BlueprintListMessage.class, nextId++, Side.CLIENT);
        CHANNEL.registerMessage(RequestBlueprintListMessage.Handler.class, RequestBlueprintListMessage.class, nextId++, Side.SERVER);
        CHANNEL.registerMessage(DeleteBlueprintMessage.Handler.class, DeleteBlueprintMessage.class, nextId++, Side.SERVER);
    }
}
