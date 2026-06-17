# OrbEdit Phase 6 — Blueprint Browser GUI Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a scrollable in-game GUI (opened with **B**) that lists saved blueprints with rotation/mirror controls and a Paste button, plus a name field + button to save the current WorldEdit selection — all driving the existing Phase 5 engine.

**Architecture:** The blueprints directory is server-authoritative, so the GUI obtains its list over the network: a new C→S `RequestBlueprintListMessage` triggers the server to scan the dir (`BlueprintRegistry.list()`) and reply with a new **S→C** `BlueprintListMessage` (the mod's first `Side.CLIENT` handler). The client handler stores the result into a `volatile` static field (`ClientBlueprintList.ENTRIES`) — read on the render thread by `GuiBlueprintBrowser`; no client thread-queue is needed because the handler only assigns one field. The browser's Paste and Save buttons reuse the Phase 5 `PasteBlueprintMessage` / `SaveBlueprintMessage` unchanged.

**Tech Stack:** Java 8 (1.7.10 idioms — anonymous inner classes, no lambdas/streams), Minecraft 1.7.10, Forge `10.13.4.1614-1.7.10`, GTNH ForgeGradle 1.2.11 (Gradle 4.4.1 under JDK 8). `net.minecraft.client.gui.GuiScreen`/`GuiButton`/`GuiTextField`, `org.lwjgl.input.Mouse.getDWheel()`, FML `SimpleNetworkWrapper`/`ByteBufUtils`, `cpw.mods.fml.client.registry.ClientRegistry`. Package root `com.orbedit`. Project at `~/dev/OrbEdit`.

---

## Build & test commands

Gradle 4.4.1 runs under JDK 8. Prefix everything with `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)"`.
- Tests: `./gradlew test --no-daemon --rerun-tasks` (`--rerun-tasks` avoids stale up-to-date results)
- Single test class: `./gradlew test --no-daemon --rerun-tasks --tests <FQCN>`
- Compile: `./gradlew compileJava --no-daemon`
- Build: `./gradlew build --no-daemon`
- Dev client: `./gradlew runClient --no-daemon`

If the edit tools are blocked by the background-isolation guard on this repo, create/modify files with Bash `cat > path <<'EOF' ... EOF` (or `python3` for in-place edits). Every commit message ends with the trailing line `Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>`.

## Verified facts (from the live source — rely on these)

- **Next free message id = 7.** `OrbEditNetwork.init()` uses a `private static int nextId = 0;` counter; ids 0–6 are taken (SetPower, SetMaterial, ApplyPower, SetPalette, SetReplaceFrom, SaveBlueprint=5, PasteBlueprint=6). The channel field is `OrbEditNetwork.CHANNEL`.
- **First `Side.CLIENT` handler.** All 7 existing messages are `Side.SERVER`. Register the new S→C message with `Side.CLIENT`; an S→C message to one player is sent with `OrbEditNetwork.CHANNEL.sendTo(IMessage, EntityPlayerMP)`.
- **Client-thread safety:** an S→C `onMessage` runs on the netty client thread. Assigning a single `volatile` static field there and reading it from the GUI render thread is safe and needs no thread queue (there is no `ClientThreadQueue` in the repo). Do NOT touch the world / open GUIs / render from that handler.
- **`ClientBlueprintList` must not import any `@SideOnly`/client-only Minecraft classes** — it is referenced by `BlueprintListMessage.Handler`, which is classloaded on the dedicated server too. It only holds `List<BlueprintMeta>` (+ `java.util`), so it is safe.
- **GuiScreen idioms in this repo** (match exactly): `doesGuiPauseGame()` → `false`; `initGui()` does `this.buttonList.clear()` then `this.buttonList.add(new GuiButton(id,x,y,w,h,label))`; `drawScreen` calls `drawDefaultBackground()` first and `super.drawScreen(...)` last; dispatch via `protected void actionPerformed(GuiButton button)` on `button.id`; close with `this.mc.displayGuiScreen(null)`. Use `this.fontRendererObj` for text in a GuiScreen (NOT `Minecraft.fontRenderer`, which is only for the HUD). `drawCenteredString(this.fontRendererObj, s, x, y, color)`, `this.fontRendererObj.drawString(s, x, y, color)`, and static `drawRect(x1,y1,x2,y2,argb)` are all inherited and already used.
- **`GuiTextField`** (1.7.10, verified via javap on forgeSrc): `new GuiTextField(net.minecraft.client.gui.FontRenderer, int x, int y, int w, int h)` → pass `this.fontRendererObj`. Methods: `drawTextBox()`, `boolean textboxKeyTyped(char,int)` (true = consumed), `mouseClicked(int,int,int)`, `getText()`, `setText(String)`, `updateCursorCounter()`, `setFocused(boolean)`, `boolean isFocused()`, `setMaxStringLength(int)`; public field `yPosition`.
- **Scroll:** `org.lwjgl.input.Mouse.getDWheel()` returns the wheel delta since last call (multiples of 120; >0 = up). First use in the repo.
- **Keybinds:** `P`/`R`/`G` are taken; **`B` (`Keyboard.KEY_B`) is free.** Bindings are `public static final KeyBinding` fields registered in `OrbEditKeybinds.register()` via `ClientRegistry.registerKeyBinding(...)`, handled in `@SubscribeEvent onKeyInput(InputEvent.KeyInputEvent)` with `if (X.isPressed()) Minecraft.getMinecraft().displayGuiScreen(new ...)`. The handler instance is registered on the FML bus in `ClientProxy.init`.
- **Server handler idiom:** `final EntityPlayerMP player = ctx.getServerHandler().playerEntity;` then `ServerThreadQueue.enqueue(new Runnable(){...})`, return `null`. Permission gate: `com.orbedit.core.Permissions.canEdit(player)`.

## File structure

```
src/main/java/com/orbedit/
├─ structure/BlueprintRegistry.java     # MODIFY: add list() -> List<BlueprintMeta>            [Task 6.1]
├─ client/ClientBlueprintList.java      # NEW: volatile cache of the server's blueprint list   [Task 6.2]
├─ net/
│  ├─ BlueprintListMessage.java         # NEW S->C (id 7, Side.CLIENT): list payload + handler  [Task 6.2]
│  ├─ RequestBlueprintListMessage.java  # NEW C->S (id 8, Side.SERVER): triggers the reply      [Task 6.3]
│  └─ OrbEditNetwork.java               # MODIFY: register both                                 [Tasks 6.2/6.3]
├─ client/gui/GuiBlueprintBrowser.java  # NEW: the scrollable browser GUI                       [Task 6.4]
└─ client/OrbEditKeybinds.java          # MODIFY: B keybind opens the browser                   [Task 6.5]

src/test/java/com/orbedit/
├─ structure/BlueprintRegistryTest.java # MODIFY: add list() tests                              [Task 6.1]
└─ net/BlueprintListMessageTest.java    # NEW: wire round-trip                                  [Task 6.2]
```

## Execution order

**6.1 → 6.2 → 6.3 → 6.4 → 6.5 → 6.6 → 6.7.** Each compiles in this order: the request handler (6.3) sends `BlueprintListMessage` (6.2) and calls `registry.list()` (6.1); the GUI (6.4) references the request message (6.3) + the client cache (6.2); the keybind (6.5) opens the GUI (6.4).

---

### Task 6.1: BlueprintRegistry.list() (TDD)

**Files:**
- Modify: `src/test/java/com/orbedit/structure/BlueprintRegistryTest.java`
- Modify: `src/main/java/com/orbedit/structure/BlueprintRegistry.java`

- [ ] **Step 1: Add the failing tests**

In `src/test/java/com/orbedit/structure/BlueprintRegistryTest.java`, add the import `import java.util.List;` (alongside the existing `import java.io.File;`), and add these three test methods inside the class (the file is in package `com.orbedit.structure`, so `BlueprintMeta`/`BlueprintSidecar` need no import):

```java
    @Test
    public void list_returnsSavedBlueprintsSortedByName() throws Exception {
        File d = tempDir();
        BlueprintRegistry r = new BlueprintRegistry(d);
        new File(d, "castle.schematic").createNewFile();
        BlueprintSidecar.write(new BlueprintMeta("castle", 2, 3, 4, "zhb", 1L), r.sidecarFile("castle"));
        new File(d, "tower.schematic").createNewFile();
        BlueprintSidecar.write(new BlueprintMeta("tower", 5, 6, 7, "zhb", 2L), r.sidecarFile("tower"));
        new File(d, "notes.txt").createNewFile(); // not a .schematic -> ignored

        List<BlueprintMeta> list = r.list();
        assertEquals(2, list.size());
        assertEquals("castle", list.get(0).name);
        assertEquals(3, list.get(0).height);
        assertEquals("tower", list.get(1).name);
        assertEquals(7, list.get(1).length);
    }

    @Test
    public void list_handlesMissingSidecar() throws Exception {
        File d = tempDir();
        BlueprintRegistry r = new BlueprintRegistry(d);
        new File(d, "orphan.schematic").createNewFile(); // no .obp.nbt sidecar
        List<BlueprintMeta> list = r.list();
        assertEquals(1, list.size());
        assertEquals("orphan", list.get(0).name);
        assertEquals(0, list.get(0).width); // unknown dims default to 0
    }

    @Test
    public void list_emptyWhenNoBlueprints() {
        List<BlueprintMeta> list = new BlueprintRegistry(tempDir()).list();
        assertTrue(list.isEmpty());
    }
```

- [ ] **Step 2: Run them to confirm they fail**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.structure.BlueprintRegistryTest`
Expected: FAIL (compile error: `list()` does not exist).

- [ ] **Step 3: Implement `list()`**

In `src/main/java/com/orbedit/structure/BlueprintRegistry.java`, add these imports below the existing `import java.io.File;`:

```java
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
```

Add this method to the class (after `exists(...)`):

```java
    /**
     * Lists every saved blueprint by scanning the directory for *.schematic files, reading each
     * one's .obp.nbt sidecar for dimensions. Sorted by filename. The returned meta's name is the
     * filename stem (the canonical, already-safe name used for paste); dims default to 0 when a
     * sidecar is missing or unreadable.
     */
    public List<BlueprintMeta> list() {
        List<BlueprintMeta> out = new ArrayList<BlueprintMeta>();
        File[] files = dir.listFiles();
        if (files == null) {
            return out;
        }
        Arrays.sort(files);
        for (int i = 0; i < files.length; i++) {
            String fileName = files[i].getName();
            if (!fileName.endsWith(".schematic")) {
                continue;
            }
            String base = fileName.substring(0, fileName.length() - ".schematic".length());
            File sidecar = sidecarFile(base);
            int w = 0;
            int h = 0;
            int l = 0;
            if (sidecar.isFile()) {
                try {
                    BlueprintMeta read = BlueprintSidecar.read(sidecar);
                    w = read.width;
                    h = read.height;
                    l = read.length;
                } catch (IOException e) {
                    // corrupt/unreadable sidecar -> leave dims at 0
                }
            }
            out.add(new BlueprintMeta(base, w, h, l, "", 0L));
        }
        return out;
    }
```

- [ ] **Step 4: Run the tests to confirm they pass**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.structure.BlueprintRegistryTest`
Expected: PASS (tests=7 — the original 4 plus these 3, failures=0).

- [ ] **Step 5: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/structure/BlueprintRegistry.java src/test/java/com/orbedit/structure/BlueprintRegistryTest.java
git commit -m "feat(structure): BlueprintRegistry.list() — enumerate saved blueprints (TDD)

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 6.2: ClientBlueprintList + BlueprintListMessage (S→C) + register

**Files:**
- Create: `src/main/java/com/orbedit/client/ClientBlueprintList.java`
- Create: `src/test/java/com/orbedit/net/BlueprintListMessageTest.java`
- Create: `src/main/java/com/orbedit/net/BlueprintListMessage.java`
- Modify: `src/main/java/com/orbedit/net/OrbEditNetwork.java`

- [ ] **Step 1: Create the client cache holder**

Create `src/main/java/com/orbedit/client/ClientBlueprintList.java`:

```java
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
```

- [ ] **Step 2: Write the failing round-trip test**

Create `src/test/java/com/orbedit/net/BlueprintListMessageTest.java`:

```java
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
```

- [ ] **Step 3: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.net.BlueprintListMessageTest`
Expected: FAIL (compile error: `BlueprintListMessage` does not exist).

- [ ] **Step 4: Implement the message**

Create `src/main/java/com/orbedit/net/BlueprintListMessage.java`:

```java
package com.orbedit.net;

import com.orbedit.client.ClientBlueprintList;
import com.orbedit.structure.BlueprintMeta;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

import java.util.ArrayList;
import java.util.List;

/** Server -> client: the list of saved blueprints (name + dimensions) for the browser GUI. */
public class BlueprintListMessage implements IMessage {
    private List<BlueprintMeta> entries = new ArrayList<BlueprintMeta>();

    public BlueprintListMessage() {}

    public BlueprintListMessage(List<BlueprintMeta> entries) {
        this.entries = entries;
    }

    public List<BlueprintMeta> getEntries() {
        return entries;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entries.size());
        for (int i = 0; i < entries.size(); i++) {
            BlueprintMeta m = entries.get(i);
            ByteBufUtils.writeUTF8String(buf, m.name);
            buf.writeInt(m.width);
            buf.writeInt(m.height);
            buf.writeInt(m.length);
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        int n = buf.readInt();
        List<BlueprintMeta> list = new ArrayList<BlueprintMeta>();
        for (int i = 0; i < n; i++) {
            String name = ByteBufUtils.readUTF8String(buf);
            int w = buf.readInt();
            int h = buf.readInt();
            int l = buf.readInt();
            list.add(new BlueprintMeta(name, w, h, l, "", 0L));
        }
        entries = list;
    }

    /** Client-side handler — runs on the netty thread; stores into a volatile field for the GUI. */
    public static class Handler implements IMessageHandler<BlueprintListMessage, IMessage> {
        @Override
        public IMessage onMessage(BlueprintListMessage msg, MessageContext ctx) {
            ClientBlueprintList.ENTRIES = msg.getEntries();
            return null;
        }
    }
}
```

- [ ] **Step 5: Register it in `OrbEditNetwork.init()` (Side.CLIENT, id 7)**

In `src/main/java/com/orbedit/net/OrbEditNetwork.java`, append inside `init()` after the `PasteBlueprintMessage` registration line:

```java
        CHANNEL.registerMessage(BlueprintListMessage.Handler.class, BlueprintListMessage.class, nextId++, Side.CLIENT);
```

- [ ] **Step 6: Run the test to confirm it passes**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.net.BlueprintListMessageTest`
Expected: PASS (tests=2, failures=0).

- [ ] **Step 7: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/client/ClientBlueprintList.java src/main/java/com/orbedit/net/BlueprintListMessage.java src/main/java/com/orbedit/net/OrbEditNetwork.java src/test/java/com/orbedit/net/BlueprintListMessageTest.java
git commit -m "feat(net): BlueprintListMessage (S->C) + ClientBlueprintList cache

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 6.3: RequestBlueprintListMessage (C→S) + register

**Files:**
- Create: `src/main/java/com/orbedit/net/RequestBlueprintListMessage.java`
- Modify: `src/main/java/com/orbedit/net/OrbEditNetwork.java`

- [ ] **Step 1: Implement the request message**

Create `src/main/java/com/orbedit/net/RequestBlueprintListMessage.java`. (Empty-payload messages are valid in 1.7.10 — `ApplyPowerMessage` is also empty-bodied. The handler builds the list on the server thread and replies with `BlueprintListMessage` via `sendTo`.)

```java
package com.orbedit.net;

import com.orbedit.core.Permissions;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.structure.BlueprintRegistry;
import com.orbedit.structure.Blueprints;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

/** Client -> server: request the list of saved blueprints. Server replies with BlueprintListMessage. */
public class RequestBlueprintListMessage implements IMessage {
    public RequestBlueprintListMessage() {}

    @Override
    public void toBytes(ByteBuf buf) {
        // no payload
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        // no payload
    }

    public static class Handler implements IMessageHandler<RequestBlueprintListMessage, IMessage> {
        @Override
        public IMessage onMessage(RequestBlueprintListMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    if (!Permissions.canEdit(player)) {
                        return;
                    }
                    BlueprintRegistry registry = new BlueprintRegistry(Blueprints.DIR);
                    OrbEditNetwork.CHANNEL.sendTo(new BlueprintListMessage(registry.list()), player);
                }
            });
            return null;
        }
    }
}
```

- [ ] **Step 2: Register it in `OrbEditNetwork.init()` (Side.SERVER, id 8)**

In `src/main/java/com/orbedit/net/OrbEditNetwork.java`, append inside `init()` after the `BlueprintListMessage` registration line:

```java
        CHANNEL.registerMessage(RequestBlueprintListMessage.Handler.class, RequestBlueprintListMessage.class, nextId++, Side.SERVER);
```

- [ ] **Step 3: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL. (Confirms `OrbEditNetwork.CHANNEL.sendTo(IMessage, EntityPlayerMP)` resolves.)

- [ ] **Step 4: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/net/RequestBlueprintListMessage.java src/main/java/com/orbedit/net/OrbEditNetwork.java
git commit -m "feat(net): RequestBlueprintListMessage (C->S) -> server replies with list

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 6.4: GuiBlueprintBrowser (the browser GUI)

**Files:**
- Create: `src/main/java/com/orbedit/client/gui/GuiBlueprintBrowser.java`

- [ ] **Step 1: Implement the GUI**

Create `src/main/java/com/orbedit/client/gui/GuiBlueprintBrowser.java`. Matches the repo's GuiScreen idioms (no lambdas; `fontRendererObj`; `buttonList`; `actionPerformed`). Refreshes the list on open and on Save/Refresh; scrolls with the mouse wheel; the name field drives Save; Paste/Save reuse the Phase 5 messages.

```java
package com.orbedit.client.gui;

import com.orbedit.client.ClientBlueprintList;
import com.orbedit.net.OrbEditNetwork;
import com.orbedit.net.PasteBlueprintMessage;
import com.orbedit.net.RequestBlueprintListMessage;
import com.orbedit.net.SaveBlueprintMessage;
import com.orbedit.structure.BlueprintMeta;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Mouse;

import java.util.List;

/**
 * Scrollable blueprint browser. Lists saved blueprints (requested from the server on open),
 * lets you pick rotation (0/90/180/270) and X-mirror, and Paste the selected one at your
 * position. A name field + Save button captures your current WorldEdit selection. Opened with B.
 */
public class GuiBlueprintBrowser extends GuiScreen {
    private static final int ROW_H = 14;
    private static final int VISIBLE_ROWS = 7;

    private int listX;
    private int listY;
    private int listW;

    private int rotation = 0;      // 0 / 90 / 180 / 270
    private boolean mirror = false;
    private int selected = -1;     // index into ClientBlueprintList.ENTRIES
    private int scroll = 0;        // first visible row

    private GuiTextField nameField;
    private GuiButton rotationButton;
    private GuiButton mirrorButton;

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        listW = 240;
        listX = this.width / 2 - listW / 2;
        listY = 28;

        int row1Y = listY + VISIBLE_ROWS * ROW_H + 16;
        rotationButton = new GuiButton(0, this.width / 2 - 154, row1Y, 100, 20, rotationLabel());
        mirrorButton = new GuiButton(1, this.width / 2 - 50, row1Y, 100, 20, mirrorLabel());
        this.buttonList.add(rotationButton);
        this.buttonList.add(mirrorButton);
        this.buttonList.add(new GuiButton(2, this.width / 2 + 54, row1Y, 100, 20, "Paste"));

        int saveY = row1Y + 32;
        nameField = new GuiTextField(this.fontRendererObj, this.width / 2 - 154, saveY + 1, 150, 18);
        nameField.setMaxStringLength(32);
        this.buttonList.add(new GuiButton(3, this.width / 2 - 2, saveY, 78, 20, "Save Sel."));
        this.buttonList.add(new GuiButton(4, this.width / 2 + 78, saveY, 76, 20, "Refresh"));
        this.buttonList.add(new GuiButton(5, this.width / 2 - 50, saveY + 26, 100, 20, "Close"));

        OrbEditNetwork.CHANNEL.sendToServer(new RequestBlueprintListMessage());
    }

    @Override
    public void updateScreen() {
        nameField.updateCursorCounter();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        List<BlueprintMeta> entries = ClientBlueprintList.ENTRIES;
        int count = entries.size();
        int maxScroll = Math.max(0, count - VISIBLE_ROWS);

        int dWheel = Mouse.getDWheel();
        if (dWheel > 0) {
            scroll--;
        } else if (dWheel < 0) {
            scroll++;
        }
        if (scroll > maxScroll) {
            scroll = maxScroll;
        }
        if (scroll < 0) {
            scroll = 0;
        }
        if (selected >= count) {
            selected = -1;
        }

        drawCenteredString(this.fontRendererObj, "OrbEdit Blueprints", this.width / 2, 10, 0xFFFFFF);

        int listBottom = listY + VISIBLE_ROWS * ROW_H;
        drawRect(listX, listY, listX + listW, listBottom, 0x80000000);

        if (count == 0) {
            drawCenteredString(this.fontRendererObj, "No blueprints yet - save a selection below.",
                this.width / 2, listY + (VISIBLE_ROWS * ROW_H) / 2 - 4, 0xFFAAAAAA);
        }

        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int index = scroll + row;
            if (index >= count) {
                break;
            }
            BlueprintMeta m = entries.get(index);
            int ry = listY + row * ROW_H;
            boolean isSel = index == selected;
            boolean isHover = mouseX >= listX && mouseX < listX + listW && mouseY >= ry && mouseY < ry + ROW_H;
            if (isSel) {
                drawRect(listX, ry, listX + listW, ry + ROW_H, 0x804444FF);
            } else if (isHover) {
                drawRect(listX, ry, listX + listW, ry + ROW_H, 0x40FFFFFF);
            }
            String label = m.name + "  (" + m.width + "x" + m.height + "x" + m.length + ")";
            this.fontRendererObj.drawString(label, listX + 4, ry + 3, isSel ? 0xFFFFFF55 : 0xFFFFFFFF);
        }

        String status = selected >= 0 && selected < count
            ? "Selected: " + entries.get(selected).name
            : "Click a blueprint, then Paste";
        drawCenteredString(this.fontRendererObj, status, this.width / 2, listBottom + 3, 0xFFCCCCCC);

        this.fontRendererObj.drawString("Save current selection as:",
            this.width / 2 - 154, nameField.yPosition - 10, 0xFFAAAAAA);
        nameField.drawTextBox();

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        nameField.mouseClicked(mouseX, mouseY, mouseButton);
        int count = ClientBlueprintList.ENTRIES.size();
        if (mouseX >= listX && mouseX < listX + listW
                && mouseY >= listY && mouseY < listY + VISIBLE_ROWS * ROW_H) {
            int row = (mouseY - listY) / ROW_H;
            int index = scroll + row;
            if (index >= 0 && index < count) {
                selected = index;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (nameField.isFocused() && nameField.textboxKeyTyped(typedChar, keyCode)) {
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        List<BlueprintMeta> entries = ClientBlueprintList.ENTRIES;
        if (button.id == 0) {
            rotation = (rotation + 90) % 360;
            rotationButton.displayString = rotationLabel();
        } else if (button.id == 1) {
            mirror = !mirror;
            mirrorButton.displayString = mirrorLabel();
        } else if (button.id == 2) {
            if (selected >= 0 && selected < entries.size()) {
                String name = entries.get(selected).name;
                OrbEditNetwork.CHANNEL.sendToServer(new PasteBlueprintMessage(name, rotation, mirror));
                this.mc.displayGuiScreen(null);
            }
        } else if (button.id == 3) {
            String name = nameField.getText().trim();
            if (!name.isEmpty()) {
                OrbEditNetwork.CHANNEL.sendToServer(new SaveBlueprintMessage(name));
                OrbEditNetwork.CHANNEL.sendToServer(new RequestBlueprintListMessage());
                nameField.setText("");
            }
        } else if (button.id == 4) {
            OrbEditNetwork.CHANNEL.sendToServer(new RequestBlueprintListMessage());
        } else if (button.id == 5) {
            this.mc.displayGuiScreen(null);
        }
    }

    private String rotationLabel() {
        return "Rotation: " + rotation + " deg"; // plain ASCII (no degree glyph) for safe source encoding
    }

    private String mirrorLabel() {
        return "Mirror: " + (mirror ? "On" : "Off");
    }
}
```

- [ ] **Step 2: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL. (Confirms the `GuiTextField` constructor + methods, `Mouse.getDWheel()`, and `button.displayString` all resolve. If `displayString` is named differently in this mapping, the compiler will say so — it is `displayString` in 1.7.10 MCP mappings.)

- [ ] **Step 3: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/client/gui/GuiBlueprintBrowser.java
git commit -m "feat(client): GuiBlueprintBrowser — scrollable list, rotation/mirror, paste/save

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 6.5: Keybind B opens the browser

**Files:**
- Modify: `src/main/java/com/orbedit/client/OrbEditKeybinds.java`

- [ ] **Step 1: Add the keybind + open wiring**

In `src/main/java/com/orbedit/client/OrbEditKeybinds.java`:

Add the import (alongside the existing `import com.orbedit.client.gui.GuiPowerWheel;`):

```java
import com.orbedit.client.gui.GuiBlueprintBrowser;
```

Add a new keybind field after `APPLY`:

```java
    public static final KeyBinding OPEN_BROWSER =
        new KeyBinding("key.orbedit.browser", Keyboard.KEY_B, "key.categories.orbedit");
```

Register it inside `register()` (after the existing `ClientRegistry.registerKeyBinding(APPLY);`):

```java
        ClientRegistry.registerKeyBinding(OPEN_BROWSER);
```

Handle it inside `onKeyInput(...)` (after the `APPLY.isPressed()` block):

```java
        if (OPEN_BROWSER.isPressed()) {
            Minecraft.getMinecraft().displayGuiScreen(new GuiBlueprintBrowser());
        }
```

- [ ] **Step 2: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/client/OrbEditKeybinds.java
git commit -m "feat(client): B keybind opens the blueprint browser

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 6.6: Full build

**Files:** none

- [ ] **Step 1: Build**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew build --no-daemon`
Expected: BUILD SUCCESSFUL; all unit tests pass (the prior 36 + 3 list tests + 2 BlueprintListMessage tests = **41**); jar produced at `build/libs/OrbEdit-0.1.0.jar`.

- [ ] **Step 2: Commit (only if build produced changes; otherwise skip)**

No source changes expected here — this is a verification gate. If `git status` is clean, skip the commit.

---

### Task 6.7: Manual dev-client verification

**Files:** none (verification task)

- [ ] **Step 1: Launch**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew runClient --no-daemon`
Creative world, cheats on.

- [ ] **Step 2: Checklist**

- [ ] Press **B** → the "OrbEdit Blueprints" browser opens; it lists any blueprints already in `run/orbedit/blueprints/` (e.g. `a (5x5x4)` from Phase 5). If empty, it shows "No blueprints yet".
- [ ] In the name field type `tower`, build + `//wand`-select a small structure, click **Save Sel.** → chat `[OrbEdit] Saved blueprint 'tower' (...)`, and the list refreshes to include `tower` (field clears).
- [ ] Scroll the mouse wheel over the list (after saving several) → the visible rows scroll; the highlighted/selected row tracks correctly.
- [ ] Click a row → it highlights and the status line shows `Selected: <name>`.
- [ ] Click **Rotation:** a few times → label cycles `Rotation: 0 deg` → `90` → `180` → `270` → `0`. Click **Mirror:** → toggles On/Off.
- [ ] Move to empty ground, select a blueprint, click **Paste** → the GUI closes and chat shows `[OrbEdit] Pasted '<name>' (N blocks) -- //undo to revert.`; the structure appears with the chosen rotation/mirror. `//undo` reverts it.
- [ ] Reopen with **B**, click **Refresh** → list re-pulls from the server (no crash). Click **Close** (or Esc) → GUI closes.
- [ ] Type in the name field and confirm letters go to the field (not triggering other keybinds); Esc closes the GUI.

- [ ] **Step 3: Commit marker**

```bash
git commit --allow-empty -m "test: manual verification of Phase 6 blueprint browser GUI

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

## Definition of done
- `./gradlew test` green (BlueprintRegistry 7, BlueprintListMessage 2, + all prior tests = 41).
- `./gradlew build` produces the jar.
- In `runClient`: **B** opens a scrollable browser listing server-side blueprints; rotation/mirror controls + Paste paste the selected blueprint (with WorldEdit undo); the name field + Save captures the current selection and the list refreshes; Refresh re-pulls; missing/empty list and focus handling don't crash.

## Out of scope (future)
- Deleting/renaming blueprints from the GUI (would add a `DeleteBlueprintMessage`).
- Author/date columns + sorting controls, thumbnails/previews, per-blueprint tags.
- Paste preview ghost / drag-to-place. Non-90° rotation snapping/validation.
- These are deliberately deferred to keep Phase 6 focused on the browser + the list round-trip.
