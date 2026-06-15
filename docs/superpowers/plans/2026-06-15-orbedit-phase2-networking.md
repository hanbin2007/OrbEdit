# OrbEdit Phase 2 — Networking & Per-Player Session Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Introduce server-authoritative per-player OrbEdit state (active power + current material) and a client→server `SimpleNetworkWrapper` channel, so a client (a temporary `/oe` command now, the GUI later) sends *intents* and the server validates permissions and runs the power on the main server thread via the existing `WorldEditAdapter`.

**Architecture:** The client never edits the world. It sends `SetPowerMessage` / `SetMaterialMessage` / `ApplyPowerMessage` over the `orbedit` channel. Handlers run on the netty thread and only *enqueue* work onto a `ServerThreadQueue`, which is drained on `ServerTickEvent` (the main server thread) — this is the 1.7.10 substitute for `IThreadListener.addScheduledTask` (which does not exist until MC 1.8). On the main thread, `ApplyPowerMessage` checks permissions, reads the player's `PlayerSession`, and calls `WorldEditAdapter` (FILL/DELETE/COPY), so every edit still flows through WorldEdit's undo history.

**Tech Stack:** Java 8, Minecraft 1.7.10, Forge `10.13.4.1614-1.7.10`, GTNH ForgeGradle 1.2.11 (Gradle 4.4.1, run under JDK 8), JUnit 4.12 for pure-logic tests, `cpw.mods.fml.common.network.simpleimpl.*` (SimpleNetworkWrapper). Package root `com.orbedit`.

---

## Build & test commands (this toolchain)

Gradle 4.4.1 must run under **JDK 8**. Always prefix:

```bash
export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)"
```

- Compile: `./gradlew compileJava --no-daemon`
- Unit tests: `./gradlew test --no-daemon`
- Full build: `./gradlew build --no-daemon`
- Dev client (manual checks): `./gradlew runClient --no-daemon`

## Scope (Phase 2 only)

In scope: the networking channel, per-player session state, the main-thread queue, permission gating, and a temporary **client** `/oe` command to drive it. The networked powers wired this phase are **FILL, DELETE, COPY** — the ones needing zero or one material block. **REPLACE is intentionally deferred to Phase 3**, where the palette supplies the from-mask/to-pattern; wiring a single from-block now would be throwaway. The `WorldEditAdapter.replace(...)` method already exists and stays untouched. The old server-side `/oe_debug` command stays for now (removed in Phase 4 per the foundation plan).

## 1.7.10 threading note (important)

The Phase-2 spec line "schedule edits onto the main server thread via `IThreadListener`/`addScheduledTask`" assumed the 1.8+ API. **1.7.10 has no `IThreadListener` and `MinecraftServer` has no `addScheduledTask`.** The correct 1.7.10 pattern, used here, is a `ConcurrentLinkedQueue<Runnable>` drained from a `TickEvent.ServerTickEvent` handler (which runs on the main server thread).

## Testing philosophy

- **Pure logic → real JUnit tests (TDD):** `Power`, `PlayerSession`, `SessionManager`, `ServerThreadQueue` have **no Minecraft imports** and run headlessly. The message classes are tested via a `ByteBuf` serialization round-trip (netty only).
- **Minecraft integration → manual dev-client checklist:** the actual networking, ticking, permissions, and adapter calls are verified in `runClient` (Task 2.12), because they need a live server/player.

## File structure

```
src/main/java/com/orbedit/
├─ core/
│  ├─ Power.java                 # enum FILL, DELETE, COPY (+ fromName)            [Task 2.2]
│  ├─ PlayerSession.java         # per-player: activePower + material(id,meta)     [Task 2.3]
│  ├─ SessionManager.java        # UUID -> PlayerSession (get-or-create, remove)   [Task 2.4]
│  ├─ ServerThreadQueue.java     # netty->main-thread Runnable queue (drain)       [Task 2.5]
│  ├─ Permissions.java           # canEdit(player) gate                            [Task 2.6]
│  └─ OrbEditServerEvents.java   # ServerTick drain + logout session cleanup       [Task 2.10]
├─ net/
│  ├─ OrbEditNetwork.java        # SimpleNetworkWrapper "orbedit" + registration   [Task 2.7]
│  ├─ SetPowerMessage.java       # C->S set active power                           [Task 2.7]
│  ├─ SetMaterialMessage.java    # C->S set material                              [Task 2.8]
│  └─ ApplyPowerMessage.java     # C->S apply active power to selection            [Task 2.9]
└─ command/
   └─ OeCommand.java             # CLIENT /oe command -> sends messages            [Task 2.11]

src/test/java/com/orbedit/
├─ core/PowerTest.java, PlayerSessionTest.java, SessionManagerTest.java, ServerThreadQueueTest.java
└─ net/SetPowerMessageTest.java, SetMaterialMessageTest.java

Modified: build.gradle (junit), proxy/CommonProxy.java, proxy/ClientProxy.java
```

---

### Task 2.1: Add JUnit and verify the test harness runs

**Files:**
- Modify: `build.gradle`
- Create: `src/test/java/com/orbedit/HarnessSmokeTest.java`

- [ ] **Step 1: Add the JUnit test dependency**

In `build.gradle`, change the `dependencies { ... }` block to add a test dependency (keep the two `compile` lines exactly as they are):

```gradle
dependencies {
    // GTNH ForgeGradle 1.2.11 has no deobfCompile; the FalsePattern :dev jars are already
    // deobfuscated, so plain `compile` works and lands on the runtime classpath runClient uses.
    compile "com.falsepattern:falsepatternlib-mc1.7.10:${project.fplib_version}:dev"
    compile "com.falsepattern:worldedit-mc1.7.10:${project.worldedit_version}:dev"

    testImplementation "junit:junit:4.12"
}
```

- [ ] **Step 2: Write a trivial smoke test**

Create `src/test/java/com/orbedit/HarnessSmokeTest.java`:

```java
package com.orbedit;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class HarnessSmokeTest {
    @Test
    public void junitRuns() {
        assertEquals(2, 1 + 1);
    }
}
```

- [ ] **Step 3: Run the test task to prove the harness works**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon`
Expected: BUILD SUCCESSFUL; `HarnessSmokeTest > junitRuns PASSED` (or no failures). If the `test` task cannot resolve JUnit or fails to start, STOP and report — the rest of the plan's TDD steps depend on `./gradlew test` working.

- [ ] **Step 4: Commit**

```bash
git add build.gradle src/test/java/com/orbedit/HarnessSmokeTest.java
git commit -m "test: add JUnit 4.12 and verify the test harness runs"
```

---

### Task 2.2: Power enum (TDD)

**Files:**
- Create: `src/test/java/com/orbedit/core/PowerTest.java`
- Create: `src/main/java/com/orbedit/core/Power.java`

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/orbedit/core/PowerTest.java`:

```java
package com.orbedit.core;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class PowerTest {
    @Test
    public void fromName_isCaseInsensitive() {
        assertEquals(Power.FILL, Power.fromName("fill"));
        assertEquals(Power.FILL, Power.fromName("FILL"));
        assertEquals(Power.COPY, Power.fromName("Copy"));
    }

    @Test
    public void fromName_unknownOrNullReturnsNull() {
        assertNull(Power.fromName("explode"));
        assertNull(Power.fromName(null));
    }
}
```

- [ ] **Step 2: Run it to confirm it fails to compile/pass**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.core.PowerTest`
Expected: FAILS (compile error: `Power` does not exist).

- [ ] **Step 3: Implement `Power`**

Create `src/main/java/com/orbedit/core/Power.java`:

```java
package com.orbedit.core;

/**
 * Build operations OrbEdit exposes. Phase 2 wires FILL/DELETE/COPY through the networked path;
 * REPLACE is added in Phase 3 alongside the palette (which supplies its from-mask).
 */
public enum Power {
    FILL, DELETE, COPY;

    /** Case-insensitive lookup by enum name; returns null if there is no match. */
    public static Power fromName(String name) {
        if (name == null) {
            return null;
        }
        for (Power p : values()) {
            if (p.name().equalsIgnoreCase(name)) {
                return p;
            }
        }
        return null;
    }
}
```

- [ ] **Step 4: Run the test to confirm it passes**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.core.PowerTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/orbedit/core/Power.java src/test/java/com/orbedit/core/PowerTest.java
git commit -m "feat(core): Power enum (FILL/DELETE/COPY) with case-insensitive fromName"
```

---

### Task 2.3: PlayerSession (TDD)

**Files:**
- Create: `src/test/java/com/orbedit/core/PlayerSessionTest.java`
- Create: `src/main/java/com/orbedit/core/PlayerSession.java`

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/orbedit/core/PlayerSessionTest.java`:

```java
package com.orbedit.core;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class PlayerSessionTest {
    @Test
    public void defaults_areFillAndStone() {
        PlayerSession s = new PlayerSession();
        assertEquals(Power.FILL, s.getActivePower());
        assertEquals(1, s.getMaterialId());   // 1 = stone
        assertEquals(0, s.getMaterialMeta());
    }

    @Test
    public void setters_updateState() {
        PlayerSession s = new PlayerSession();
        s.setActivePower(Power.COPY);
        s.setMaterial(5, 2);
        assertEquals(Power.COPY, s.getActivePower());
        assertEquals(5, s.getMaterialId());
        assertEquals(2, s.getMaterialMeta());
    }
}
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.core.PlayerSessionTest`
Expected: FAILS (compile error: `PlayerSession` does not exist).

- [ ] **Step 3: Implement `PlayerSession`**

Create `src/main/java/com/orbedit/core/PlayerSession.java`:

```java
package com.orbedit.core;

/**
 * Server-authoritative per-player OrbEdit state. Mutated and read only on the main server thread
 * (network handlers enqueue mutations via ServerThreadQueue).
 */
public class PlayerSession {
    private Power activePower = Power.FILL;
    private int materialId = 1; // stone
    private int materialMeta = 0;

    public Power getActivePower() {
        return activePower;
    }

    public void setActivePower(Power power) {
        this.activePower = power;
    }

    public int getMaterialId() {
        return materialId;
    }

    public int getMaterialMeta() {
        return materialMeta;
    }

    public void setMaterial(int id, int meta) {
        this.materialId = id;
        this.materialMeta = meta;
    }
}
```

- [ ] **Step 4: Run the test to confirm it passes**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.core.PlayerSessionTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/orbedit/core/PlayerSession.java src/test/java/com/orbedit/core/PlayerSessionTest.java
git commit -m "feat(core): PlayerSession (active power + material) with defaults"
```

---

### Task 2.4: SessionManager (TDD)

**Files:**
- Create: `src/test/java/com/orbedit/core/SessionManagerTest.java`
- Create: `src/main/java/com/orbedit/core/SessionManager.java`

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/orbedit/core/SessionManagerTest.java`:

```java
package com.orbedit.core;

import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;

public class SessionManagerTest {
    @Test
    public void get_createsThenReturnsSameInstancePerPlayer() {
        SessionManager m = new SessionManager();
        UUID id = UUID.randomUUID();
        PlayerSession first = m.get(id);
        assertNotNull(first);
        assertSame(first, m.get(id));
        assertEquals(1, m.size());
    }

    @Test
    public void get_distinctPlayersGetDistinctSessions() {
        SessionManager m = new SessionManager();
        assertNotSame(m.get(UUID.randomUUID()), m.get(UUID.randomUUID()));
        assertEquals(2, m.size());
    }

    @Test
    public void remove_dropsSession() {
        SessionManager m = new SessionManager();
        UUID id = UUID.randomUUID();
        m.get(id);
        m.remove(id);
        assertEquals(0, m.size());
    }
}
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.core.SessionManagerTest`
Expected: FAILS (compile error: `SessionManager` does not exist).

- [ ] **Step 3: Implement `SessionManager`**

Create `src/main/java/com/orbedit/core/SessionManager.java`:

```java
package com.orbedit.core;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One PlayerSession per player UUID. Server-side. Mutated on the main server thread; the
 * concurrent map is defensive insurance against any stray off-thread read.
 */
public class SessionManager {
    /** Live instance used by message handlers and event hooks. Tests construct their own. */
    public static final SessionManager INSTANCE = new SessionManager();

    private final Map<UUID, PlayerSession> sessions = new ConcurrentHashMap<UUID, PlayerSession>();

    /** Returns the player's session, creating it on first access. */
    public PlayerSession get(UUID playerId) {
        PlayerSession session = sessions.get(playerId);
        if (session == null) {
            session = new PlayerSession();
            sessions.put(playerId, session);
        }
        return session;
    }

    /** Drops a player's session (call on logout). */
    public void remove(UUID playerId) {
        sessions.remove(playerId);
    }

    /** Number of live sessions (test/utility). */
    public int size() {
        return sessions.size();
    }
}
```

- [ ] **Step 4: Run the test to confirm it passes**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.core.SessionManagerTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/orbedit/core/SessionManager.java src/test/java/com/orbedit/core/SessionManagerTest.java
git commit -m "feat(core): SessionManager (UUID -> PlayerSession, get-or-create/remove)"
```

---

### Task 2.5: ServerThreadQueue (TDD)

**Files:**
- Create: `src/test/java/com/orbedit/core/ServerThreadQueueTest.java`
- Create: `src/main/java/com/orbedit/core/ServerThreadQueue.java`

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/orbedit/core/ServerThreadQueueTest.java`:

```java
package com.orbedit.core;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.assertEquals;

public class ServerThreadQueueTest {
    @Test
    public void drain_runsTasksInFifoOrderThenEmpties() {
        ServerThreadQueue.drain(); // clear anything left by other tests (static queue)
        final List<Integer> order = new ArrayList<Integer>();
        ServerThreadQueue.enqueue(new Runnable() {
            public void run() { order.add(1); }
        });
        ServerThreadQueue.enqueue(new Runnable() {
            public void run() { order.add(2); }
        });
        assertEquals(2, ServerThreadQueue.pending());

        ServerThreadQueue.drain();

        assertEquals("[1, 2]", order.toString());
        assertEquals(0, ServerThreadQueue.pending());
    }
}
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.core.ServerThreadQueueTest`
Expected: FAILS (compile error: `ServerThreadQueue` does not exist).

- [ ] **Step 3: Implement `ServerThreadQueue`**

Create `src/main/java/com/orbedit/core/ServerThreadQueue.java`:

```java
package com.orbedit.core;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Runnables enqueued from the network (netty) thread and drained on the main server thread.
 * 1.7.10 has no IThreadListener/addScheduledTask, so OrbEditServerEvents drains this queue from
 * TickEvent.ServerTickEvent. Always enqueue work that touches the world; never run it on netty.
 */
public final class ServerThreadQueue {
    private static final Queue<Runnable> QUEUE = new ConcurrentLinkedQueue<Runnable>();

    private ServerThreadQueue() {}

    public static void enqueue(Runnable task) {
        QUEUE.add(task);
    }

    /** Runs and removes every queued task in FIFO order. Call only on the main server thread. */
    public static void drain() {
        Runnable task;
        while ((task = QUEUE.poll()) != null) {
            task.run();
        }
    }

    /** Number of queued-but-not-yet-run tasks (test/utility). */
    public static int pending() {
        return QUEUE.size();
    }
}
```

- [ ] **Step 4: Run the test to confirm it passes**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.core.ServerThreadQueueTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/orbedit/core/ServerThreadQueue.java src/test/java/com/orbedit/core/ServerThreadQueueTest.java
git commit -m "feat(core): ServerThreadQueue (netty->main-thread, tick-drained)"
```

---

### Task 2.6: Permissions gate

**Files:**
- Create: `src/main/java/com/orbedit/core/Permissions.java`

This touches Minecraft types, so it is verified in the manual checklist (Task 2.12), not a unit test.

- [ ] **Step 1: Implement `Permissions`**

Create `src/main/java/com/orbedit/core/Permissions.java`:

```java
package com.orbedit.core;

import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Central "may this player use OrbEdit powers?" gate. Op-level 2 matches the /oe_debug requirement
 * and returns true for the host in single-player. Phase 6 will harden this (config, WorldEdit perms).
 */
public final class Permissions {
    private Permissions() {}

    public static boolean canEdit(EntityPlayerMP player) {
        // ICommandSender.canCommandSenderUseCommand(permLevel, commandName) — 1.7.10 signature.
        return player.canCommandSenderUseCommand(2, "orbedit");
    }
}
```

- [ ] **Step 2: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/orbedit/core/Permissions.java
git commit -m "feat(core): Permissions.canEdit gate (op-level 2)"
```

---

### Task 2.7: Network channel + SetPowerMessage (round-trip test + handler)

**Files:**
- Create: `src/test/java/com/orbedit/net/SetPowerMessageTest.java`
- Create: `src/main/java/com/orbedit/net/SetPowerMessage.java`
- Create: `src/main/java/com/orbedit/net/OrbEditNetwork.java`

- [ ] **Step 1: Write the failing serialization test**

Create `src/test/java/com/orbedit/net/SetPowerMessageTest.java`:

```java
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
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.net.SetPowerMessageTest`
Expected: FAILS (compile error: `SetPowerMessage` does not exist).

- [ ] **Step 3: Implement `SetPowerMessage` (message + handler)**

Create `src/main/java/com/orbedit/net/SetPowerMessage.java`:

```java
package com.orbedit.net;

import com.orbedit.core.PlayerSession;
import com.orbedit.core.Power;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.core.SessionManager;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

/** Client -> server: set the player's active power. */
public class SetPowerMessage implements IMessage {
    private int powerOrdinal;

    public SetPowerMessage() {}

    public SetPowerMessage(Power power) {
        this.powerOrdinal = power.ordinal();
    }

    public int getPowerOrdinal() {
        return powerOrdinal;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(powerOrdinal);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        powerOrdinal = buf.readInt();
    }

    public static class Handler implements IMessageHandler<SetPowerMessage, IMessage> {
        @Override
        public IMessage onMessage(final SetPowerMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    Power[] powers = Power.values();
                    if (msg.powerOrdinal < 0 || msg.powerOrdinal >= powers.length) {
                        return;
                    }
                    PlayerSession session = SessionManager.INSTANCE.get(player.getUniqueID());
                    session.setActivePower(powers[msg.powerOrdinal]);
                }
            });
            return null;
        }
    }
}
```

- [ ] **Step 4: Implement the channel `OrbEditNetwork`**

Create `src/main/java/com/orbedit/net/OrbEditNetwork.java`. It registers only `SetPowerMessage` now; Tasks 2.8 and 2.9 add their own registration lines, so each task compiles independently.

```java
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

    /** Registers all messages. Tasks 2.8/2.9 append their registration lines here. */
    public static void init() {
        CHANNEL.registerMessage(SetPowerMessage.Handler.class, SetPowerMessage.class, nextId++, Side.SERVER);
    }
}
```

- [ ] **Step 5: Run the SetPowerMessage round-trip test**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.net.SetPowerMessageTest`
Expected: PASS (the whole source set compiles — `OrbEditNetwork` references only `SetPowerMessage`).

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/orbedit/net/SetPowerMessage.java src/main/java/com/orbedit/net/OrbEditNetwork.java src/test/java/com/orbedit/net/SetPowerMessageTest.java
git commit -m "feat(net): orbedit channel + SetPowerMessage (C->S, session-state intent)"
```

---

### Task 2.8: SetMaterialMessage (round-trip test + handler)

**Files:**
- Create: `src/test/java/com/orbedit/net/SetMaterialMessageTest.java`
- Create: `src/main/java/com/orbedit/net/SetMaterialMessage.java`
- Modify: `src/main/java/com/orbedit/net/OrbEditNetwork.java` (register the new message)

- [ ] **Step 1: Write the failing serialization test**

Create `src/test/java/com/orbedit/net/SetMaterialMessageTest.java`:

```java
package com.orbedit.net;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class SetMaterialMessageTest {
    @Test
    public void roundTrip_preservesBlockIdAndMeta() {
        SetMaterialMessage out = new SetMaterialMessage(35, 14); // wool, red
        ByteBuf buf = Unpooled.buffer();
        out.toBytes(buf);

        SetMaterialMessage in = new SetMaterialMessage();
        in.fromBytes(buf);

        assertEquals(35, in.getBlockId());
        assertEquals(14, in.getMeta());
    }
}
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.net.SetMaterialMessageTest`
Expected: FAILS (compile error: `SetMaterialMessage` does not exist).

- [ ] **Step 3: Implement `SetMaterialMessage` (message + handler)**

Create `src/main/java/com/orbedit/net/SetMaterialMessage.java`:

```java
package com.orbedit.net;

import com.orbedit.core.ServerThreadQueue;
import com.orbedit.core.SessionManager;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

/** Client -> server: set the player's current material (block id + metadata). */
public class SetMaterialMessage implements IMessage {
    private int blockId;
    private int meta;

    public SetMaterialMessage() {}

    public SetMaterialMessage(int blockId, int meta) {
        this.blockId = blockId;
        this.meta = meta;
    }

    public int getBlockId() {
        return blockId;
    }

    public int getMeta() {
        return meta;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(blockId);
        buf.writeInt(meta);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        blockId = buf.readInt();
        meta = buf.readInt();
    }

    public static class Handler implements IMessageHandler<SetMaterialMessage, IMessage> {
        @Override
        public IMessage onMessage(final SetMaterialMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    SessionManager.INSTANCE.get(player.getUniqueID()).setMaterial(msg.blockId, msg.meta);
                }
            });
            return null;
        }
    }
}
```

- [ ] **Step 4: Register the message in `OrbEditNetwork.init()`**

In `src/main/java/com/orbedit/net/OrbEditNetwork.java`, add the second registration line inside `init()` so it reads:

```java
    public static void init() {
        CHANNEL.registerMessage(SetPowerMessage.Handler.class, SetPowerMessage.class, nextId++, Side.SERVER);
        CHANNEL.registerMessage(SetMaterialMessage.Handler.class, SetMaterialMessage.class, nextId++, Side.SERVER);
    }
```

- [ ] **Step 5: Run the round-trip test**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --tests com.orbedit.net.SetMaterialMessageTest`
Expected: PASS (source set compiles — `OrbEditNetwork` now references SetPower + SetMaterial only).

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/orbedit/net/SetMaterialMessage.java src/main/java/com/orbedit/net/OrbEditNetwork.java src/test/java/com/orbedit/net/SetMaterialMessageTest.java
git commit -m "feat(net): SetMaterialMessage (C->S, sets session material)"
```

---

### Task 2.9: ApplyPowerMessage (handler; integration verified manually)

**Files:**
- Create: `src/main/java/com/orbedit/net/ApplyPowerMessage.java`
- Modify: `src/main/java/com/orbedit/net/OrbEditNetwork.java` (register the new message)

- [ ] **Step 1: Implement `ApplyPowerMessage` (empty payload + handler)**

Create `src/main/java/com/orbedit/net/ApplyPowerMessage.java`:

```java
package com.orbedit.net;

import com.orbedit.core.Permissions;
import com.orbedit.core.PlayerSession;
import com.orbedit.core.ServerThreadQueue;
import com.orbedit.core.SessionManager;
import com.orbedit.we.WorldEditAdapter;
import com.orbedit.we.WorldEditUnavailableException;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentText;

/** Client -> server: apply the player's active power to their current WorldEdit selection. */
public class ApplyPowerMessage implements IMessage {
    public ApplyPowerMessage() {}

    @Override
    public void toBytes(ByteBuf buf) {
        // no payload; the server uses the player's stored session state
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        // no payload
    }

    public static class Handler implements IMessageHandler<ApplyPowerMessage, IMessage> {
        @Override
        public IMessage onMessage(ApplyPowerMessage msg, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ServerThreadQueue.enqueue(new Runnable() {
                @Override
                public void run() {
                    apply(player);
                }
            });
            return null;
        }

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
                    case FILL:
                        changed = adapter.fill(session.getMaterialId(), session.getMaterialMeta());
                        break;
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

        private void reply(EntityPlayerMP player, String message) {
            player.addChatComponentMessage(new ChatComponentText("[OrbEdit] " + message));
        }
    }
}
```

- [ ] **Step 2: Register the message in `OrbEditNetwork.init()`**

In `src/main/java/com/orbedit/net/OrbEditNetwork.java`, add the third registration line inside `init()` so it reads:

```java
    public static void init() {
        CHANNEL.registerMessage(SetPowerMessage.Handler.class, SetPowerMessage.class, nextId++, Side.SERVER);
        CHANNEL.registerMessage(SetMaterialMessage.Handler.class, SetMaterialMessage.class, nextId++, Side.SERVER);
        CHANNEL.registerMessage(ApplyPowerMessage.Handler.class, ApplyPowerMessage.class, nextId++, Side.SERVER);
    }
```

- [ ] **Step 3: Compile and run all tests so far**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon`
Expected: BUILD SUCCESSFUL; all tests pass (HarnessSmoke, Power, PlayerSession, SessionManager, ServerThreadQueue, SetPowerMessage, SetMaterialMessage). The whole source set (incl. `OrbEditNetwork` registering all three messages) now compiles.

- [ ] **Step 4: Commit**

```bash
git add src/main/java/com/orbedit/net/ApplyPowerMessage.java src/main/java/com/orbedit/net/OrbEditNetwork.java
git commit -m "feat(net): ApplyPowerMessage (C->S, runs power via adapter on main thread)"
```

---

### Task 2.10: Server events — tick drain + logout cleanup

**Files:**
- Create: `src/main/java/com/orbedit/core/OrbEditServerEvents.java`

- [ ] **Step 1: Implement `OrbEditServerEvents`**

Create `src/main/java/com/orbedit/core/OrbEditServerEvents.java`:

```java
package com.orbedit.core;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Drains queued main-thread work each server tick (ServerThreadQueue) and clears a player's session
 * when they log out. Registered on the FML event bus in CommonProxy.init.
 */
public class OrbEditServerEvents {
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ServerThreadQueue.drain();
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        SessionManager.INSTANCE.remove(event.player.getUniqueID());
    }
}
```

- [ ] **Step 2: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/orbedit/core/OrbEditServerEvents.java
git commit -m "feat(core): OrbEditServerEvents (tick drain + logout session cleanup)"
```

---

### Task 2.11: Wire-up — proxies register channel, events, and the client /oe command

**Files:**
- Create: `src/main/java/com/orbedit/command/OeCommand.java`
- Modify: `src/main/java/com/orbedit/proxy/CommonProxy.java`
- Modify: `src/main/java/com/orbedit/proxy/ClientProxy.java`

- [ ] **Step 1: Implement the client `OeCommand`**

Create `src/main/java/com/orbedit/command/OeCommand.java`:

```java
package com.orbedit.command;

import com.orbedit.core.Power;
import com.orbedit.net.ApplyPowerMessage;
import com.orbedit.net.OrbEditNetwork;
import com.orbedit.net.SetMaterialMessage;
import com.orbedit.net.SetPowerMessage;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;

import java.util.Arrays;
import java.util.List;

/**
 * CLIENT-side command that drives the networked path (registered via ClientCommandHandler):
 *   /oe power <fill|delete|copy>   -> SetPowerMessage
 *   /oe mat <id> <meta>            -> SetMaterialMessage
 *   /oe apply                      -> ApplyPowerMessage
 * Server feedback (block counts / errors) arrives as a chat message from the server.
 * REPLACE arrives in Phase 3 with the palette.
 */
public class OeCommand extends CommandBase {
    @Override
    public String getCommandName() {
        return "oe";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/oe <power <fill|delete|copy> | mat <id> <meta> | apply>";
    }

    @Override
    public List getCommandAliases() { // raw List to match CommandBase's 1.7.10 signature
        return Arrays.asList("orbedit");
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true; // client command; the server gates the actual edit via Permissions
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 0) {
            reply(sender, getCommandUsage(sender));
            return;
        }
        String sub = args[0].toLowerCase();
        try {
            if ("power".equals(sub)) {
                Power power = Power.fromName(args[1]);
                if (power == null) {
                    reply(sender, "Unknown power. Use fill|delete|copy.");
                    return;
                }
                OrbEditNetwork.CHANNEL.sendToServer(new SetPowerMessage(power));
                reply(sender, "power -> " + power.name().toLowerCase());
            } else if ("mat".equals(sub)) {
                OrbEditNetwork.CHANNEL.sendToServer(
                    new SetMaterialMessage(Integer.parseInt(args[1]), Integer.parseInt(args[2])));
                reply(sender, "material -> " + args[1] + ":" + args[2]);
            } else if ("apply".equals(sub)) {
                OrbEditNetwork.CHANNEL.sendToServer(new ApplyPowerMessage());
            } else {
                reply(sender, getCommandUsage(sender));
            }
        } catch (ArrayIndexOutOfBoundsException e) {
            reply(sender, "Missing args. " + getCommandUsage(sender));
        } catch (NumberFormatException e) {
            reply(sender, "id/meta must be integers. " + getCommandUsage(sender));
        }
    }

    private void reply(ICommandSender sender, String message) {
        sender.addChatMessage(new ChatComponentText("[OrbEdit] " + message));
    }
}
```

- [ ] **Step 2: Update `CommonProxy` to init the channel and register events**

Replace the entire contents of `src/main/java/com/orbedit/proxy/CommonProxy.java` with:

```java
package com.orbedit.proxy;

import com.orbedit.command.DebugCommand;
import com.orbedit.core.OrbEditServerEvents;
import com.orbedit.net.OrbEditNetwork;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;

public class CommonProxy {
    public void preInit(FMLPreInitializationEvent event) {
        OrbEditNetwork.init();
    }

    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance().bus().register(new OrbEditServerEvents());
    }

    public void postInit(FMLPostInitializationEvent event) {}

    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new DebugCommand());
    }
}
```

- [ ] **Step 3: Update `ClientProxy` to register the `/oe` command**

Replace the entire contents of `src/main/java/com/orbedit/proxy/ClientProxy.java` with:

```java
package com.orbedit.proxy;

import com.orbedit.command.OeCommand;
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
    }

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        super.postInit(event);
    }
}
```

- [ ] **Step 4: Full build + tests**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew build --no-daemon`
Expected: BUILD SUCCESSFUL; all unit tests pass; `build/libs/OrbEdit-0.1.0.jar` produced.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/orbedit/command/OeCommand.java src/main/java/com/orbedit/proxy/CommonProxy.java src/main/java/com/orbedit/proxy/ClientProxy.java
git commit -m "feat: wire OrbEdit channel + server events + client /oe command"
```

---

### Task 2.12: Manual dev-client verification

**Files:** none (verification task)

- [ ] **Step 1: Launch the dev client**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew runClient --no-daemon`
Then: Singleplayer → Create New World → Creative, **Allow Cheats: ON**.

- [ ] **Step 2: Run the networked checklist**

- [ ] `//wand`, then left-click + right-click to select a small cuboid.
- [ ] `/oe power fill` → chat shows `[OrbEdit] power -> fill`.
- [ ] `/oe mat 1 0` → chat shows `[OrbEdit] material -> 1:0`.
- [ ] `/oe apply` → chat shows `[OrbEdit] fill affected N blocks.` (N = selection volume) and the region fills with stone. **This proves client→server intent → main-thread queue → adapter.**
- [ ] `//undo` (WorldEdit) reverts the fill — confirms edits are in WE history.
- [ ] `/oe power delete` then `/oe apply` → region clears; `//undo` restores.
- [ ] `/oe power copy` then `/oe apply` → `copy affected N blocks`; then WorldEdit `//paste` pastes it elsewhere.
- [ ] With NO selection, `/oe apply` → `[OrbEdit] Make a WorldEdit selection first ...` (no crash).
- [ ] The old `/oe_debug fill 1 0` still works (unchanged direct path).

- [ ] **Step 3: Commit a marker**

```bash
git add -A
git commit -m "test: manual verification of Phase 2 networked powers (fill/delete/copy)" --allow-empty
```

---

## Definition of done

- `./gradlew test` green (Power, PlayerSession, SessionManager, ServerThreadQueue, SetPowerMessage, SetMaterialMessage, harness).
- `./gradlew build` produces the jar.
- In `runClient`: `/oe power … / mat … / apply` performs FILL/DELETE/COPY on the WorldEdit selection via the networked, server-authoritative, main-thread path, with WorldEdit undo intact, and permission-gated.
- Per-player session persists across commands and is cleared on logout.

## What Phase 3 builds on this
- Replace the single `material(id,meta)` with a 16-slot weighted **Palette** mapped to a WorldEdit `RandomPattern`; add **REPLACE** (palette → mask + pattern).
- Replace the `/oe` command trigger with the **palette grid GUI** sending the same `Apply`/state messages (the network layer here is reused as-is).
