package com.orbedit.client;

import com.orbedit.structure.BlueprintMeta;

import java.util.Collections;
import java.util.List;

/**
 * Client-side cache of the server's blueprint list, populated by BlueprintListMessage's handler.
 * The field is volatile: it is written on the netty client thread (in the message handler) and
 * read on the client main/render thread (in GuiBlueprintBrowser). Holds only plain data types
 * (no client-only Minecraft classes) so it is safe to classload on a dedicated server too.
 */
public final class ClientBlueprintList {
    public static volatile List<BlueprintMeta> ENTRIES = Collections.emptyList();

    private ClientBlueprintList() {}
}
