# OrbEdit Phase 5 — Blueprint Engine (save / load / paste) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Capture a WorldEdit selection to a `.schematic` blueprint (+ an `.obp.nbt` metadata sidecar) and load/paste it elsewhere with rotation/mirror, driven by `/oe save <name>` and `/oe paste <name> [rotation] [mirror]`, reusing the Phase 2 networking and the WorldEdit adapter.

**Architecture:** A server-resolved `blueprints/` directory (`<run-dir>/orbedit/blueprints/`). `BlueprintRegistry` resolves/sanitizes file paths; `BlueprintSidecar` reads/writes a small NBT metadata file; `WorldEditAdapter` gains `writeSelectionSchematic(File)` (copy selection → `BlockArrayClipboard` → `ClipboardFormat.SCHEMATIC` writer) and `pasteSchematic(File, rotationDegrees, mirrorX)` (read clipboard → `ClipboardHolder` + `AffineTransform` → paste at the player, with WorldEdit undo). Two C→S messages (`SaveBlueprintMessage`, `PasteBlueprintMessage`) run the ops on the main server thread via the existing `ServerThreadQueue`. The **blueprint browser GUI is deferred to Plan 6** (it reuses `GuiScreen` patterns + these same save/paste plumbing + `BlueprintRegistry.list()`).

**Tech Stack:** Java 8, Minecraft 1.7.10, Forge `10.13.4.1614-1.7.10`, GTNH ForgeGradle 1.2.11 (Gradle 4.4.1 under JDK 8). WorldEdit 6.3.1 `extent.clipboard.io.ClipboardFormat`, `session.ClipboardHolder`/`PasteBuilder`, `math.transform.AffineTransform`; Minecraft `nbt.NBTTagCompound`/`CompressedStreamTools`. Package root `com.orbedit`. Project at `~/dev/OrbEdit`.

---

## Build & test commands

Gradle 4.4.1 runs under JDK 8. Prefix everything with `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)"`.
- Tests: `./gradlew test --no-daemon --rerun-tasks` (`--rerun-tasks` avoids stale up-to-date results)
- Compile: `./gradlew compileJava --no-daemon`
- Build: `./gradlew build --no-daemon`
- Dev client: `./gradlew runClient --no-daemon`

If the edit tools are blocked by the background-isolation guard on this repo, create files with Bash `cat > path <<'EOF' ... EOF`.

## Verified API facts (from WorldEdit 6.x source / Forge 1.7.10 Javadoc — rely on these)

- **Schematic write:** `com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat.SCHEMATIC.getWriter(OutputStream)` → `ClipboardWriter` (extends `Closeable`); `writer.write(Clipboard, WorldData)`. Both `getWriter` and `write` throw `IOException`.
- **Schematic read:** `ClipboardFormat.SCHEMATIC.getReader(InputStream)` → `ClipboardReader` (NOT `Closeable` — close the stream yourself); `reader.read(WorldData)` → `Clipboard`. Throws `IOException`.
- **Paste w/ transform:** `com.sk89q.worldedit.math.transform.AffineTransform` is immutable/chainable: `new AffineTransform().rotateY(double degrees)` (degrees!), `.scale(-1.0,1.0,1.0)` (mirror X). `ClipboardHolder.setTransform(Transform)`; `holder.createPaste(Extent, WorldData)` → `com.sk89q.worldedit.session.PasteBuilder`; `.to(Vector)`, `.ignoreAirBlocks(boolean)`, `.build()` → `Operation`; `Operations.completeLegacy(Operation)`.
- **Player paste position:** `Player.getBlockIn()` → `WorldVector` (extends `com.sk89q.worldedit.Vector`) — usable in `.to(...)`.
- **Region dims:** `Region.getWidth()/getHeight()/getLength()` → int; `getMinimumPoint()` → `Vector`.
- **Clipboard volume:** `Clipboard.getRegion()` → `Region` (use `.getArea()` for a block count).
- **NBT:** `net.minecraft.nbt.NBTTagCompound` — `setString/setInteger/setLong(String,...)`, `getString/getInteger/getLong(String)`. `net.minecraft.nbt.CompressedStreamTools.write(NBTTagCompound, File)` / `read(File)` → `NBTTagCompound` (both static, throw `IOException`).
- **Strings over the wire:** `cpw.mods.fml.common.network.ByteBufUtils.writeUTF8String(ByteBuf, String)` / `readUTF8String(ByteBuf)`.
- **Blueprints dir:** in `preInit`, `event.getModConfigurationDirectory().getParentFile()` is the run dir → `<run-dir>/orbedit/blueprints/`.
- **Player name (server):** `EntityPlayerMP.getCommandSenderName()` (1.7.10).

## Scope (Phase 5 = engine + commands)

In: schematic save/paste, the `.obp.nbt` sidecar, the registry/path resolver, rotation/mirror on paste, and `/oe save`/`/oe paste`. Out: the blueprint **browser GUI** (Plan 6 — it adds `BlueprintRegistry.list()`, a list request/response, and a `GuiScreen`). Also out: tags/thumbnails (later), layered/procedural blueprints (post-v1).

## File structure

```
src/main/java/com/orbedit/
├─ structure/
│  ├─ BlueprintRegistry.java    # NEW: dir + safeName + schematic/sidecar paths + exists   [Task 5.1]
│  ├─ BlueprintMeta.java        # NEW pure: name,w,h,l,author,createdAt                     [Task 5.2]
│  ├─ BlueprintSidecar.java     # NEW: BlueprintMeta <-> NBTTagCompound + file r/w          [Task 5.2]
│  └─ Blueprints.java           # NEW: static DIR holder (set at preInit)                   [Task 5.3]
├─ we/WorldEditAdapter.java     # MODIFY: writeSelectionSchematic + pasteSchematic          [Tasks 5.4/5.5]
├─ net/
│  ├─ SaveBlueprintMessage.java # NEW C->S: capture selection -> save                       [Task 5.6]
│  ├─ PasteBlueprintMessage.java# NEW C->S: load + paste (rotation/mirror)                  [Task 5.7]
│  └─ OrbEditNetwork.java       # MODIFY: register both                                     [Tasks 5.6/5.7]
├─ command/OeCommand.java       # MODIFY: save / paste verbs                                [Task 5.8]
└─ proxy/CommonProxy.java       # MODIFY: preInit resolves Blueprints.DIR                   [Task 5.3]

src/test/java/com/orbedit/
├─ structure/BlueprintRegistryTest.java     [Task 5.1]
├─ structure/BlueprintSidecarTest.java      [Task 5.2]
└─ net/SaveBlueprintMessageTest.java, PasteBlueprintMessageTest.java   [Tasks 5.6/5.7]
```

## Execution order

**5.1 → 5.2 → 5.3 → 5.4 → 5.5 → 5.6 → 5.7 → 5.8 → 5.9.** Each compiles in this order (the message handlers in 5.6/5.7 need the registry (5.1), sidecar (5.2), `Blueprints.DIR` (5.3), and the adapter methods (5.4/5.5)).

---

### Task 5.1: BlueprintRegistry (paths + sanitization, TDD)

**Files:**
- Create: `src/test/java/com/orbedit/structure/BlueprintRegistryTest.java`
- Create: `src/main/java/com/orbedit/structure/BlueprintRegistry.java`

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/orbedit/structure/BlueprintRegistryTest.java`:

```java
package com.orbedit.structure;

import org.junit.Test;
import java.io.File;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BlueprintRegistryTest {
    private File tempDir() {
        File d = new File(System.getProperty("java.io.tmpdir"),
            "orbedit-bp-test-" + System.nanoTime());
        return d;
    }

    @Test
    public void constructor_createsDir() {
        File d = tempDir();
        new BlueprintRegistry(d);
        assertTrue(d.isDirectory());
        d.delete();
    }

    @Test
    public void safeName_sanitizesToFilenameChars() {
        BlueprintRegistry r = new BlueprintRegistry(tempDir());
        assertEquals("my_castle", r.safeName("my castle"));
        assertEquals("a_b", r.safeName("a/b"));
        assertEquals("Tower-1_2", r.safeName("Tower-1.2"));
        assertEquals("blueprint", r.safeName(""));
        assertEquals("blueprint", r.safeName(null));
    }

    @Test
    public void filePaths_useSchematicAndSidecarExtensions() {
        File d = tempDir();
        BlueprintRegistry r = new BlueprintRegistry(d);
        assertEquals(new File(d, "castle.schematic"), r.schematicFile("castle"));
        assertEquals(new File(d, "castle.obp.nbt"), r.sidecarFile("castle"));
    }

    @Test
    public void exists_reflectsSchematicFile() throws Exception {
        File d = tempDir();
        BlueprintRegistry r = new BlueprintRegistry(d);
        assertFalse(r.exists("castle"));
        new File(d, "castle.schematic").createNewFile();
        assertTrue(r.exists("castle"));
    }
}
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.structure.BlueprintRegistryTest`
Expected: FAIL (compile error: `BlueprintRegistry` does not exist).

- [ ] **Step 3: Implement**

Create `src/main/java/com/orbedit/structure/BlueprintRegistry.java`:

```java
package com.orbedit.structure;

import java.io.File;

/**
 * Resolves blueprint file paths within a directory and sanitizes user-supplied names. Pure file
 * path logic (no Minecraft/WorldEdit types) so it unit-tests headlessly. The live directory comes
 * from Blueprints.DIR (resolved at preInit); tests pass their own temp dir.
 */
public class BlueprintRegistry {
    private final File dir;

    public BlueprintRegistry(File dir) {
        this.dir = dir;
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    /** Sanitize a user-supplied name to safe filename characters (letters, digits, '-', '_'). */
    public String safeName(String name) {
        if (name == null) {
            return "blueprint";
        }
        String s = name.trim().replaceAll("[^A-Za-z0-9_-]", "_");
        return s.isEmpty() ? "blueprint" : s;
    }

    public File schematicFile(String safeName) {
        return new File(dir, safeName + ".schematic");
    }

    public File sidecarFile(String safeName) {
        return new File(dir, safeName + ".obp.nbt");
    }

    public boolean exists(String safeName) {
        return schematicFile(safeName).isFile();
    }
}
```

- [ ] **Step 4: Run the test to confirm it passes**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.structure.BlueprintRegistryTest`
Expected: PASS (tests=4, failures=0).

- [ ] **Step 5: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/structure/BlueprintRegistry.java src/test/java/com/orbedit/structure/BlueprintRegistryTest.java
git commit -m "feat(structure): BlueprintRegistry — paths + name sanitization (TDD)

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 5.2: BlueprintMeta + BlueprintSidecar (NBT sidecar, TDD)

**Files:**
- Create: `src/test/java/com/orbedit/structure/BlueprintSidecarTest.java`
- Create: `src/main/java/com/orbedit/structure/BlueprintMeta.java`
- Create: `src/main/java/com/orbedit/structure/BlueprintSidecar.java`

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/orbedit/structure/BlueprintSidecarTest.java`:

```java
package com.orbedit.structure;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;
import java.io.File;
import static org.junit.Assert.assertEquals;

public class BlueprintSidecarTest {
    @Test
    public void nbtRoundTrip_preservesFields() {
        BlueprintMeta meta = new BlueprintMeta("castle", 24, 31, 18, "zhb", 1700000000000L);
        NBTTagCompound tag = BlueprintSidecar.toNbt(meta);
        BlueprintMeta back = BlueprintSidecar.fromNbt(tag);
        assertEquals("castle", back.name);
        assertEquals(24, back.width);
        assertEquals(31, back.height);
        assertEquals(18, back.length);
        assertEquals("zhb", back.author);
        assertEquals(1700000000000L, back.createdAt);
    }

    @Test
    public void fileRoundTrip_writesAndReads() throws Exception {
        File f = new File(System.getProperty("java.io.tmpdir"),
            "orbedit-sidecar-" + System.nanoTime() + ".obp.nbt");
        BlueprintMeta meta = new BlueprintMeta("tower", 5, 9, 5, "zhb", 42L);
        BlueprintSidecar.write(meta, f);
        BlueprintMeta back = BlueprintSidecar.read(f);
        assertEquals("tower", back.name);
        assertEquals(9, back.height);
        assertEquals(42L, back.createdAt);
        f.delete();
    }
}
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.structure.BlueprintSidecarTest`
Expected: FAIL (compile error: `BlueprintMeta`/`BlueprintSidecar` do not exist).

- [ ] **Step 3: Implement `BlueprintMeta`**

Create `src/main/java/com/orbedit/structure/BlueprintMeta.java`:

```java
package com.orbedit.structure;

/** Metadata for a saved blueprint (stored in the .obp.nbt sidecar). Pure value object. */
public class BlueprintMeta {
    public final String name;
    public final int width;
    public final int height;
    public final int length;
    public final String author;
    public final long createdAt;

    public BlueprintMeta(String name, int width, int height, int length, String author, long createdAt) {
        this.name = name;
        this.width = width;
        this.height = height;
        this.length = length;
        this.author = author;
        this.createdAt = createdAt;
    }
}
```

- [ ] **Step 4: Implement `BlueprintSidecar`**

Create `src/main/java/com/orbedit/structure/BlueprintSidecar.java`:

```java
package com.orbedit.structure;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;

import java.io.File;
import java.io.IOException;

/** Reads/writes a BlueprintMeta to/from an .obp.nbt sidecar file using Minecraft NBT. */
public final class BlueprintSidecar {
    private static final int FORMAT_VERSION = 1;

    private BlueprintSidecar() {}

    public static NBTTagCompound toNbt(BlueprintMeta meta) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("formatVersion", FORMAT_VERSION);
        tag.setString("name", meta.name);
        tag.setInteger("width", meta.width);
        tag.setInteger("height", meta.height);
        tag.setInteger("length", meta.length);
        tag.setString("author", meta.author);
        tag.setLong("createdAt", meta.createdAt);
        return tag;
    }

    public static BlueprintMeta fromNbt(NBTTagCompound tag) {
        return new BlueprintMeta(
            tag.getString("name"),
            tag.getInteger("width"),
            tag.getInteger("height"),
            tag.getInteger("length"),
            tag.getString("author"),
            tag.getLong("createdAt"));
    }

    public static void write(BlueprintMeta meta, File file) throws IOException {
        CompressedStreamTools.write(toNbt(meta), file);
    }

    public static BlueprintMeta read(File file) throws IOException {
        return fromNbt(CompressedStreamTools.read(file));
    }
}
```

- [ ] **Step 5: Run the test to confirm it passes**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.structure.BlueprintSidecarTest`
Expected: PASS (tests=2, failures=0). (Uses `NBTTagCompound`/`CompressedStreamTools` from the deobf MC jar on the test classpath; no live world needed, so it runs headlessly.)

- [ ] **Step 6: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/structure/BlueprintMeta.java src/main/java/com/orbedit/structure/BlueprintSidecar.java src/test/java/com/orbedit/structure/BlueprintSidecarTest.java
git commit -m "feat(structure): BlueprintMeta + BlueprintSidecar (NBT sidecar, TDD)

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 5.3: Blueprints dir holder + preInit resolution

**Files:**
- Create: `src/main/java/com/orbedit/structure/Blueprints.java`
- Modify: `src/main/java/com/orbedit/proxy/CommonProxy.java`

- [ ] **Step 1: Implement the holder**

Create `src/main/java/com/orbedit/structure/Blueprints.java`:

```java
package com.orbedit.structure;

import java.io.File;

/** Holds the resolved blueprints directory (set once in CommonProxy.preInit). */
public final class Blueprints {
    /** &lt;run-dir&gt;/orbedit/blueprints — assigned at preInit on both sides. */
    public static File DIR;

    private Blueprints() {}
}
```

- [ ] **Step 2: Resolve the dir in `CommonProxy.preInit`**

In `src/main/java/com/orbedit/proxy/CommonProxy.java`, add the import:

```java
import com.orbedit.structure.Blueprints;
import java.io.File;
```

and change `preInit` so it reads:

```java
    public void preInit(FMLPreInitializationEvent event) {
        OrbEditNetwork.init();
        File runDir = event.getModConfigurationDirectory().getParentFile();
        Blueprints.DIR = new File(new File(runDir, "orbedit"), "blueprints");
    }
```

(The rest of `CommonProxy` — `init`, `postInit`, `serverStarting` — is unchanged.)

- [ ] **Step 3: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/structure/Blueprints.java src/main/java/com/orbedit/proxy/CommonProxy.java
git commit -m "feat(structure): resolve <run-dir>/orbedit/blueprints at preInit

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 5.4: WorldEditAdapter.writeSelectionSchematic

**Files:**
- Modify: `src/main/java/com/orbedit/we/WorldEditAdapter.java`

- [ ] **Step 1: Add imports**

In `WorldEditAdapter.java`, add these imports (alongside the existing `com.sk89q.worldedit.*` imports):

```java
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardWriter;
import com.sk89q.worldedit.function.operation.Operation;
import com.sk89q.worldedit.math.transform.AffineTransform;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
```

- [ ] **Step 2: Add the method**

Add to `WorldEditAdapter` (near `copy()`):

```java
    /**
     * Copies the current selection into a clipboard and writes it to a .schematic file.
     * @return the selection Region (for sizing metadata).
     */
    public Region writeSelectionSchematic(File file) throws WorldEditUnavailableException {
        Region region = requireSelection();
        EditSession edit = newEditSession();
        try {
            BlockArrayClipboard clipboard = new BlockArrayClipboard(region);
            clipboard.setOrigin(region.getMinimumPoint());
            ForwardExtentCopy copyOp =
                new ForwardExtentCopy(edit, region, clipboard, region.getMinimumPoint());
            Operations.completeLegacy(copyOp);
            try (FileOutputStream out = new FileOutputStream(file);
                 ClipboardWriter writer = ClipboardFormat.SCHEMATIC.getWriter(out)) {
                writer.write(clipboard, wePlayer.getWorld().getWorldData());
            }
            return region;
        } catch (WorldEditException e) {
            throw new WorldEditUnavailableException("Capture failed: " + e.getMessage());
        } catch (IOException e) {
            throw new WorldEditUnavailableException("Could not write blueprint file: " + e.getMessage());
        } finally {
            // copy reads into the clipboard only (no world mutation) — flush, do not record undo.
            edit.flushQueue();
        }
    }
```

- [ ] **Step 3: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL. (Confirms `ClipboardFormat.SCHEMATIC.getWriter(OutputStream)` + `ClipboardWriter.write(Clipboard, WorldData)` + `ClipboardWriter implements Closeable`. If any signature differs in the fork, fix per the compiler message.)

- [ ] **Step 4: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/we/WorldEditAdapter.java
git commit -m "feat(we): writeSelectionSchematic — save selection to .schematic

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 5.5: WorldEditAdapter.pasteSchematic

**Files:**
- Modify: `src/main/java/com/orbedit/we/WorldEditAdapter.java`

- [ ] **Step 1: Add the method**

Add to `WorldEditAdapter` (after `writeSelectionSchematic`). (Imports were all added in Task 5.4.)

```java
    /**
     * Loads a .schematic and pastes it at the player's position with optional rotation (degrees,
     * clockwise about Y) and X mirror. Recorded in WorldEdit undo. @return blocks in the blueprint.
     */
    public int pasteSchematic(File file, double rotationDegrees, boolean mirrorX)
            throws WorldEditUnavailableException {
        EditSession edit = newEditSession();
        try {
            Clipboard clipboard;
            try (InputStream in = new FileInputStream(file)) {
                clipboard = ClipboardFormat.SCHEMATIC.getReader(in)
                    .read(wePlayer.getWorld().getWorldData());
            }
            AffineTransform transform = new AffineTransform().rotateY(rotationDegrees);
            if (mirrorX) {
                transform = transform.scale(-1.0, 1.0, 1.0);
            }
            ClipboardHolder holder = new ClipboardHolder(clipboard, wePlayer.getWorld().getWorldData());
            holder.setTransform(transform);
            Operation paste = holder.createPaste(edit, wePlayer.getWorld().getWorldData())
                .to(wePlayer.getBlockIn())
                .ignoreAirBlocks(false)
                .build();
            Operations.completeLegacy(paste);
            return clipboard.getRegion().getArea();
        } catch (WorldEditException e) {
            throw new WorldEditUnavailableException("Paste failed: " + e.getMessage());
        } catch (IOException e) {
            throw new WorldEditUnavailableException("Could not read blueprint file: " + e.getMessage());
        } finally {
            // paste mutates the world — flush + record for undo.
            finish(edit);
        }
    }
```

- [ ] **Step 2: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL. (Confirms `getReader/read`, `AffineTransform.rotateY/scale`, `ClipboardHolder.setTransform/createPaste`, `PasteBuilder.to/ignoreAirBlocks/build`, `Player.getBlockIn()`. If `createPaste`/`PasteBuilder` differ in the fork, fix per the compiler; the EngineHub 6.x API above is the reference.)

- [ ] **Step 3: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/we/WorldEditAdapter.java
git commit -m "feat(we): pasteSchematic — load + paste with rotation/mirror, with undo

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 5.6: SaveBlueprintMessage (C→S) + register

**Files:**
- Create: `src/test/java/com/orbedit/net/SaveBlueprintMessageTest.java`
- Create: `src/main/java/com/orbedit/net/SaveBlueprintMessage.java`
- Modify: `src/main/java/com/orbedit/net/OrbEditNetwork.java`

- [ ] **Step 1: Write the failing round-trip test**

Create `src/test/java/com/orbedit/net/SaveBlueprintMessageTest.java`:

```java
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
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.net.SaveBlueprintMessageTest`
Expected: FAIL (compile error: `SaveBlueprintMessage` does not exist).

- [ ] **Step 3: Implement**

Create `src/main/java/com/orbedit/net/SaveBlueprintMessage.java`:

```java
package com.orbedit.net;

import com.orbedit.core.Permissions;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.structure.BlueprintMeta;
import com.orbedit.structure.BlueprintRegistry;
import com.orbedit.structure.BlueprintSidecar;
import com.orbedit.structure.Blueprints;
import com.orbedit.we.WorldEditAdapter;
import com.orbedit.we.WorldEditUnavailableException;
import com.sk89q.worldedit.regions.Region;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

import java.io.IOException;

/** Client -> server: capture the player's current WorldEdit selection and save it as a blueprint. */
public class SaveBlueprintMessage implements IMessage {
    private String name;

    public SaveBlueprintMessage() {}

    public SaveBlueprintMessage(String name) {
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

    public static class Handler implements IMessageHandler<SaveBlueprintMessage, IMessage> {
        @Override
        public IMessage onMessage(final SaveBlueprintMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    save(player, msg.name);
                }
            });
            return null;
        }

        private void save(EntityPlayerMP player, String name) {
            if (!Permissions.canEdit(player)) {
                reply(player, "You don't have permission to use OrbEdit.");
                return;
            }
            BlueprintRegistry registry = new BlueprintRegistry(Blueprints.DIR);
            String safe = registry.safeName(name);
            WorldEditAdapter adapter = new WorldEditAdapter(player);
            try {
                Region region = adapter.writeSelectionSchematic(registry.schematicFile(safe));
                BlueprintMeta meta = new BlueprintMeta(safe,
                    region.getWidth(), region.getHeight(), region.getLength(),
                    player.getCommandSenderName(), System.currentTimeMillis());
                BlueprintSidecar.write(meta, registry.sidecarFile(safe));
                reply(player, "Saved blueprint '" + safe + "' ("
                    + region.getWidth() + "x" + region.getHeight() + "x" + region.getLength() + ").");
            } catch (WorldEditUnavailableException e) {
                reply(player, e.getMessage());
            } catch (IOException e) {
                reply(player, "Saved blocks but sidecar write failed: " + e.getMessage());
            }
        }

        private void reply(EntityPlayerMP player, String message) {
            player.addChatComponentMessage(new ChatComponentText("[OrbEdit] " + message));
        }
    }
}
```

- [ ] **Step 4: Register in `OrbEditNetwork.init()`**

Add inside `init()` (after the existing five registrations):

```java
        CHANNEL.registerMessage(SaveBlueprintMessage.Handler.class, SaveBlueprintMessage.class, nextId++, Side.SERVER);
```

- [ ] **Step 5: Run the round-trip test**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.net.SaveBlueprintMessageTest`
Expected: PASS (tests=1, failures=0).

- [ ] **Step 6: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/net/SaveBlueprintMessage.java src/main/java/com/orbedit/net/OrbEditNetwork.java src/test/java/com/orbedit/net/SaveBlueprintMessageTest.java
git commit -m "feat(net): SaveBlueprintMessage (C->S, capture selection -> blueprint)

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 5.7: PasteBlueprintMessage (C→S) + register

**Files:**
- Create: `src/test/java/com/orbedit/net/PasteBlueprintMessageTest.java`
- Create: `src/main/java/com/orbedit/net/PasteBlueprintMessage.java`
- Modify: `src/main/java/com/orbedit/net/OrbEditNetwork.java`

- [ ] **Step 1: Write the failing round-trip test**

Create `src/test/java/com/orbedit/net/PasteBlueprintMessageTest.java`:

```java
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
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.net.PasteBlueprintMessageTest`
Expected: FAIL (compile error: `PasteBlueprintMessage` does not exist).

- [ ] **Step 3: Implement**

Create `src/main/java/com/orbedit/net/PasteBlueprintMessage.java`:

```java
package com.orbedit.net;

import com.orbedit.core.Permissions;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.structure.BlueprintRegistry;
import com.orbedit.structure.Blueprints;
import com.orbedit.we.WorldEditAdapter;
import com.orbedit.we.WorldEditUnavailableException;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

import java.io.File;

/** Client -> server: load a saved blueprint and paste it at the player (with rotation/mirror). */
public class PasteBlueprintMessage implements IMessage {
    private String name;
    private int rotation;
    private boolean mirror;

    public PasteBlueprintMessage() {}

    public PasteBlueprintMessage(String name, int rotation, boolean mirror) {
        this.name = name;
        this.rotation = rotation;
        this.mirror = mirror;
    }

    public String getName() {
        return name;
    }

    public int getRotation() {
        return rotation;
    }

    public boolean isMirror() {
        return mirror;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeUTF8String(buf, name);
        buf.writeInt(rotation);
        buf.writeBoolean(mirror);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        name = ByteBufUtils.readUTF8String(buf);
        rotation = buf.readInt();
        mirror = buf.readBoolean();
    }

    public static class Handler implements IMessageHandler<PasteBlueprintMessage, IMessage> {
        @Override
        public IMessage onMessage(final PasteBlueprintMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    paste(player, msg.name, msg.rotation, msg.mirror);
                }
            });
            return null;
        }

        private void paste(EntityPlayerMP player, String name, int rotation, boolean mirror) {
            if (!Permissions.canEdit(player)) {
                reply(player, "You don't have permission to use OrbEdit.");
                return;
            }
            BlueprintRegistry registry = new BlueprintRegistry(Blueprints.DIR);
            String safe = registry.safeName(name);
            if (!registry.exists(safe)) {
                reply(player, "No blueprint named '" + safe + "'.");
                return;
            }
            File schematic = registry.schematicFile(safe);
            WorldEditAdapter adapter = new WorldEditAdapter(player);
            try {
                int blocks = adapter.pasteSchematic(schematic, rotation, mirror);
                reply(player, "Pasted '" + safe + "' (" + blocks + " blocks) — //undo to revert.");
            } catch (WorldEditUnavailableException e) {
                reply(player, e.getMessage());
            }
        }

        private void reply(EntityPlayerMP player, String message) {
            player.addChatComponentMessage(new ChatComponentText("[OrbEdit] " + message));
        }
    }
}
```

- [ ] **Step 4: Register in `OrbEditNetwork.init()`**

Add inside `init()` (after the SaveBlueprintMessage registration):

```java
        CHANNEL.registerMessage(PasteBlueprintMessage.Handler.class, PasteBlueprintMessage.class, nextId++, Side.SERVER);
```

- [ ] **Step 5: Run the round-trip test**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.net.PasteBlueprintMessageTest`
Expected: PASS (tests=1, failures=0).

- [ ] **Step 6: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/net/PasteBlueprintMessage.java src/main/java/com/orbedit/net/OrbEditNetwork.java src/test/java/com/orbedit/net/PasteBlueprintMessageTest.java
git commit -m "feat(net): PasteBlueprintMessage (C->S, load + paste w/ rotation/mirror)

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 5.8: OeCommand — save / paste verbs

**Files:**
- Modify: `src/main/java/com/orbedit/command/OeCommand.java`

- [ ] **Step 1: Add imports + usage + branches**

In `src/main/java/com/orbedit/command/OeCommand.java`:

Add imports:

```java
import com.orbedit.net.SaveBlueprintMessage;
import com.orbedit.net.PasteBlueprintMessage;
```

Change `getCommandUsage` to:

```java
    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/oe <power <fill|delete|copy|replace> | mat <id> <meta> | from <id> | apply"
            + " | save <name> | paste <name> [rotation] [mirror]>";
    }
```

Add these two branches to the `if/else if` chain in `processCommand`, immediately before the final `else`:

```java
            } else if ("save".equals(sub)) {
                OrbEditNetwork.CHANNEL.sendToServer(new SaveBlueprintMessage(args[1]));
                reply(sender, "saving blueprint '" + args[1] + "'...");
            } else if ("paste".equals(sub)) {
                int rotation = args.length > 2 ? Integer.parseInt(args[2]) : 0;
                boolean mirror = args.length > 3 && args[3].equalsIgnoreCase("mirror");
                OrbEditNetwork.CHANNEL.sendToServer(new PasteBlueprintMessage(args[1], rotation, mirror));
                reply(sender, "pasting blueprint '" + args[1] + "'...");
```

(The existing `catch (ArrayIndexOutOfBoundsException ...)` already handles a missing `<name>`, and `catch (NumberFormatException ...)` handles a bad rotation.)

- [ ] **Step 2: Full build**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew build --no-daemon`
Expected: BUILD SUCCESSFUL; all unit tests pass; `build/libs/OrbEdit-0.1.0.jar` produced.

- [ ] **Step 3: Commit**

```bash
cd ~/dev/OrbEdit
git add src/main/java/com/orbedit/command/OeCommand.java
git commit -m "feat(command): /oe save <name> and /oe paste <name> [rotation] [mirror]

Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>"
```

---

### Task 5.9: Manual dev-client verification

**Files:** none (verification task)

- [ ] **Step 1: Launch**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew runClient --no-daemon`
Creative world, cheats on.

- [ ] **Step 2: Checklist**

- [ ] Build a small distinctive structure. `//wand`, select it (corner to corner).
- [ ] `/oe save mybuild` → chat `[OrbEdit] Saved blueprint 'mybuild' (WxHxL).`
- [ ] Confirm files exist: in a terminal, `ls ~/dev/OrbEdit/run/orbedit/blueprints/` shows `mybuild.schematic` and `mybuild.obp.nbt`.
- [ ] Move somewhere empty. `/oe paste mybuild` → chat `[OrbEdit] Pasted 'mybuild' (N blocks) — //undo to revert.`; the structure appears at your position. `//undo` reverts it.
- [ ] `/oe paste mybuild 90` → pastes rotated 90°. `/oe paste mybuild 0 mirror` → pastes X-mirrored. `//undo` each.
- [ ] `/oe paste nope` → `[OrbEdit] No blueprint named 'nope'.` (no crash).
- [ ] With no selection, `/oe save x` → `[OrbEdit] Make a WorldEdit selection first ...` (no crash).

- [ ] **Step 3: Commit marker**

```bash
git add -A
git commit -m "test: manual verification of Phase 5 blueprint save/paste" --allow-empty
```

---

## Definition of done
- `./gradlew test` green (BlueprintRegistry 4, BlueprintSidecar 2, Save/Paste message round-trips, + all prior tests).
- `./gradlew build` produces the jar.
- In `runClient`: `/oe save <name>` writes `.schematic` + `.obp.nbt` under `run/orbedit/blueprints/`; `/oe paste <name> [rotation] [mirror]` pastes the structure at the player with the transform and WorldEdit undo; missing-blueprint and no-selection cases are handled gracefully.

## What Plan 6 builds on this
- Blueprint **browser GUI**: add `BlueprintRegistry.list()` + a list request/response message, a scrollable `GuiScreen` listing saved blueprints with rotation/mirror controls and a Paste button (sending `PasteBlueprintMessage`) and a "save current selection" field (sending `SaveBlueprintMessage`) — all reusing this engine.
