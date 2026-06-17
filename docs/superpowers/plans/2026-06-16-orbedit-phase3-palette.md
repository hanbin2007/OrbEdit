# OrbEdit Phase 3 — Palette Grid GUI Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the single fill material with a 4×4 weighted **Palette** edited in a `GuiScreen`, mapped to a WorldEdit weighted pattern that drives both FILL and the newly-wired REPLACE power; opened with a keybind, applied to the player's WorldEdit selection through the Phase 2 networked path.

**Architecture:** A pure `Palette` model (16 slots of block id + meta + weight) maps via `we/PaletteToPattern` to a WorldEdit **legacy** `com.sk89q.worldedit.patterns.Pattern` (`SingleBlockPattern` for one entry, weighted `RandomFillPattern` for several) — this single pattern type works for both `EditSession.setBlocks` and `replaceBlocks`. The client `GuiPalette` edits a client-side palette and, on Apply, reuses the Phase 2 messages (`SetPaletteMessage` → `SetPowerMessage` → `ApplyPowerMessage`); the server stores the palette per-player and runs the power on the main thread via the existing `ServerThreadQueue`. REPLACE replaces a session "from" block (set via `/oe from <id>`) with the palette pattern.

**Tech Stack:** Java 8, Minecraft 1.7.10, Forge `10.13.4.1614-1.7.10`, GTNH ForgeGradle 1.2.11 (Gradle 4.4.1 under JDK 8), WorldEdit 6.3.1 legacy pattern API (`com.sk89q.worldedit.patterns.*`), 1.7.10 `GuiScreen` + `KeyBinding` + `InputEvent.KeyInputEvent`. Package root `com.orbedit`. Builds on Phase 2 (channel `orbedit`, `PlayerSession`, `SessionManager`, `ServerThreadQueue`, `WorldEditAdapter`).

---

## Placement note

This plan was authored to a job-dir path because the agent's shell was sandboxed out of `~/Documents` this session. Move it into the repo before/while executing:
`mv <this file> ~/Documents/OrbEdit/docs/superpowers/plans/2026-06-16-orbedit-phase3-palette.md` and `git add` it.

## Build & test commands

Gradle 4.4.1 runs under JDK 8. Prefix everything with `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)"`. If the agent's shell can't exec in `~/Documents` (`getcwd: Operation not permitted`), run these from a real Terminal.app window.
- Tests: `./gradlew test --no-daemon` (optionally `--tests <ClassName>`)
- Build: `./gradlew build --no-daemon`
- Dev client: `./gradlew runClient --no-daemon`

## Verified API facts (from source/Javadoc research — rely on these)

- `EditSession.setBlocks(Region, com.sk89q.worldedit.patterns.Pattern)` — legacy pattern; **no** new-`function.pattern` setBlocks overload exists.
- `EditSession.replaceBlocks(Region, java.util.Set<BaseBlock>, com.sk89q.worldedit.patterns.Pattern)` — legacy pattern.
- `new com.sk89q.worldedit.patterns.SingleBlockPattern(BaseBlock)`; `new com.sk89q.worldedit.patterns.RandomFillPattern(java.util.List<BlockChance>)`; `new com.sk89q.worldedit.patterns.BlockChance(BaseBlock, double)`.
- 1.7.10 `GuiScreen`: `initGui()`, `drawScreen(int,int,float)`, `protected mouseClicked(int,int,int)` (no throws), `protected actionPerformed(GuiButton)`, `doesGuiPauseGame()`; fields `mc`, `width`, `height`, `buttonList`, `fontRendererObj`, `protected static RenderItem itemRender`. `Gui.drawRect(int,int,int,int,int)` (static), `drawDefaultBackground()`, `drawCenteredString(FontRenderer,String,int,int,int)`.
- Block icon: `GuiScreen.itemRender.renderItemIntoGUI(this.fontRendererObj, this.mc.getTextureManager(), itemStack, x, y)`; `new ItemStack(Block, 1, meta)`; `Block.getBlockById(int)`, `Block.getBlockFromItem(Item)`, `Block.getIdFromBlock(Block)`, `net.minecraft.init.Blocks.air`.
- Keybind: `new KeyBinding(desc, keyCode, category)` + `cpw.mods.fml.client.registry.ClientRegistry.registerKeyBinding(kb)`; handle `cpw.mods.fml.common.gameevent.InputEvent.KeyInputEvent` (FML bus) and call `Minecraft.getMinecraft().displayGuiScreen(new GuiPalette())` on `kb.isPressed()`.

## Scope (Phase 3)

In: the weighted Palette model, its WE pattern mapping, the palette GUI (held-block picker, per-slot weight, Apply Fill/Replace), a keybind to open it, the network to sync the palette + a replace-from block, and **wiring REPLACE**. Out (later phases / YAGNI): named save/load of palettes, a text-field block picker, the power wheel + HUD (Phase 4), blueprints (Phase 5). The Phase 2 `/oe` command stays and gains `from`/`replace`.

## Compatibility note (intentional breaking change to Phase 2)

`PlayerSession`'s single `materialId/materialMeta` is replaced by a `Palette` (+ a `replaceFromId`). Task 3.7 updates `PlayerSession`, `SetMaterialMessage`, and `ApplyPowerMessage` together so the project keeps compiling. `/oe mat <id> <meta>` keeps working — it now sets a single-entry palette.

## File structure

```
src/main/java/com/orbedit/
├─ core/
│  ├─ Palette.java               # NEW pure: 16 slots {id,meta,weight}, entries(), setSingle  [Task 3.1]
│  ├─ Power.java                 # MODIFY: add REPLACE                                         [Task 3.4]
│  └─ PlayerSession.java         # MODIFY: palette + replaceFromId (drop material fields)      [Task 3.7]
├─ we/
│  ├─ PaletteToPattern.java      # NEW: Palette -> legacy patterns.Pattern                     [Task 3.2]
│  └─ WorldEditAdapter.java      # MODIFY: add fill(Pattern), replace(Set,Pattern)             [Task 3.3]
├─ net/
│  ├─ SetPaletteMessage.java     # NEW C->S: 16 slots                                          [Task 3.5]
│  ├─ SetReplaceFromMessage.java # NEW C->S: from id                                           [Task 3.6]
│  ├─ OrbEditNetwork.java        # MODIFY: register the two new messages                       [Tasks 3.5/3.6]
│  ├─ SetMaterialMessage.java    # MODIFY: set single-entry palette                            [Task 3.7]
│  └─ ApplyPowerMessage.java     # MODIFY: palette pattern + REPLACE case                      [Task 3.7]
├─ client/
│  ├─ ClientPaletteState.java    # NEW client singleton: working Palette                       [Task 3.8]
│  ├─ OrbEditKeybinds.java       # NEW: KeyBinding + KeyInputEvent -> open GUI                  [Task 3.10]
│  └─ gui/GuiPalette.java        # NEW: the 4x4 GuiScreen                                       [Task 3.9]
├─ command/OeCommand.java        # MODIFY: add 'from' verb (+ 'replace' in usage)              [Task 3.11]
└─ proxy/ClientProxy.java        # MODIFY: register keybind + key handler                      [Task 3.10]

src/test/java/com/orbedit/
├─ core/PaletteTest.java                 [Task 3.1]
├─ we/PaletteToPatternTest.java          [Task 3.2]
└─ net/SetPaletteMessageTest.java, SetReplaceFromMessageTest.java   [Tasks 3.5/3.6]
```

## Execution order (IMPORTANT — keeps every step compiling)

Run the tasks in this order: **3.1 → 3.2 → 3.3 → 3.4 → 3.7 → 3.5 → 3.6 → 3.8 → 3.9 → 3.10 → 3.11 → 3.12.**

Task **3.7** (session evolution) must run before **3.5/3.6**, because the `SetPaletteMessage`/`SetReplaceFromMessage` handlers call `PlayerSession.getPalette()` / `setReplaceFromId()`, which only exist after 3.7. And 3.7 depends on 3.1–3.4 (Palette, PaletteToPattern, the adapter overloads, and `Power.REPLACE`). The task numbers below are kept for readability; just follow the order above.

---

### Task 3.1: Palette model (pure, TDD)

**Files:**
- Create: `src/test/java/com/orbedit/core/PaletteTest.java`
- Create: `src/main/java/com/orbedit/core/Palette.java`

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/orbedit/core/PaletteTest.java`:

```java
package com.orbedit.core;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PaletteTest {
    @Test
    public void newPalette_isEmpty() {
        Palette p = new Palette();
        assertTrue(p.isEmpty());
        assertTrue(p.isEmptySlot(0));
        assertEquals(0, p.entries().size());
    }

    @Test
    public void setSlot_storesAndReportsEntry() {
        Palette p = new Palette();
        p.setSlot(2, 35, 14, 3);
        assertFalse(p.isEmptySlot(2));
        assertEquals(35, p.slotId(2));
        assertEquals(14, p.slotMeta(2));
        assertEquals(3, p.slotWeight(2));
        List<Palette.Entry> e = p.entries();
        assertEquals(1, e.size());
        assertEquals(35, e.get(0).blockId);
        assertEquals(14, e.get(0).meta);
        assertEquals(3, e.get(0).weight);
    }

    @Test
    public void setSlot_weightIsAtLeastOne() {
        Palette p = new Palette();
        p.setSlot(1, 1, 0, 0);
        assertEquals(1, p.slotWeight(1));
    }

    @Test
    public void clearSlot_makesItEmpty() {
        Palette p = new Palette();
        p.setSlot(0, 1, 0, 1);
        p.clearSlot(0);
        assertTrue(p.isEmptySlot(0));
        assertTrue(p.isEmpty());
    }

    @Test
    public void setSingle_replacesWholePaletteWithSlotZero() {
        Palette p = new Palette();
        p.setSlot(5, 3, 0, 2);
        p.setSingle(20, 0); // glass
        assertEquals(1, p.entries().size());
        assertEquals(20, p.slotId(0));
        assertEquals(0, p.slotMeta(0));
        assertEquals(1, p.slotWeight(0));
        assertTrue(p.isEmptySlot(5));
    }

    @Test
    public void entries_returnsAllNonEmptyInSlotOrder() {
        Palette p = new Palette();
        p.setSlot(0, 1, 0, 1);
        p.setSlot(3, 4, 0, 2);
        List<Palette.Entry> e = p.entries();
        assertEquals(2, e.size());
        assertEquals(1, e.get(0).blockId);
        assertEquals(4, e.get(1).blockId);
    }
}
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.core.PaletteTest`
Expected: FAIL (compile error: `Palette` does not exist).

- [ ] **Step 3: Implement `Palette`**

Create `src/main/java/com/orbedit/core/Palette.java`:

```java
package com.orbedit.core;

import java.util.ArrayList;
import java.util.List;

/**
 * A 16-slot (4x4) weighted material set. Each slot is empty or holds a block id + metadata + weight.
 * Pure data — no Minecraft/WorldEdit types (so it unit-tests headlessly). The WE pattern mapping lives
 * in we/PaletteToPattern.
 */
public class Palette {
    public static final int SIZE = 16;

    /** One non-empty slot's data. */
    public static final class Entry {
        public final int blockId;
        public final int meta;
        public final int weight;

        public Entry(int blockId, int meta, int weight) {
            this.blockId = blockId;
            this.meta = meta;
            this.weight = weight;
        }
    }

    private final int[] ids = new int[SIZE];     // -1 = empty
    private final int[] metas = new int[SIZE];
    private final int[] weights = new int[SIZE]; // >= 1 when non-empty

    public Palette() {
        for (int i = 0; i < SIZE; i++) {
            ids[i] = -1;
        }
    }

    public boolean isEmptySlot(int i) {
        return ids[i] < 0;
    }

    public void setSlot(int i, int blockId, int meta, int weight) {
        ids[i] = blockId;
        metas[i] = meta;
        weights[i] = Math.max(1, weight);
    }

    public void clearSlot(int i) {
        ids[i] = -1;
    }

    public int slotId(int i) {
        return ids[i];
    }

    public int slotMeta(int i) {
        return metas[i];
    }

    public int slotWeight(int i) {
        return weights[i];
    }

    /** Replace the whole palette with a single block in slot 0 (used by /oe mat). */
    public void setSingle(int blockId, int meta) {
        for (int i = 0; i < SIZE; i++) {
            ids[i] = -1;
        }
        setSlot(0, blockId, meta, 1);
    }

    /** @return whether every slot is empty. */
    public boolean isEmpty() {
        for (int i = 0; i < SIZE; i++) {
            if (ids[i] >= 0) {
                return false;
            }
        }
        return true;
    }

    /** @return the non-empty slots as Entry objects, in slot order. */
    public List<Entry> entries() {
        List<Entry> out = new ArrayList<Entry>();
        for (int i = 0; i < SIZE; i++) {
            if (ids[i] >= 0) {
                out.add(new Entry(ids[i], metas[i], weights[i]));
            }
        }
        return out;
    }
}
```

- [ ] **Step 4: Run the test to confirm it passes**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.core.PaletteTest`
Expected: PASS (XML tests=6, failures=0).

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/orbedit/core/Palette.java src/test/java/com/orbedit/core/PaletteTest.java
git commit -m "feat(core): Palette — 16-slot weighted material set (pure model)"
```

---

### Task 3.2: PaletteToPattern (Palette → WorldEdit legacy pattern)

**Files:**
- Create: `src/test/java/com/orbedit/we/PaletteToPatternTest.java`
- Create: `src/main/java/com/orbedit/we/PaletteToPattern.java`

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/orbedit/we/PaletteToPatternTest.java`:

```java
package com.orbedit.we;

import com.orbedit.core.Palette;
import com.sk89q.worldedit.patterns.Pattern;
import com.sk89q.worldedit.patterns.RandomFillPattern;
import com.sk89q.worldedit.patterns.SingleBlockPattern;
import org.junit.Test;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PaletteToPatternTest {
    @Test
    public void emptyPalette_mapsToNull() {
        assertNull(PaletteToPattern.toPattern(new Palette()));
    }

    @Test
    public void singleEntry_mapsToSingleBlockPattern() {
        Palette p = new Palette();
        p.setSingle(1, 0);
        Pattern pattern = PaletteToPattern.toPattern(p);
        assertTrue(pattern instanceof SingleBlockPattern);
    }

    @Test
    public void multipleEntries_mapToRandomFillPattern() {
        Palette p = new Palette();
        p.setSlot(0, 1, 0, 3);
        p.setSlot(1, 4, 0, 1);
        Pattern pattern = PaletteToPattern.toPattern(p);
        assertTrue(pattern instanceof RandomFillPattern);
    }
}
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.we.PaletteToPatternTest`
Expected: FAIL (compile error: `PaletteToPattern` does not exist).

- [ ] **Step 3: Implement `PaletteToPattern`**

Create `src/main/java/com/orbedit/we/PaletteToPattern.java`:

```java
package com.orbedit.we;

import com.orbedit.core.Palette;
import com.sk89q.worldedit.blocks.BaseBlock;
import com.sk89q.worldedit.patterns.BlockChance;
import com.sk89q.worldedit.patterns.Pattern;
import com.sk89q.worldedit.patterns.RandomFillPattern;
import com.sk89q.worldedit.patterns.SingleBlockPattern;

import java.util.ArrayList;
import java.util.List;

/**
 * Maps an OrbEdit Palette to a WorldEdit 6.x LEGACY pattern. The legacy patterns.Pattern type works
 * for BOTH EditSession.setBlocks(Region, Pattern) and replaceBlocks(Region, Set, Pattern), so one
 * mapping serves fill and replace.
 */
public final class PaletteToPattern {
    private PaletteToPattern() {}

    /**
     * @return SingleBlockPattern for one entry, weighted RandomFillPattern for several, or null when
     *         the palette is empty (caller should treat null as "nothing to place").
     */
    public static Pattern toPattern(Palette palette) {
        List<Palette.Entry> entries = palette.entries();
        if (entries.isEmpty()) {
            return null;
        }
        if (entries.size() == 1) {
            Palette.Entry e = entries.get(0);
            return new SingleBlockPattern(new BaseBlock(e.blockId, e.meta));
        }
        List<BlockChance> chances = new ArrayList<BlockChance>();
        for (Palette.Entry e : entries) {
            chances.add(new BlockChance(new BaseBlock(e.blockId, e.meta), e.weight));
        }
        return new RandomFillPattern(chances);
    }
}
```

- [ ] **Step 4: Run the test to confirm it passes**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.we.PaletteToPatternTest`
Expected: PASS (tests=3, failures=0). (This test references WorldEdit pattern classes; they are on the compile/test classpath via the deobf dev jar, so it runs headlessly.)

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/orbedit/we/PaletteToPattern.java src/test/java/com/orbedit/we/PaletteToPatternTest.java
git commit -m "feat(we): PaletteToPattern — Palette -> legacy WE pattern (single/weighted)"
```

---

### Task 3.3: WorldEditAdapter pattern overloads

**Files:**
- Modify: `src/main/java/com/orbedit/we/WorldEditAdapter.java`

- [ ] **Step 1: Add the imports**

In `WorldEditAdapter.java`, add this import alongside the other `com.sk89q.worldedit.*` imports (the file already imports `BaseBlock`, `java.util.Collections`, `java.util.Set`):

```java
import com.sk89q.worldedit.patterns.Pattern;
```

- [ ] **Step 2: Add the two overloads**

Add these methods to `WorldEditAdapter` (next to the existing `fill`/`replace` methods):

```java
    /** Fills the current selection with a WorldEdit pattern (e.g. derived from a palette). */
    public int fill(Pattern pattern) throws WorldEditUnavailableException {
        Region region = requireSelection();
        EditSession edit = newEditSession();
        try {
            return edit.setBlocks(region, pattern);
        } catch (MaxChangedBlocksException e) {
            throw new WorldEditUnavailableException("Edit too large: exceeded the block-change limit.");
        } finally {
            finish(edit);
        }
    }

    /** Replaces the given from-blocks within the selection using a WorldEdit pattern. */
    public int replace(Set<BaseBlock> from, Pattern to) throws WorldEditUnavailableException {
        Region region = requireSelection();
        EditSession edit = newEditSession();
        try {
            return edit.replaceBlocks(region, from, to);
        } catch (MaxChangedBlocksException e) {
            throw new WorldEditUnavailableException("Edit too large: exceeded the block-change limit.");
        } finally {
            finish(edit);
        }
    }
```

These overload the existing `fill(int,int)` and `replace(int,int,int)` (different parameter types — no conflict). Both use the legacy `patterns.Pattern` confirmed for `setBlocks`/`replaceBlocks`.

- [ ] **Step 3: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Commit**

```bash
git add src/main/java/com/orbedit/we/WorldEditAdapter.java
git commit -m "feat(we): adapter overloads fill(Pattern) and replace(Set,Pattern)"
```

---

### Task 3.4: Add REPLACE to the Power enum

**Files:**
- Modify: `src/main/java/com/orbedit/core/Power.java`

- [ ] **Step 1: Add the enum value**

In `Power.java`, change the enum constants line from:

```java
    FILL, DELETE, COPY;
```

to (append REPLACE at the END so existing ordinals — used by `SetPowerMessage` — are unchanged):

```java
    FILL, DELETE, COPY, REPLACE;
```

Also update the class Javadoc line that says REPLACE is deferred — replace it with:

```java
/** Build operations OrbEdit exposes: FILL/REPLACE use the palette, DELETE clears, COPY copies. */
```

- [ ] **Step 2: Compile (the ApplyPower switch has a default, so adding a value is safe)**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL. (`Power.fromName("replace")` now resolves; `ApplyPowerMessage`'s switch still compiles because it has a `default` branch — REPLACE is wired in Task 3.7.)

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/orbedit/core/Power.java
git commit -m "feat(core): add REPLACE to Power enum"
```

---

### Task 3.5: SetPaletteMessage (C→S) + register

**Files:**
- Create: `src/test/java/com/orbedit/net/SetPaletteMessageTest.java`
- Create: `src/main/java/com/orbedit/net/SetPaletteMessage.java`
- Modify: `src/main/java/com/orbedit/net/OrbEditNetwork.java`

- [ ] **Step 1: Write the failing round-trip test**

Create `src/test/java/com/orbedit/net/SetPaletteMessageTest.java`:

```java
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
        src.setSlot(0, 1, 0, 3);   // stone, weight 3
        src.setSlot(5, 35, 14, 2); // red wool, weight 2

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
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.net.SetPaletteMessageTest`
Expected: FAIL (compile error: `SetPaletteMessage` does not exist).

- [ ] **Step 3: Implement `SetPaletteMessage`**

Create `src/main/java/com/orbedit/net/SetPaletteMessage.java`:

```java
package com.orbedit.net;

import com.orbedit.core.Palette;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.core.SessionManager;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

/** Client -> server: replace the player's whole palette (all 16 slots). */
public class SetPaletteMessage implements IMessage {
    private final int[] ids = new int[Palette.SIZE];   // -1 = empty
    private final int[] metas = new int[Palette.SIZE];
    private final int[] weights = new int[Palette.SIZE];

    public SetPaletteMessage() {
        for (int i = 0; i < Palette.SIZE; i++) {
            ids[i] = -1;
        }
    }

    public SetPaletteMessage(Palette palette) {
        for (int i = 0; i < Palette.SIZE; i++) {
            ids[i] = palette.slotId(i);
            metas[i] = palette.slotMeta(i);
            weights[i] = palette.isEmptySlot(i) ? 0 : palette.slotWeight(i);
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        for (int i = 0; i < Palette.SIZE; i++) {
            buf.writeInt(ids[i]);
            buf.writeInt(metas[i]);
            buf.writeInt(weights[i]);
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        for (int i = 0; i < Palette.SIZE; i++) {
            ids[i] = buf.readInt();
            metas[i] = buf.readInt();
            weights[i] = buf.readInt();
        }
    }

    /** Writes this message's slots into the given palette (empty ids clear the slot). */
    public void applyTo(Palette palette) {
        for (int i = 0; i < Palette.SIZE; i++) {
            if (ids[i] < 0) {
                palette.clearSlot(i);
            } else {
                palette.setSlot(i, ids[i], metas[i], weights[i]);
            }
        }
    }

    public static class Handler implements IMessageHandler<SetPaletteMessage, IMessage> {
        @Override
        public IMessage onMessage(final SetPaletteMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    msg.applyTo(SessionManager.INSTANCE.get(player.getUniqueID()).getPalette());
                }
            });
            return null;
        }
    }
}
```

> NOTE: this Handler calls `SessionManager.get(...).getPalette()`, which exists only after Task 3.7. Per the **Execution order** section above, run Task 3.7 BEFORE this task so the file compiles.

- [ ] **Step 4: Register in `OrbEditNetwork.init()`** (after Task 3.7 exists)

In `src/main/java/com/orbedit/net/OrbEditNetwork.java`, add a fourth registration line inside `init()`:

```java
        CHANNEL.registerMessage(SetPaletteMessage.Handler.class, SetPaletteMessage.class, nextId++, Side.SERVER);
```

- [ ] **Step 5: Run the round-trip test**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.net.SetPaletteMessageTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/orbedit/net/SetPaletteMessage.java src/main/java/com/orbedit/net/OrbEditNetwork.java src/test/java/com/orbedit/net/SetPaletteMessageTest.java
git commit -m "feat(net): SetPaletteMessage (C->S, full 16-slot palette)"
```

---

### Task 3.6: SetReplaceFromMessage (C→S) + register

**Files:**
- Create: `src/test/java/com/orbedit/net/SetReplaceFromMessageTest.java`
- Create: `src/main/java/com/orbedit/net/SetReplaceFromMessage.java`
- Modify: `src/main/java/com/orbedit/net/OrbEditNetwork.java`

- [ ] **Step 1: Write the failing round-trip test**

Create `src/test/java/com/orbedit/net/SetReplaceFromMessageTest.java`:

```java
package com.orbedit.net;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class SetReplaceFromMessageTest {
    @Test
    public void roundTrip_preservesFromId() {
        SetReplaceFromMessage out = new SetReplaceFromMessage(12); // dirt
        ByteBuf buf = Unpooled.buffer();
        out.toBytes(buf);

        SetReplaceFromMessage in = new SetReplaceFromMessage();
        in.fromBytes(buf);

        assertEquals(12, in.getFromId());
    }
}
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.net.SetReplaceFromMessageTest`
Expected: FAIL (compile error: `SetReplaceFromMessage` does not exist).

- [ ] **Step 3: Implement `SetReplaceFromMessage`**

Create `src/main/java/com/orbedit/net/SetReplaceFromMessage.java`:

```java
package com.orbedit.net;

import com.orbedit.core.ServerThreadQueue;
import com.orbedit.core.SessionManager;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

/** Client -> server: set the block id that REPLACE matches as its "from". */
public class SetReplaceFromMessage implements IMessage {
    private int fromId;

    public SetReplaceFromMessage() {}

    public SetReplaceFromMessage(int fromId) {
        this.fromId = fromId;
    }

    public int getFromId() {
        return fromId;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(fromId);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        fromId = buf.readInt();
    }

    public static class Handler implements IMessageHandler<SetReplaceFromMessage, IMessage> {
        @Override
        public IMessage onMessage(final SetReplaceFromMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    SessionManager.INSTANCE.get(player.getUniqueID()).setReplaceFromId(msg.fromId);
                }
            });
            return null;
        }
    }
}
```

- [ ] **Step 4: Register in `OrbEditNetwork.init()`**

Add a fifth registration line inside `init()`:

```java
        CHANNEL.registerMessage(SetReplaceFromMessage.Handler.class, SetReplaceFromMessage.class, nextId++, Side.SERVER);
```

- [ ] **Step 5: Run the round-trip test**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.net.SetReplaceFromMessageTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/orbedit/net/SetReplaceFromMessage.java src/main/java/com/orbedit/net/OrbEditNetwork.java src/test/java/com/orbedit/net/SetReplaceFromMessageTest.java
git commit -m "feat(net): SetReplaceFromMessage (C->S, replace from-block)"
```

---

### Task 3.7: Evolve session to palette + wire REPLACE (do this BEFORE 3.5/3.6's handlers compile)

**Files:**
- Modify: `src/main/java/com/orbedit/core/PlayerSession.java`
- Modify: `src/main/java/com/orbedit/net/SetMaterialMessage.java`
- Modify: `src/main/java/com/orbedit/net/ApplyPowerMessage.java`
- Test: `src/test/java/com/orbedit/core/PlayerSessionTest.java` (update)

> Execute this task right after Task 3.4 (and before the SetPalette/SetReplaceFrom handlers reference `getPalette()`/`setReplaceFromId()`). It replaces the single material with a `Palette`.

- [ ] **Step 1: Update the PlayerSession test**

Replace the entire contents of `src/test/java/com/orbedit/core/PlayerSessionTest.java` with:

```java
package com.orbedit.core;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class PlayerSessionTest {
    @Test
    public void defaults_areFillSingleStonePaletteAndStoneFrom() {
        PlayerSession s = new PlayerSession();
        assertEquals(Power.FILL, s.getActivePower());
        assertNotNull(s.getPalette());
        // default palette is a single stone entry
        assertEquals(1, s.getPalette().entries().size());
        assertEquals(1, s.getPalette().slotId(0));
        assertEquals(1, s.getReplaceFromId());
    }

    @Test
    public void setters_updateState() {
        PlayerSession s = new PlayerSession();
        s.setActivePower(Power.REPLACE);
        s.setReplaceFromId(5);
        s.getPalette().setSingle(20, 0);
        assertEquals(Power.REPLACE, s.getActivePower());
        assertEquals(5, s.getReplaceFromId());
        assertEquals(20, s.getPalette().slotId(0));
    }
}
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.core.PlayerSessionTest`
Expected: FAIL (compile error: `getPalette`/`getReplaceFromId` do not exist).

- [ ] **Step 3: Replace `PlayerSession`**

Replace the entire contents of `src/main/java/com/orbedit/core/PlayerSession.java` with:

```java
package com.orbedit.core;

/**
 * Server-authoritative per-player OrbEdit state. Mutated and read only on the main server thread
 * (network handlers enqueue mutations via ServerThreadQueue).
 */
public class PlayerSession {
    private Power activePower = Power.FILL;
    private final Palette palette = new Palette();
    private int replaceFromId = 1; // stone

    public PlayerSession() {
        palette.setSingle(1, 0); // default: single stone
    }

    public Power getActivePower() {
        return activePower;
    }

    public void setActivePower(Power power) {
        this.activePower = power;
    }

    /** The player's weighted material palette (mutated in place). */
    public Palette getPalette() {
        return palette;
    }

    public int getReplaceFromId() {
        return replaceFromId;
    }

    public void setReplaceFromId(int id) {
        this.replaceFromId = id;
    }
}
```

- [ ] **Step 4: Update `SetMaterialMessage` to set a single-entry palette**

In `src/main/java/com/orbedit/net/SetMaterialMessage.java`, change the Runnable body inside the handler from the old `setMaterial(...)` call to:

```java
                @Override
                public void run() {
                    SessionManager.INSTANCE.get(player.getUniqueID()).getPalette().setSingle(msg.blockId, msg.meta);
                }
```

(The rest of `SetMaterialMessage` — fields, toBytes/fromBytes, getters — is unchanged.)

- [ ] **Step 5: Update `ApplyPowerMessage` to use the palette + wire REPLACE**

In `src/main/java/com/orbedit/net/ApplyPowerMessage.java`, add this import:

```java
import com.orbedit.we.PaletteToPattern;
```

Then replace the `apply(EntityPlayerMP player)` method body with:

```java
        private void apply(EntityPlayerMP player) {
            if (!Permissions.canEdit(player)) {
                reply(player, "You don't have permission to use OrbEdit.");
                return;
            }
            PlayerSession session = SessionManager.INSTANCE.get(player.getUniqueID());
            WorldEditAdapter adapter = new WorldEditAdapter(player);
            try {
                int changed;
                switch (session.getActivePower()) {
                    case FILL: {
                        com.sk89q.worldedit.patterns.Pattern pattern =
                            PaletteToPattern.toPattern(session.getPalette());
                        if (pattern == null) {
                            reply(player, "Your palette is empty.");
                            return;
                        }
                        changed = adapter.fill(pattern);
                        break;
                    }
                    case REPLACE: {
                        com.sk89q.worldedit.patterns.Pattern pattern =
                            PaletteToPattern.toPattern(session.getPalette());
                        if (pattern == null) {
                            reply(player, "Your palette is empty.");
                            return;
                        }
                        java.util.Set<com.sk89q.worldedit.blocks.BaseBlock> from =
                            java.util.Collections.singleton(
                                new com.sk89q.worldedit.blocks.BaseBlock(session.getReplaceFromId(), -1));
                        changed = adapter.replace(from, pattern);
                        break;
                    }
                    case DELETE:
                        changed = adapter.delete();
                        break;
                    case COPY:
                        changed = adapter.copy();
                        break;
                    default:
                        reply(player, "That power isn't wired yet.");
                        return;
                }
                reply(player, session.getActivePower().name().toLowerCase() + " affected " + changed + " blocks.");
            } catch (WorldEditUnavailableException e) {
                reply(player, e.getMessage());
            }
        }
```

- [ ] **Step 6: Run tests + compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon`
Expected: BUILD SUCCESSFUL; PlayerSessionTest passes; everything compiles (PlayerSession, SetMaterialMessage, ApplyPowerMessage, and the SetPalette/SetReplaceFrom handlers from 3.5/3.6 now resolve `getPalette()`/`setReplaceFromId()`).

- [ ] **Step 7: Commit**

```bash
git add src/main/java/com/orbedit/core/PlayerSession.java src/main/java/com/orbedit/net/SetMaterialMessage.java src/main/java/com/orbedit/net/ApplyPowerMessage.java src/test/java/com/orbedit/core/PlayerSessionTest.java
git commit -m "feat: session holds palette + replaceFrom; wire FILL/REPLACE to palette pattern"
```

---

### Task 3.8: ClientPaletteState (client working palette)

**Files:**
- Create: `src/main/java/com/orbedit/client/ClientPaletteState.java`

- [ ] **Step 1: Implement**

Create `src/main/java/com/orbedit/client/ClientPaletteState.java`:

```java
package com.orbedit.client;

import com.orbedit.core.Palette;

/**
 * Client-side working palette, edited by GuiPalette and sent to the server via SetPaletteMessage.
 * Persists across GUI opens for the client session. Starts as a single stone (matches the server
 * session default).
 */
public final class ClientPaletteState {
    public static final Palette PALETTE = new Palette();

    static {
        PALETTE.setSingle(1, 0);
    }

    private ClientPaletteState() {}
}
```

- [ ] **Step 2: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/orbedit/client/ClientPaletteState.java
git commit -m "feat(client): ClientPaletteState (client-side working palette)"
```

---

### Task 3.9: GuiPalette (the 4×4 GUI)

**Files:**
- Create: `src/main/java/com/orbedit/client/gui/GuiPalette.java`

- [ ] **Step 1: Implement the GUI**

Create `src/main/java/com/orbedit/client/gui/GuiPalette.java`:

```java
package com.orbedit.client.gui;

import com.orbedit.client.ClientPaletteState;
import com.orbedit.core.Palette;
import com.orbedit.core.Power;
import com.orbedit.net.ApplyPowerMessage;
import com.orbedit.net.OrbEditNetwork;
import com.orbedit.net.SetPaletteMessage;
import com.orbedit.net.SetPowerMessage;
import net.minecraft.block.Block;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import org.lwjgl.input.Keyboard;

/**
 * Palette grid: a 4x4 set of weighted block slots.
 *   Left-click a slot  -> set it to the block you are holding
 *   Right-click a slot  -> bump its weight (1..9, wraps)
 *   Shift + left-click  -> clear the slot
 * Apply Fill / Apply Replace send the palette to the server and run that power on your selection.
 */
public class GuiPalette extends GuiScreen {
    private static final int COLS = 4;
    private static final int ROWS = 4;
    private static final int SLOT = 20; // pixels per slot cell

    private int gridX;
    private int gridY;

    @Override
    public boolean doesGuiPauseGame() {
        return false; // keep the integrated server ticking so ServerThreadQueue drains
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        gridX = this.width / 2 - (COLS * SLOT) / 2;
        gridY = this.height / 2 - (ROWS * SLOT) / 2;
        int by = gridY + ROWS * SLOT + 12;
        this.buttonList.add(new GuiButton(0, this.width / 2 - 154, by, 100, 20, "Apply Fill"));
        this.buttonList.add(new GuiButton(1, this.width / 2 - 50, by, 100, 20, "Apply Replace"));
        this.buttonList.add(new GuiButton(2, this.width / 2 + 54, by, 100, 20, "Close"));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(this.fontRendererObj, "OrbEdit Palette", this.width / 2, gridY - 28, 0xFFFFFF);
        drawCenteredString(this.fontRendererObj,
            "L-click: set held block   R-click: weight   Shift+L: clear",
            this.width / 2, gridY - 16, 0xFFAAAAAA);

        Palette p = ClientPaletteState.PALETTE;
        for (int i = 0; i < Palette.SIZE; i++) {
            int x = gridX + (i % COLS) * SLOT;
            int y = gridY + (i / COLS) * SLOT;
            drawRect(x, y, x + SLOT - 2, y + SLOT - 2, 0xFF555555);
            if (!p.isEmptySlot(i)) {
                ItemStack stack = stackFor(p.slotId(i), p.slotMeta(i));
                if (stack != null) {
                    GuiScreen.itemRender.renderItemIntoGUI(
                        this.fontRendererObj, this.mc.getTextureManager(), stack, x + 1, y + 1);
                }
                this.fontRendererObj.drawString(
                    Integer.toString(p.slotWeight(i)), x + SLOT - 8, y + SLOT - 10, 0xFFFFFF55);
            }
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        int slot = slotAt(mouseX, mouseY);
        if (slot >= 0) {
            Palette p = ClientPaletteState.PALETTE;
            if (mouseButton == 0 && isShiftDown()) {
                p.clearSlot(slot);
            } else if (mouseButton == 0) {
                int[] held = heldBlock();
                if (held != null) {
                    int weight = p.isEmptySlot(slot) ? 1 : p.slotWeight(slot);
                    p.setSlot(slot, held[0], held[1], weight);
                }
            } else if (mouseButton == 1 && !p.isEmptySlot(slot)) {
                int weight = p.slotWeight(slot) + 1;
                if (weight > 9) {
                    weight = 1;
                }
                p.setSlot(slot, p.slotId(slot), p.slotMeta(slot), weight);
            }
            return; // click consumed by the grid
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0) {
            apply(Power.FILL);
        } else if (button.id == 1) {
            apply(Power.REPLACE);
        } else if (button.id == 2) {
            this.mc.displayGuiScreen(null);
        }
    }

    private void apply(Power power) {
        OrbEditNetwork.CHANNEL.sendToServer(new SetPaletteMessage(ClientPaletteState.PALETTE));
        OrbEditNetwork.CHANNEL.sendToServer(new SetPowerMessage(power));
        OrbEditNetwork.CHANNEL.sendToServer(new ApplyPowerMessage());
        this.mc.displayGuiScreen(null);
    }

    private int slotAt(int mx, int my) {
        for (int i = 0; i < Palette.SIZE; i++) {
            int x = gridX + (i % COLS) * SLOT;
            int y = gridY + (i / COLS) * SLOT;
            if (mx >= x && mx < x + SLOT - 2 && my >= y && my < y + SLOT - 2) {
                return i;
            }
        }
        return -1;
    }

    /** @return {id, meta} of the block the player is holding, or null if it is not a placeable block. */
    private int[] heldBlock() {
        ItemStack stack = this.mc.thePlayer.inventory.getCurrentItem();
        if (stack == null) {
            return null;
        }
        Block block = Block.getBlockFromItem(stack.getItem());
        if (block == null || block == Blocks.air) {
            return null;
        }
        return new int[] { Block.getIdFromBlock(block), stack.getItemDamage() };
    }

    private static ItemStack stackFor(int id, int meta) {
        Block block = Block.getBlockById(id);
        if (block == null || block == Blocks.air) {
            return null;
        }
        return new ItemStack(block, 1, meta);
    }

    private static boolean isShiftDown() {
        return Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
    }
}
```

- [ ] **Step 2: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL. If `renderItemIntoGUI` or `drawCenteredString` mismatch the 1.7.10 signatures, the compiler will say so — fix using the verified signatures in the "Verified API facts" section.

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/orbedit/client/gui/GuiPalette.java
git commit -m "feat(client): GuiPalette — 4x4 weighted palette grid GUI"
```

---

### Task 3.10: Keybind + open-GUI handler + ClientProxy wiring

**Files:**
- Create: `src/main/java/com/orbedit/client/OrbEditKeybinds.java`
- Modify: `src/main/java/com/orbedit/proxy/ClientProxy.java`

- [ ] **Step 1: Implement the keybind + handler**

Create `src/main/java/com/orbedit/client/OrbEditKeybinds.java`:

```java
package com.orbedit.client;

import com.orbedit.client.gui.GuiPalette;
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

/** Registers OrbEdit's keybinds and opens the palette GUI when pressed. Client-only. */
public class OrbEditKeybinds {
    public static final KeyBinding OPEN_PALETTE =
        new KeyBinding("key.orbedit.palette", Keyboard.KEY_P, "key.categories.orbedit");

    /** Registers the KeyBinding with Minecraft's controls. */
    public static void register() {
        ClientRegistry.registerKeyBinding(OPEN_PALETTE);
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (OPEN_PALETTE.isPressed()) {
            Minecraft.getMinecraft().displayGuiScreen(new GuiPalette());
        }
    }
}
```

- [ ] **Step 2: Wire it in `ClientProxy.init`**

Replace the entire contents of `src/main/java/com/orbedit/proxy/ClientProxy.java` with:

```java
package com.orbedit.proxy;

import com.orbedit.client.OrbEditKeybinds;
import com.orbedit.command.OeCommand;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.client.ClientCommandHandler;

public class ClientProxy extends CommonProxy {
    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        ClientCommandHandler.instance.registerCommand(new OeCommand());
        OrbEditKeybinds.register();
        FMLCommonHandler.instance().bus().register(new OrbEditKeybinds());
    }

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        super.postInit(event);
    }
}
```

> If, during the manual test (Task 3.12), pressing the key does nothing, the `InputEvent.KeyInputEvent` may be delivered on the Forge bus in this Forge build instead of the FML bus. In that case change the registration line to `net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new OrbEditKeybinds());` (add the import). The FML bus is the expected one for `cpw.mods.fml.common.gameevent.InputEvent` in 1.7.10.

- [ ] **Step 3: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Commit**

```bash
git add src/main/java/com/orbedit/client/OrbEditKeybinds.java src/main/java/com/orbedit/proxy/ClientProxy.java
git commit -m "feat(client): keybind (default P) opens the palette GUI"
```

---

### Task 3.11: OeCommand — add `from` verb + `replace` option

**Files:**
- Modify: `src/main/java/com/orbedit/command/OeCommand.java`

- [ ] **Step 1: Update usage text and add the `from` branch**

In `src/main/java/com/orbedit/command/OeCommand.java`:

Change `getCommandUsage` to:

```java
    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/oe <power <fill|delete|copy|replace> | mat <id> <meta> | from <id> | apply>";
    }
```

Add an import for the new message:

```java
import com.orbedit.net.SetReplaceFromMessage;
```

In `processCommand`, update the unknown-power message and add a `from` branch. The `if/else if` chain becomes:

```java
            if ("power".equals(sub)) {
                Power power = Power.fromName(args[1]);
                if (power == null) {
                    reply(sender, "Unknown power. Use fill|delete|copy|replace.");
                    return;
                }
                OrbEditNetwork.CHANNEL.sendToServer(new SetPowerMessage(power));
                reply(sender, "power -> " + power.name().toLowerCase());
            } else if ("mat".equals(sub)) {
                OrbEditNetwork.CHANNEL.sendToServer(
                    new SetMaterialMessage(Integer.parseInt(args[1]), Integer.parseInt(args[2])));
                reply(sender, "material -> " + args[1] + ":" + args[2]);
            } else if ("from".equals(sub)) {
                OrbEditNetwork.CHANNEL.sendToServer(new SetReplaceFromMessage(Integer.parseInt(args[1])));
                reply(sender, "replace-from -> " + args[1]);
            } else if ("apply".equals(sub)) {
                OrbEditNetwork.CHANNEL.sendToServer(new ApplyPowerMessage());
            } else {
                reply(sender, getCommandUsage(sender));
            }
```

(`power replace` now works because `Power.fromName` resolves REPLACE after Task 3.4. The `ArrayIndexOutOfBoundsException`/`NumberFormatException` catches already cover `from`'s missing/bad arg.)

- [ ] **Step 2: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew build --no-daemon`
Expected: BUILD SUCCESSFUL; all unit tests pass; jar produced.

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/orbedit/command/OeCommand.java
git commit -m "feat(command): /oe from <id> + replace power option"
```

---

### Task 3.12: Manual dev-client verification

**Files:** none (verification task)

- [ ] **Step 1: Launch**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew runClient --no-daemon`
Singleplayer → Create New World → Creative, Allow Cheats ON. Put a few different blocks (stone, planks, glass…) in your hotbar.

- [ ] **Step 2: Palette GUI + Fill**

- [ ] Press **P** → the OrbEdit Palette GUI opens (4×4 grid). (If nothing happens, see the bus note in Task 3.10 Step 2.)
- [ ] Hold stone, left-click slot 0; hold planks, left-click slot 1; right-click slot 0 twice → its weight shows `3`.
- [ ] `//wand` and select a cuboid (close the GUI or select first, then reopen with P).
- [ ] In the GUI click **Apply Fill** → chat shows `[OrbEdit] fill affected N blocks`, and the region fills with a stone/planks mix weighted ~3:1.
- [ ] `//undo` reverts it.
- [ ] Clear a slot with Shift+left-click; Apply Fill again → mix reflects the change.
- [ ] Empty the whole palette (clear all) and Apply Fill → chat shows `[OrbEdit] Your palette is empty.` (no crash).

- [ ] **Step 3: Replace**

- [ ] Fill a region with stone (palette = single stone, Apply Fill).
- [ ] `/oe from 1` (replace-from = stone). Set the palette to glass+planks. Open GUI → **Apply Replace** → only the stone becomes the glass/planks mix; `//undo` reverts.

- [ ] **Step 4: Command path still works**

- [ ] `/oe mat 1 0` → `/oe power fill` → `/oe apply` → fills with stone (single-entry palette). `//undo`.
- [ ] `/oe power copy` → `/oe apply` → `copy affected N`; `//paste`.

- [ ] **Step 5: Commit marker**

```bash
git add -A
git commit -m "test: manual verification of Phase 3 palette GUI (fill/replace)" --allow-empty
```

---

## Definition of done
- `./gradlew test` green (Palette, PaletteToPattern, SetPalette/SetReplaceFrom round-trips, PlayerSession, + Phase 1/2 tests).
- `./gradlew build` produces the jar.
- In `runClient`: the palette GUI opens via keybind, slots set from held blocks with weights, **Apply Fill** does a weighted fill on the WE selection with working undo, **Apply Replace** swaps the from-block for the palette, and the empty-palette case is handled gracefully.
- `/oe` command path (mat/from/power/apply) still works.

## What Phase 4 builds on this
- Reuse `ClientPaletteState`/`Palette` and the same Apply messages from a **power wheel** (hold-key radial menu) + an active-power HUD overlay, replacing the per-button Apply with wheel selection.
- Optional: a richer block picker and named palette save/load.
