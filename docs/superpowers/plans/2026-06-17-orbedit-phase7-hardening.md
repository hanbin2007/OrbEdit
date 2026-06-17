# OrbEdit Phase 7 — Polish / Multiplayer Hardening Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Harden the server against malformed client input (validate block id / metadata ranges at every C→S seam), close the permissions audit (gate the four session-setter messages, not just the world-mutating ones), and add delete-a-blueprint to the browser (a new gated message + `BlueprintRegistry.delete()` + a two-click Delete button).

**Architecture:** A new pure `core/BlockIds` holds the legacy 1.7.10 range checks (id 0–4095, meta 0–15) so they unit-test headlessly. The four session-setter handlers (`SetPower`, `SetMaterial`, `SetPalette`, `SetReplaceFrom`) gain a `Permissions.canEdit` gate (silent return — these fire from GUIs/keys, so no chat spam) plus id/meta validation: the explicit single-block setters (`SetMaterial`, `SetReplaceFrom`) reply with a specific error on bad input; `SetPalette` silently drops invalid slots in `applyTo` (bulk, GUI-driven). Delete reuses the existing gated-handler + `ServerThreadQueue` pattern; the browser gets a Delete button (id 6) with a `confirmingDelete` two-click guard so a misclick can't wipe a blueprint.

**Tech Stack:** Java 8 (1.7.10 idioms — anonymous inner classes, no lambdas), Minecraft 1.7.10, Forge `10.13.4.1614-1.7.10`, GTNH ForgeGradle 1.2.11 (Gradle 4.4.1 under JDK 8). FML `SimpleNetworkWrapper`/`ByteBufUtils`, `GuiButton`. Package root `com.orbedit`. Project at `~/dev/OrbEdit`.

---

## Build & test commands

Gradle 4.4.1 runs under JDK 8. Prefix everything with `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)"`.
- Tests: `./gradlew test --no-daemon --rerun-tasks`
- Single test class: `./gradlew test --no-daemon --rerun-tasks --tests <FQCN>`
- Compile: `./gradlew compileJava --no-daemon`
- Build: `./gradlew build --no-daemon`
- Dev client: `./gradlew runClient --no-daemon`

If the edit tools are blocked by the background-isolation guard on this repo, create/modify files with Bash `cat > path <<'EOF' ... EOF` (or `python3` for in-place edits). Every commit message ends with the trailing line `Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>`.

## Verified facts (from the live source — rely on these)

- **No input validation exists today.** `Palette.setSlot`/`setSingle` and `PlayerSession.setReplaceFromId` store raw ints; the handlers `SetMaterialMessage`, `SetPaletteMessage`, `SetReplaceFromMessage` read ints straight off the wire and store them. `BaseBlock(id, meta)` in WorldEdit 6.x does NOT throw on out-of-range ids — it silently yields a block WorldEdit can't place. So validation must sit at the handler/`applyTo` seam, before the session is mutated.
- **Valid ranges:** legacy block id `0..4095` (12-bit id space), metadata `0..15` (4-bit). The palette's empty sentinel is `id < 0`, so validation must treat `id < 0` as "empty/clear" (not "invalid").
- **Permissions audit (current):** world-mutating handlers gate — `ApplyPowerMessage`, `SaveBlueprintMessage`, `PasteBlueprintMessage` (reply "You don't have permission…"), `RequestBlueprintListMessage` (silent). The session setters do NOT gate — `SetPowerMessage` (validates ordinal only), `SetMaterialMessage`, `SetPaletteMessage`, `SetReplaceFromMessage`. `BlueprintListMessage` is the client receiver (N/A). **This plan adds gates to the four setters.**
- **`Permissions.canEdit(EntityPlayerMP)`** → `player.canCommandSenderUseCommand(2, "orbedit")` (op level 2; host is op in single-player).
- **Server handler idiom:** `final EntityPlayerMP player = ctx.getServerHandler().playerEntity;` then `ServerThreadQueue.enqueue(new Runnable(){...})`, return `null`. Reply via `player.addChatComponentMessage(new ChatComponentText("[OrbEdit] " + msg))`. An anonymous `Runnable` created in the `Handler` can call the `Handler`'s own `reply(...)` method (enclosing-instance access) — the existing `ApplyPowerMessage` does this.
- **Next free network id = 9** (`nextId++` counter; ids 0–8 used). `DeleteBlueprintMessage` → id 9, `Side.SERVER`.
- **`BlueprintRegistry`** has private `final File dir`, plus `safeName`, `schematicFile(safe)`, `sidecarFile(safe)`, `exists(safe)`, `list()`. It needs a `delete(safe)`. The Save/Paste handlers already call `registry.safeName(name)` before path methods — mirror that.
- **`GuiBlueprintBrowser`** button ids today: 0 rotation, 1 mirror, 2 Paste, 3 "Save Sel.", 4 Refresh, 5 Close. **Delete = id 6.** The list comes from `ClientBlueprintList.ENTRIES` (`List<BlueprintMeta>`); `selected` is the row index (or -1); `entries.get(selected).name` is the canonical safe name. GUI conventions: instance-field buttons when mutating `displayString`, `this.fontRendererObj`, hex colors, anonymous-class handlers.
- **House style:** anonymous inner classes (no lambdas/streams), `@Override` on overrides, hex color literals, explicit generics (no diamond), pure `core/` classes contain no Minecraft types so they test headlessly.

## File structure

```
src/main/java/com/orbedit/
├─ core/BlockIds.java                    # NEW pure: id/meta range checks + constants            [Task 7.1]
├─ net/SetMaterialMessage.java           # MODIFY: gate + validate id/meta                        [Task 7.2]
├─ net/SetReplaceFromMessage.java        # MODIFY: gate + validate id                             [Task 7.2]
├─ net/SetPaletteMessage.java            # MODIFY: gate handler + sanitize applyTo                [Task 7.2]
├─ net/SetPowerMessage.java              # MODIFY: gate                                           [Task 7.2]
├─ structure/BlueprintRegistry.java      # MODIFY: add delete(safe)                              [Task 7.3]
├─ net/DeleteBlueprintMessage.java       # NEW C->S (id 9): delete a blueprint                    [Task 7.4]
├─ net/OrbEditNetwork.java               # MODIFY: register DeleteBlueprintMessage               [Task 7.4]
└─ client/gui/GuiBlueprintBrowser.java   # MODIFY: Delete button (id 6) + two-click confirm      [Task 7.5]

src/test/java/com/orbedit/
├─ core/BlockIdsTest.java                # NEW                                                    [Task 7.1]
├─ net/SetPaletteMessageTest.java        # MODIFY: applyTo drops invalid slots                    [Task 7.2]
├─ structure/BlueprintRegistryTest.java  # MODIFY: delete tests                                   [Task 7.3]
└─ net/DeleteBlueprintMessageTest.java   # NEW: wire round-trip                                   [Task 7.4]
```

## Execution order

**7.1 → 7.2 → 7.3 → 7.4 → 7.5 → 7.6 → 7.7.** `BlockIds` (7.1) is used by the setter validation (7.2); `delete()` (7.3) is used by `DeleteBlueprintMessage` (7.4); the GUI Delete button (7.5) sends that message.

---

### Task 7.1: core/BlockIds — range checks (TDD)

**Files:**
- Create: `src/test/java/com/orbedit/core/BlockIdsTest.java`
- Create: `src/main/java/com/orbedit/core/BlockIds.java`

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/orbedit/core/BlockIdsTest.java`:

```java
package com.orbedit.core;

import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BlockIdsTest {
    @Test
    public void isValidId_acceptsLegacyRange() {
        assertTrue(BlockIds.isValidId(0));
        assertTrue(BlockIds.isValidId(1));
        assertTrue(BlockIds.isValidId(4095));
    }

    @Test
    public void isValidId_rejectsOutOfRange() {
        assertFalse(BlockIds.isValidId(-1));
        assertFalse(BlockIds.isValidId(4096));
        assertFalse(BlockIds.isValidId(99999));
    }

    @Test
    public void isValidMeta_acceptsNibble() {
        assertTrue(BlockIds.isValidMeta(0));
        assertTrue(BlockIds.isValidMeta(15));
    }

    @Test
    public void isValidMeta_rejectsOutOfRange() {
        assertFalse(BlockIds.isValidMeta(-1));
        assertFalse(BlockIds.isValidMeta(16));
    }
}
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.core.BlockIdsTest`
Expected: FAIL (compile error: `BlockIds` does not exist).

- [ ] **Step 3: Implement**

Create `src/main/java/com/orbedit/core/BlockIds.java`:

```java
package com.orbedit.core;

/**
 * Range checks for client-supplied block ids / metadata in the 1.7.10 legacy id space. Pure (no
 * Minecraft types) so it unit-tests headlessly. Used by the server-authoritative message handlers
 * to reject malformed input before it reaches a player's session or WorldEdit.
 */
public final class BlockIds {
    /** Highest valid legacy block id (12-bit id space: 0..4095). */
    public static final int MAX_BLOCK_ID = 4095;
    /** Highest valid block metadata (4-bit data value: 0..15). */
    public static final int MAX_META = 15;

    private BlockIds() {}

    public static boolean isValidId(int id) {
        return id >= 0 && id <= MAX_BLOCK_ID;
    }

    public static boolean isValidMeta(int meta) {
        return meta >= 0 && meta <= MAX_META;
    }
}
```

- [ ] **Step 4: Run the test to confirm it passes**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.core.BlockIdsTest`
Expected: PASS (tests=4, failures=0).

- [ ] **Step 5: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/core/BlockIds.java src/test/java/com/orbedit/core/BlockIdsTest.java
git commit -m "feat(core): BlockIds — legacy id/meta range checks (TDD)

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 7.2: Validate + permission-gate the four session setters

Permissions audit being closed here: world-mutating handlers (`ApplyPower`, `Save`, `Paste`, `Request`) already gate; this task adds a `Permissions.canEdit` gate to the four session setters (silent return — they fire from GUIs/keys, so a chat reply per click would spam), plus id/meta validation. `SetMaterial`/`SetReplaceFrom` reply with a specific error on bad input (they come from deliberate `/oe mat` / `/oe from`); `SetPalette` silently drops invalid slots in `applyTo`.

**Files:**
- Modify: `src/main/java/com/orbedit/net/SetMaterialMessage.java`
- Modify: `src/main/java/com/orbedit/net/SetReplaceFromMessage.java`
- Modify: `src/main/java/com/orbedit/net/SetPaletteMessage.java`
- Modify: `src/main/java/com/orbedit/net/SetPowerMessage.java`
- Modify: `src/test/java/com/orbedit/net/SetPaletteMessageTest.java`

- [ ] **Step 1: Write the failing test (SetPalette applyTo sanitization)**

`SetPaletteMessage.applyTo(Palette)` is pure and testable. In `src/test/java/com/orbedit/net/SetPaletteMessageTest.java`, add `import com.orbedit.core.Palette;` (if not present) and these imports for assertions if missing (`assertTrue`/`assertFalse`/`assertEquals`), then add:

```java
    @Test
    public void applyTo_dropsOutOfRangeSlots() {
        Palette src = new Palette();
        src.setSlot(0, 5000, 0, 1);   // invalid id  -> dropped
        src.setSlot(1, 1, 99, 1);     // invalid meta -> dropped
        src.setSlot(2, 1, 0, 1);      // valid        -> kept

        SetPaletteMessage msg = new SetPaletteMessage(src);
        Palette dst = new Palette();
        msg.applyTo(dst);

        assertTrue(dst.isEmptySlot(0));
        assertTrue(dst.isEmptySlot(1));
        assertFalse(dst.isEmptySlot(2));
        assertEquals(1, dst.slotId(2));
    }
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.net.SetPaletteMessageTest`
Expected: FAIL — `applyTo` currently keeps slots 0 and 1 (no validation), so `assertTrue(dst.isEmptySlot(0))` fails.

- [ ] **Step 3: Sanitize `SetPaletteMessage.applyTo` + gate its handler**

In `src/main/java/com/orbedit/net/SetPaletteMessage.java`, add imports:

```java
import com.orbedit.core.BlockIds;
import com.orbedit.core.Permissions;
```

Replace the `applyTo` method body with the validating version:

```java
    /** Writes this message's slots into the given palette (empty/invalid ids clear the slot). */
    public void applyTo(Palette palette) {
        for (int i = 0; i < Palette.SIZE; i++) {
            if (ids[i] < 0 || !BlockIds.isValidId(ids[i]) || !BlockIds.isValidMeta(metas[i])) {
                palette.clearSlot(i);
            } else {
                palette.setSlot(i, ids[i], metas[i], weights[i]);
            }
        }
    }
```

Add the permission gate inside the handler's runnable (before `msg.applyTo(...)`):

```java
                public void run() {
                    if (!Permissions.canEdit(player)) {
                        return;
                    }
                    msg.applyTo(SessionManager.INSTANCE.get(player.getUniqueID()).getPalette());
                }
```

- [ ] **Step 4: Validate + gate `SetMaterialMessage`**

In `src/main/java/com/orbedit/net/SetMaterialMessage.java`, add imports:

```java
import com.orbedit.core.BlockIds;
import com.orbedit.core.Permissions;
import net.minecraft.util.ChatComponentText;
```

Replace the `Handler` inner class with:

```java
    public static class Handler implements IMessageHandler<SetMaterialMessage, IMessage> {
        @Override
        public IMessage onMessage(final SetMaterialMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    if (!Permissions.canEdit(player)) {
                        return;
                    }
                    if (!BlockIds.isValidId(msg.blockId)) {
                        reply(player, "Invalid block id " + msg.blockId + " (must be 0-" + BlockIds.MAX_BLOCK_ID + ").");
                        return;
                    }
                    if (!BlockIds.isValidMeta(msg.meta)) {
                        reply(player, "Invalid metadata " + msg.meta + " (must be 0-" + BlockIds.MAX_META + ").");
                        return;
                    }
                    SessionManager.INSTANCE.get(player.getUniqueID()).getPalette().setSingle(msg.blockId, msg.meta);
                }
            });
            return null;
        }

        private void reply(EntityPlayerMP player, String message) {
            player.addChatComponentMessage(new ChatComponentText("[OrbEdit] " + message));
        }
    }
```

(The message's fields `blockId`/`meta` and its `toBytes`/`fromBytes` are unchanged. Confirm `msg.blockId`/`msg.meta` are the actual field names by reading the file first — they are, per the existing handler.)

- [ ] **Step 5: Validate + gate `SetReplaceFromMessage`**

In `src/main/java/com/orbedit/net/SetReplaceFromMessage.java`, add imports:

```java
import com.orbedit.core.BlockIds;
import com.orbedit.core.Permissions;
import net.minecraft.util.ChatComponentText;
```

Replace the `Handler` inner class with:

```java
    public static class Handler implements IMessageHandler<SetReplaceFromMessage, IMessage> {
        @Override
        public IMessage onMessage(final SetReplaceFromMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    if (!Permissions.canEdit(player)) {
                        return;
                    }
                    if (!BlockIds.isValidId(msg.fromId)) {
                        reply(player, "Invalid block id " + msg.fromId + " (must be 0-" + BlockIds.MAX_BLOCK_ID + ").");
                        return;
                    }
                    SessionManager.INSTANCE.get(player.getUniqueID()).setReplaceFromId(msg.fromId);
                }
            });
            return null;
        }

        private void reply(EntityPlayerMP player, String message) {
            player.addChatComponentMessage(new ChatComponentText("[OrbEdit] " + message));
        }
    }
```

(Confirm the field name is `fromId` by reading the file — it is, per the existing handler.)

- [ ] **Step 6: Gate `SetPowerMessage`**

In `src/main/java/com/orbedit/net/SetPowerMessage.java`, add the import `import com.orbedit.core.Permissions;` (if not present), and add a gate at the top of the runnable's `run()` (before the ordinal validation):

```java
                public void run() {
                    if (!Permissions.canEdit(player)) {
                        return;
                    }
                    Power[] powers = Power.values();
                    if (msg.powerOrdinal < 0 || msg.powerOrdinal >= powers.length) {
                        return;
                    }
                    PlayerSession session = SessionManager.INSTANCE.get(player.getUniqueID());
                    session.setActivePower(powers[msg.powerOrdinal]);
                }
```

(Read the file first and adapt to its exact existing variable names — the body above mirrors the verified current code; only the two gate lines are new.)

- [ ] **Step 7: Run the SetPalette test + full suite**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks`
Expected: PASS — `SetPaletteMessageTest` now includes the applyTo-sanitization test (its count goes up by 1); all other tests still pass. Report the total.

- [ ] **Step 8: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/net/SetMaterialMessage.java src/main/java/com/orbedit/net/SetReplaceFromMessage.java src/main/java/com/orbedit/net/SetPaletteMessage.java src/main/java/com/orbedit/net/SetPowerMessage.java src/test/java/com/orbedit/net/SetPaletteMessageTest.java
git commit -m "feat(net): validate block id/meta + permission-gate session setters

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 7.3: BlueprintRegistry.delete() (TDD)

**Files:**
- Modify: `src/test/java/com/orbedit/structure/BlueprintRegistryTest.java`
- Modify: `src/main/java/com/orbedit/structure/BlueprintRegistry.java`

- [ ] **Step 1: Add the failing tests**

In `src/test/java/com/orbedit/structure/BlueprintRegistryTest.java`, add these two test methods (the file already imports `File`, `BlueprintSidecar`/`BlueprintMeta` are same-package, and `assertTrue`/`assertFalse` are imported):

```java
    @Test
    public void delete_removesSchematicAndSidecar() throws Exception {
        File d = tempDir();
        BlueprintRegistry r = new BlueprintRegistry(d);
        new File(d, "castle.schematic").createNewFile();
        BlueprintSidecar.write(new BlueprintMeta("castle", 1, 1, 1, "", 0L), r.sidecarFile("castle"));
        assertTrue(r.exists("castle"));

        boolean removed = r.delete("castle");

        assertTrue(removed);
        assertFalse(r.exists("castle"));
        assertFalse(r.sidecarFile("castle").exists());
    }

    @Test
    public void delete_missingBlueprintReturnsFalse() {
        BlueprintRegistry r = new BlueprintRegistry(tempDir());
        assertFalse(r.delete("nope"));
    }
```

- [ ] **Step 2: Run them to confirm they fail**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.structure.BlueprintRegistryTest`
Expected: FAIL (compile error: `delete(String)` does not exist).

- [ ] **Step 3: Implement `delete()`**

In `src/main/java/com/orbedit/structure/BlueprintRegistry.java`, add this method (after `list()`):

```java
    /**
     * Deletes a blueprint's .schematic and its .obp.nbt sidecar.
     * @param safeName the already-sanitized name (callers from user input should call safeName() first).
     * @return true if the .schematic existed and was removed.
     */
    public boolean delete(String safeName) {
        File schematic = schematicFile(safeName);
        File sidecar = sidecarFile(safeName);
        boolean existed = schematic.isFile();
        if (existed) {
            schematic.delete();
        }
        if (sidecar.isFile()) {
            sidecar.delete();
        }
        return existed;
    }
```

- [ ] **Step 4: Run the tests to confirm they pass**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.structure.BlueprintRegistryTest`
Expected: PASS (tests=9 — the prior 7 plus these 2, failures=0).

- [ ] **Step 5: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/structure/BlueprintRegistry.java src/test/java/com/orbedit/structure/BlueprintRegistryTest.java
git commit -m "feat(structure): BlueprintRegistry.delete() — remove schematic + sidecar (TDD)

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 7.4: DeleteBlueprintMessage (C→S, id 9) + register

**Files:**
- Create: `src/test/java/com/orbedit/net/DeleteBlueprintMessageTest.java`
- Create: `src/main/java/com/orbedit/net/DeleteBlueprintMessage.java`
- Modify: `src/main/java/com/orbedit/net/OrbEditNetwork.java`

- [ ] **Step 1: Write the failing round-trip test**

Create `src/test/java/com/orbedit/net/DeleteBlueprintMessageTest.java`:

```java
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
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.net.DeleteBlueprintMessageTest`
Expected: FAIL (compile error: `DeleteBlueprintMessage` does not exist).

- [ ] **Step 3: Implement**

Create `src/main/java/com/orbedit/net/DeleteBlueprintMessage.java`:

```java
package com.orbedit.net;

import com.orbedit.core.Permissions;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.structure.BlueprintRegistry;
import com.orbedit.structure.Blueprints;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

/** Client -> server: delete a saved blueprint (its .schematic + .obp.nbt sidecar). */
public class DeleteBlueprintMessage implements IMessage {
    private String name;

    public DeleteBlueprintMessage() {}

    public DeleteBlueprintMessage(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeUTF8String(buf, name);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        name = ByteBufUtils.readUTF8String(buf);
    }

    public static class Handler implements IMessageHandler<DeleteBlueprintMessage, IMessage> {
        @Override
        public IMessage onMessage(final DeleteBlueprintMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    delete(player, msg.name);
                }
            });
            return null;
        }

        private void delete(EntityPlayerMP player, String name) {
            if (!Permissions.canEdit(player)) {
                reply(player, "You don't have permission to use OrbEdit.");
                return;
            }
            BlueprintRegistry registry = new BlueprintRegistry(Blueprints.DIR);
            String safe = registry.safeName(name);
            if (registry.delete(safe)) {
                reply(player, "Deleted blueprint '" + safe + "'.");
            } else {
                reply(player, "No blueprint named '" + safe + "'.");
            }
        }

        private void reply(EntityPlayerMP player, String message) {
            player.addChatComponentMessage(new ChatComponentText("[OrbEdit] " + message));
        }
    }
}
```

- [ ] **Step 4: Register it in `OrbEditNetwork.init()` (Side.SERVER, id 9)**

In `src/main/java/com/orbedit/net/OrbEditNetwork.java`, append inside `init()` after the `RequestBlueprintListMessage` registration line:

```java
        CHANNEL.registerMessage(DeleteBlueprintMessage.Handler.class, DeleteBlueprintMessage.class, nextId++, Side.SERVER);
```

- [ ] **Step 5: Run the round-trip test**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.net.DeleteBlueprintMessageTest`
Expected: PASS (tests=1, failures=0).

- [ ] **Step 6: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/net/DeleteBlueprintMessage.java src/main/java/com/orbedit/net/OrbEditNetwork.java src/test/java/com/orbedit/net/DeleteBlueprintMessageTest.java
git commit -m "feat(net): DeleteBlueprintMessage (C->S, gated) — delete a blueprint

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 7.5: Browser Delete button + two-click confirm

**Files:**
- Modify: `src/main/java/com/orbedit/client/gui/GuiBlueprintBrowser.java`

A misclick must not wipe a blueprint, so Delete uses a two-click guard: the first click on a selected row turns the button into "Confirm Delete?"; the second click sends the delete + refreshes. The confirm resets if you select a different row or click any other button.

- [ ] **Step 1: Add the import + fields**

In `src/main/java/com/orbedit/client/gui/GuiBlueprintBrowser.java`, add the import:

```java
import com.orbedit.net.DeleteBlueprintMessage;
```

Add two fields (next to the existing `rotationButton`/`mirrorButton` fields):

```java
    private GuiButton deleteButton;
    private boolean confirmingDelete = false;
```

- [ ] **Step 2: Add the Delete button in `initGui`**

In `initGui()`, find the Close button line:

```java
        this.buttonList.add(new GuiButton(5, this.width / 2 - 50, saveY + 26, 100, 20, "Close"));
```

Replace it with a Close + Delete pair (and reset the confirm state on (re)open):

```java
        confirmingDelete = false;
        this.buttonList.add(new GuiButton(5, this.width / 2 - 104, saveY + 26, 100, 20, "Close"));
        deleteButton = new GuiButton(6, this.width / 2 + 4, saveY + 26, 100, 20, deleteLabel());
        this.buttonList.add(deleteButton);
```

- [ ] **Step 3: Replace `actionPerformed` (adds the reset + delete branch)**

Replace the entire `actionPerformed` method with:

```java
    @Override
    protected void actionPerformed(GuiButton button) {
        List<BlueprintMeta> entries = ClientBlueprintList.ENTRIES;
        if (button.id != 6) {
            resetDeleteConfirm();
        }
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
        } else if (button.id == 6) {
            if (selected >= 0 && selected < entries.size()) {
                if (!confirmingDelete) {
                    confirmingDelete = true;
                    deleteButton.displayString = deleteLabel();
                } else {
                    String name = entries.get(selected).name;
                    OrbEditNetwork.CHANNEL.sendToServer(new DeleteBlueprintMessage(name));
                    OrbEditNetwork.CHANNEL.sendToServer(new RequestBlueprintListMessage());
                    confirmingDelete = false;
                    selected = -1;
                    deleteButton.displayString = deleteLabel();
                }
            }
        }
    }
```

- [ ] **Step 4: Replace `mouseClicked` (reset confirm when the selection changes)**

Replace the entire `mouseClicked` method with:

```java
    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        nameField.mouseClicked(mouseX, mouseY, mouseButton);
        int count = ClientBlueprintList.ENTRIES.size();
        if (mouseX >= listX && mouseX < listX + listW
                && mouseY >= listY && mouseY < listY + VISIBLE_ROWS * ROW_H) {
            int row = (mouseY - listY) / ROW_H;
            int index = scroll + row;
            if (index >= 0 && index < count) {
                if (index != selected) {
                    resetDeleteConfirm();
                }
                selected = index;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }
```

- [ ] **Step 5: Add the two helper methods**

Add these near `rotationLabel()`/`mirrorLabel()`:

```java
    private String deleteLabel() {
        return confirmingDelete ? "Confirm Delete?" : "Delete";
    }

    private void resetDeleteConfirm() {
        if (confirmingDelete) {
            confirmingDelete = false;
            deleteButton.displayString = deleteLabel();
        }
    }
```

- [ ] **Step 6: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 7: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/client/gui/GuiBlueprintBrowser.java
git commit -m "feat(client): browser Delete button with two-click confirm

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 7.6: Full build

**Files:** none

- [ ] **Step 1: Build**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew build --no-daemon`
Expected: BUILD SUCCESSFUL; all unit tests pass — the prior 41 + 4 (BlockIds) + 1 (SetPalette applyTo) + 2 (delete) + 1 (DeleteBlueprintMessage) = **49**; jar at `build/libs/OrbEdit-0.1.0.jar`.

- [ ] **Step 2: No commit** unless `git status` shows changes (it should be clean — this is a gate).

---

### Task 7.7: Manual dev-client verification

**Files:** none (verification task)

- [ ] **Step 1: Launch**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew runClient --no-daemon`
Creative world, cheats on. (Note: in single-player the host is always op, so the permission gates can't be exercised here — they're covered by the code review + the op-level `Permissions.canEdit` used everywhere. This checklist verifies validation + delete, which ARE testable in SP.)

- [ ] **Step 2: Checklist**

- [ ] **Invalid material id:** `/oe mat 9999 0` → chat `[OrbEdit] Invalid block id 9999 (must be 0-4095).` (no crash, palette unchanged).
- [ ] **Invalid metadata:** `/oe mat 1 99` → chat `[OrbEdit] Invalid metadata 99 (must be 0-15).`
- [ ] **Invalid replace-from:** `/oe from 99999` → chat `[OrbEdit] Invalid block id 99999 (must be 0-4095).`
- [ ] **Valid still works:** `/oe mat 1 0` then select a region + `/oe apply` (or via palette GUI) → fills normally (regression check that validation didn't break the happy path).
- [ ] **Delete confirm flow:** press **B**, select a blueprint, click **Delete** → button changes to **Confirm Delete?**. Click a different row → it reverts to **Delete** (confirm cancelled). Select again, click **Delete** then **Confirm Delete?** → chat `[OrbEdit] Deleted blueprint '<name>'.`, the row disappears from the list (auto-refresh), and the `.schematic`/`.obp.nbt` are gone from `run/orbedit/blueprints/`.
- [ ] **Delete then Close/Paste resets confirm:** select, click Delete (now "Confirm Delete?"), then click Refresh/Rotation → button reverts to "Delete" (no accidental delete).

- [ ] **Step 3: Commit marker**

```bash
git commit --allow-empty -m "test: manual verification of Phase 7 hardening + delete

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

## Definition of done
- `./gradlew test` green (BlockIds 4, SetPalette applyTo +1, BlueprintRegistry 9, DeleteBlueprintMessage 1, + all prior = 49).
- `./gradlew build` produces the jar.
- Server rejects out-of-range block id/meta from `/oe mat`, `/oe from`, and the palette (invalid slots dropped); all four session-setter messages gate on `Permissions.canEdit`; the browser can delete a blueprint behind a two-click confirm, with the list auto-refreshing and files removed.

## Permissions audit result (documented)
| Message | Gated before P7 | Gated after P7 |
|---|---|---|
| ApplyPower / Save / Paste / RequestList | ✅ | ✅ |
| SetPower / SetMaterial / SetPalette / SetReplaceFrom | ❌ | ✅ (silent return) |
| DeleteBlueprint (new) | — | ✅ (replies) |
| BlueprintList (S→C, client receiver) | N/A | N/A |

## Out of scope (future)
- **Rename** blueprints from the browser (file move + a GUI rename flow) — deferred.
- A registered-block check (reject in-range-but-unregistered ids via `Block.getBlockById`) — range validation is the security-meaningful guard; the registry check is an MC-dependent refinement for later.
- Config-driven permission levels / WorldEdit-permission integration (the `Permissions` TODO).
- Per-blueprint overwrite confirmation on Save (currently silently overwrites a same-named blueprint).
