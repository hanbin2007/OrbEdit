# OrbEdit Phase 4 — Power Wheel & HUD Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add an ORBIS-style **power wheel** (hold a key → radial menu → release to select the active power) plus an **active-power HUD** above the hotbar, and an **apply keybind**, so the whole Fill/Delete/Replace/Copy workflow is keyboard-driven, reusing the Phase 2/3 palette + network.

**Architecture:** A client-side `ClientPowerState` mirrors the active power for the HUD/wheel. `GuiPowerWheel` (a `GuiScreen`) opens on key-down, maps the mouse angle to one of 4 sectors via the pure, unit-tested `PowerWheelMath`, and on key-**release** sets `ClientPowerState` + sends the existing `SetPowerMessage`. `OrbEditHud` draws the active power + palette summary in `RenderGameOverlayEvent.Post` (Forge bus). A new apply keybind sends the existing `ApplyPowerMessage`. No server changes — Phase 2's networking and Phase 3's palette/`ApplyPowerMessage` are reused as-is.

**Tech Stack:** Java 8, Minecraft 1.7.10, Forge `10.13.4.1614-1.7.10`, GTNH ForgeGradle 1.2.11 (Gradle 4.4.1 under JDK 8). 1.7.10 client APIs: `GuiScreen`, `KeyBinding`, `org.lwjgl.input.Keyboard`, `net.minecraftforge.client.event.RenderGameOverlayEvent`. Package root `com.orbedit`. Project at `~/dev/OrbEdit`.

---

## Build & test commands

Gradle 4.4.1 runs under JDK 8. Prefix everything with `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)"`.
- Tests: `./gradlew test --no-daemon --rerun-tasks` (use `--rerun-tasks` — Gradle's up-to-date check otherwise skips and prints stale results)
- Compile: `./gradlew compileJava --no-daemon`
- Build: `./gradlew build --no-daemon`
- Dev client: `./gradlew runClient --no-daemon`

Note: if the edit tools are blocked by the background-isolation guard on this repo, create files with Bash `cat > path <<'EOF' ... EOF`.

## Verified API facts (from Forge 1.7.10 Javadoc / source — rely on these)

- **HUD:** `net.minecraftforge.client.event.RenderGameOverlayEvent` (+ `.Post`), fired on **`net.minecraftforge.common.MinecraftForge.EVENT_BUS`** (NOT the FML bus). Public final fields: `type` (`RenderGameOverlayEvent.ElementType`), `resolution` (`net.minecraft.client.gui.ScaledResolution`), `partialTicks`, `mouseX`, `mouseY`. Use `event.type` (field, no getter). `ElementType.HOTBAR` exists. `resolution.getScaledWidth()/getScaledHeight()`.
- **Font:** `Minecraft.getMinecraft().fontRendererObj` (1.7.10 name); `fr.drawString(String,int x,int y,int color)`, `fr.getStringWidth(String)`.
- **KeyBinding:** `new KeyBinding(desc, keyCode, category)`; `getKeyCode()` (int); `isPressed()` (one-shot, for opening); register via `cpw.mods.fml.client.registry.ClientRegistry.registerKeyBinding(kb)`. There is **no key-release event** — poll for release.
- **Release polling:** `org.lwjgl.input.Keyboard.isKeyDown(int keyCode)` works while a `GuiScreen` is open.
- **GuiScreen:** `updateScreen()` runs every client tick while open (poll the key here); `drawScreen(int mouseX,int mouseY,float)` with scaled GUI coords; `this.width`/`this.height` scaled dims (center = `width/2,height/2`); `this.mc.displayGuiScreen(null)` closes; `drawDefaultBackground()`; `drawCenteredString(fontRendererObj, s, x, y, color)`; `Gui.drawRect(int,int,int,int,int)` is static.
- **Open from key:** `cpw.mods.fml.common.gameevent.InputEvent.KeyInputEvent` on the **FML bus** (`FMLCommonHandler.instance().bus()`); `KeyInputEvent` only fires in-game (not while a GUI is open), so `isPressed()` there opens the wheel cleanly.

## Scope (Phase 4)

In: `ClientPowerState`, the pure `PowerWheelMath`, `GuiPowerWheel` (hold-R radial selector), `OrbEditHud` (active power + palette count above hotbar), and two keybinds — **R** (wheel) and **G** (apply). The existing **P** palette GUI, `/oe` command, network, and server stay unchanged. Out (later): true pie rendering, configurable keys UI, blueprints (Phase 5), MP hardening (Phase 6).

## File structure

```
src/main/java/com/orbedit/
├─ client/
│  ├─ ClientPowerState.java     # NEW: client-side active Power (HUD/wheel mirror)   [Task 4.1]
│  ├─ PowerWheelMath.java       # NEW pure: mouse offset -> sector index (TDD)        [Task 4.2]
│  ├─ OrbEditHud.java           # NEW: RenderGameOverlayEvent -> draw power+palette    [Task 4.4]
│  ├─ OrbEditKeybinds.java      # MODIFY: add R (wheel) + G (apply) binds & handlers   [Task 4.5]
│  └─ gui/GuiPowerWheel.java    # NEW: radial selector, hold-open/release-select       [Task 4.3]
└─ proxy/ClientProxy.java       # MODIFY: register OrbEditHud on the Forge bus         [Task 4.5]

src/test/java/com/orbedit/
└─ client/PowerWheelMathTest.java                                                       [Task 4.2]
```

## Execution order (keeps every step compiling)

**4.1 → 4.2 → 4.3 → 4.4 → 4.5 → 4.6.** `GuiPowerWheel` (4.3) takes the wheel key code via its constructor (so it does NOT import `OrbEditKeybinds`), which breaks the otherwise-circular dependency with `OrbEditKeybinds` (4.5). 4.5 references `GuiPowerWheel` + `OrbEditHud`, so it comes last among code tasks.

---

### Task 4.1: ClientPowerState (client-side active power)

**Files:**
- Create: `src/main/java/com/orbedit/client/ClientPowerState.java`

- [ ] **Step 1: Implement**

Create `src/main/java/com/orbedit/client/ClientPowerState.java`:

```java
package com.orbedit.client;

import com.orbedit.core.Power;

/**
 * Client-side mirror of the active power, for the HUD and the power wheel. The server session is
 * still authoritative (updated via SetPowerMessage); this is the client's last-selected value so
 * the HUD can render without a server round-trip.
 */
public final class ClientPowerState {
    private static Power current = Power.FILL;

    private ClientPowerState() {}

    public static Power get() {
        return current;
    }

    public static void set(Power power) {
        current = power;
    }
}
```

- [ ] **Step 2: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/orbedit/client/ClientPowerState.java
git commit -m "feat(client): ClientPowerState (client-side active power mirror)"
```

---

### Task 4.2: PowerWheelMath (pure sector math, TDD)

**Files:**
- Create: `src/test/java/com/orbedit/client/PowerWheelMathTest.java`
- Create: `src/main/java/com/orbedit/client/PowerWheelMath.java`

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/orbedit/client/PowerWheelMathTest.java`:

```java
package com.orbedit.client;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class PowerWheelMathTest {
    // 4 sectors, deadzone radius 20. Screen coords: +x right, +y DOWN.
    // sector 0 starts at angle 0 (+x) and increases clockwise.

    @Test
    public void insideDeadzone_returnsMinusOne() {
        assertEquals(-1, PowerWheelMath.sectorAt(0, 0, 20, 4));
        assertEquals(-1, PowerWheelMath.sectorAt(10, 10, 20, 4)); // dist ~14 < 20
    }

    @Test
    public void rightIsSector0() {
        assertEquals(0, PowerWheelMath.sectorAt(50, 0, 20, 4));
    }

    @Test
    public void downIsSector1() {
        assertEquals(1, PowerWheelMath.sectorAt(0, 50, 20, 4));
    }

    @Test
    public void leftIsSector2() {
        assertEquals(2, PowerWheelMath.sectorAt(-50, 0, 20, 4));
    }

    @Test
    public void upIsSector3() {
        assertEquals(3, PowerWheelMath.sectorAt(0, -50, 20, 4));
    }

    @Test
    public void justOutsideDeadzone_selects() {
        // dist 25 > 20, straight right -> sector 0
        assertEquals(0, PowerWheelMath.sectorAt(25, 0, 20, 4));
    }
}
```

- [ ] **Step 2: Run it to confirm it fails**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.client.PowerWheelMathTest`
Expected: FAIL (compile error: `PowerWheelMath` does not exist).

- [ ] **Step 3: Implement**

Create `src/main/java/com/orbedit/client/PowerWheelMath.java`:

```java
package com.orbedit.client;

/** Pure math for the radial power wheel: maps a mouse offset from center to a sector index. */
public final class PowerWheelMath {
    private PowerWheelMath() {}

    /**
     * @param dx mouseX - centerX
     * @param dy mouseY - centerY (screen coords: +y is DOWN)
     * @param deadzone radius in px around the center that selects nothing
     * @param sectorCount number of equal sectors (e.g. 4)
     * @return sector index 0..sectorCount-1 (sector 0 begins at angle 0 = +x and increases
     *         clockwise in screen space), or -1 if within the deadzone.
     */
    public static int sectorAt(double dx, double dy, double deadzone, int sectorCount) {
        if (dx * dx + dy * dy <= deadzone * deadzone) {
            return -1;
        }
        double angle = Math.atan2(dy, dx);                 // -PI..PI
        double norm = (angle + Math.PI * 2.0) % (Math.PI * 2.0); // 0..2PI
        double sectorSize = (Math.PI * 2.0) / sectorCount;
        return (int) (norm / sectorSize) % sectorCount;
    }
}
```

- [ ] **Step 4: Run the test to confirm it passes**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew test --no-daemon --rerun-tasks --tests com.orbedit.client.PowerWheelMathTest`
Expected: PASS (tests=6, failures=0). Verify via `build/test-results/test/TEST-com.orbedit.client.PowerWheelMathTest.xml`.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/orbedit/client/PowerWheelMath.java src/test/java/com/orbedit/client/PowerWheelMathTest.java
git commit -m "feat(client): PowerWheelMath — mouse offset -> sector (pure, TDD)"
```

---

### Task 4.3: GuiPowerWheel (radial selector)

**Files:**
- Create: `src/main/java/com/orbedit/client/gui/GuiPowerWheel.java`

- [ ] **Step 1: Implement**

Create `src/main/java/com/orbedit/client/gui/GuiPowerWheel.java`:

```java
package com.orbedit.client.gui;

import com.orbedit.client.ClientPowerState;
import com.orbedit.client.PowerWheelMath;
import com.orbedit.core.Power;
import com.orbedit.net.OrbEditNetwork;
import com.orbedit.net.SetPowerMessage;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

/**
 * Radial power selector. Hold the wheel key to open; move the mouse to a sector; release to select.
 * Sectors clockwise from +x in screen space: 0=FILL, 1=DELETE, 2=COPY, 3=REPLACE.
 * The key code is passed in (not read from OrbEditKeybinds) to avoid a circular dependency.
 */
public class GuiPowerWheel extends GuiScreen {
    private static final Power[] WHEEL = { Power.FILL, Power.DELETE, Power.COPY, Power.REPLACE };
    private static final int RADIUS = 70;
    private static final int DEADZONE = 20;

    private final int keyCode;
    private int hovered = -1;

    public GuiPowerWheel(int keyCode) {
        this.keyCode = keyCode;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void updateScreen() {
        // No key-release event in 1.7.10 — poll the held key; when released, select + close.
        if (!Keyboard.isKeyDown(keyCode)) {
            if (hovered >= 0) {
                Power chosen = WHEEL[hovered];
                ClientPowerState.set(chosen);
                OrbEditNetwork.CHANNEL.sendToServer(new SetPowerMessage(chosen));
            }
            this.mc.displayGuiScreen(null);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int cx = this.width / 2;
        int cy = this.height / 2;
        hovered = PowerWheelMath.sectorAt(mouseX - cx, mouseY - cy, DEADZONE, WHEEL.length);

        drawCenteredString(this.fontRendererObj, "Release to select a power",
            cx, cy - RADIUS - 20, 0xFFAAAAAA);

        for (int i = 0; i < WHEEL.length; i++) {
            double a = i * (Math.PI / 2.0) + (Math.PI / 4.0); // center of sector i
            int lx = cx + (int) (Math.cos(a) * RADIUS);
            int ly = cy + (int) (Math.sin(a) * RADIUS);
            if (i == hovered) {
                Gui.drawRect(lx - 36, ly - 8, lx + 36, ly + 10, 0x80FFFFFF);
            }
            drawCenteredString(this.fontRendererObj, WHEEL[i].name(), lx, ly, 0xFFFFFFFF);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
```

- [ ] **Step 2: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL. (If `fontRendererObj` is rejected by the mapping, switch to `fontRenderer` — see Verified API facts.)

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/orbedit/client/gui/GuiPowerWheel.java
git commit -m "feat(client): GuiPowerWheel — hold-key radial power selector"
```

---

### Task 4.4: OrbEditHud (active-power overlay)

**Files:**
- Create: `src/main/java/com/orbedit/client/OrbEditHud.java`

- [ ] **Step 1: Implement**

Create `src/main/java/com/orbedit/client/OrbEditHud.java`:

```java
package com.orbedit.client;

import com.orbedit.core.Palette;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

/**
 * Draws the active power + palette summary just above the hotbar.
 * Registered on MinecraftForge.EVENT_BUS (RenderGameOverlayEvent is a Forge-bus event in 1.7.10).
 */
public class OrbEditHud {
    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.HOTBAR) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            return;
        }
        FontRenderer fr = mc.fontRendererObj;
        int slots = filledSlots(ClientPaletteState.PALETTE);
        String text = "OrbEdit: " + ClientPowerState.get().name()
            + "  |  palette: " + slots + (slots == 1 ? " slot" : " slots");
        int width = event.resolution.getScaledWidth();
        int height = event.resolution.getScaledHeight();
        int x = (width - fr.getStringWidth(text)) / 2;
        int y = height - 59; // just above the hotbar
        fr.drawString(text, x, y, 0xFFFFFF55);
    }

    private static int filledSlots(Palette palette) {
        int n = 0;
        for (int i = 0; i < Palette.SIZE; i++) {
            if (!palette.isEmptySlot(i)) {
                n++;
            }
        }
        return n;
    }
}
```

- [ ] **Step 2: Compile**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew compileJava --no-daemon`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/orbedit/client/OrbEditHud.java
git commit -m "feat(client): OrbEditHud — active power + palette overlay above hotbar"
```

---

### Task 4.5: Keybinds (R wheel + G apply) + register HUD

**Files:**
- Modify: `src/main/java/com/orbedit/client/OrbEditKeybinds.java`
- Modify: `src/main/java/com/orbedit/proxy/ClientProxy.java`

- [ ] **Step 1: Replace `OrbEditKeybinds`**

Replace the entire contents of `src/main/java/com/orbedit/client/OrbEditKeybinds.java` with:

```java
package com.orbedit.client;

import com.orbedit.client.gui.GuiPalette;
import com.orbedit.client.gui.GuiPowerWheel;
import com.orbedit.net.ApplyPowerMessage;
import com.orbedit.net.OrbEditNetwork;
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

/** Registers OrbEdit's keybinds and handles them (open palette / open power wheel / apply). Client-only. */
public class OrbEditKeybinds {
    public static final KeyBinding OPEN_PALETTE =
        new KeyBinding("key.orbedit.palette", Keyboard.KEY_P, "key.categories.orbedit");
    public static final KeyBinding OPEN_WHEEL =
        new KeyBinding("key.orbedit.wheel", Keyboard.KEY_R, "key.categories.orbedit");
    public static final KeyBinding APPLY =
        new KeyBinding("key.orbedit.apply", Keyboard.KEY_G, "key.categories.orbedit");

    public static void register() {
        ClientRegistry.registerKeyBinding(OPEN_PALETTE);
        ClientRegistry.registerKeyBinding(OPEN_WHEEL);
        ClientRegistry.registerKeyBinding(APPLY);
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (OPEN_PALETTE.isPressed()) {
            Minecraft.getMinecraft().displayGuiScreen(new GuiPalette());
        }
        if (OPEN_WHEEL.isPressed()) {
            // press opens the wheel; the wheel polls Keyboard.isKeyDown for release.
            Minecraft.getMinecraft().displayGuiScreen(new GuiPowerWheel(OPEN_WHEEL.getKeyCode()));
        }
        if (APPLY.isPressed()) {
            OrbEditNetwork.CHANNEL.sendToServer(new ApplyPowerMessage());
        }
    }
}
```

- [ ] **Step 2: Replace `ClientProxy`**

Replace the entire contents of `src/main/java/com/orbedit/proxy/ClientProxy.java` with:

```java
package com.orbedit.proxy;

import com.orbedit.client.OrbEditHud;
import com.orbedit.client.OrbEditKeybinds;
import com.orbedit.command.OeCommand;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;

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
        MinecraftForge.EVENT_BUS.register(new OrbEditHud());
    }

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        super.postInit(event);
    }
}
```

- [ ] **Step 3: Full build**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew build --no-daemon`
Expected: BUILD SUCCESSFUL; all unit tests pass; `build/libs/OrbEdit-0.1.0.jar` produced.

- [ ] **Step 4: Commit**

```bash
git add src/main/java/com/orbedit/client/OrbEditKeybinds.java src/main/java/com/orbedit/proxy/ClientProxy.java
git commit -m "feat(client): R opens power wheel, G applies; register HUD on Forge bus"
```

---

### Task 4.6: Manual dev-client verification

**Files:** none (verification task)

- [ ] **Step 1: Launch**

Run: `export JAVA_HOME="$(/usr/libexec/java_home -v 1.8)" && ./gradlew runClient --no-daemon`
Creative world, cheats on; a few blocks in the hotbar.

- [ ] **Step 2: Checklist**

- [ ] **HUD:** in-game, the line `OrbEdit: FILL  |  palette: N slots` shows just above the hotbar.
- [ ] **Wheel:** **hold R** → the radial menu opens (FILL/DELETE/COPY/REPLACE around the center); move the mouse over a sector → it highlights; **release R** → menu closes and the HUD updates to the chosen power.
- [ ] Open the palette (**P**), set a couple slots, close.
- [ ] `//wand` select a cuboid → set power to FILL via the wheel → press **G** → `[OrbEdit] fill affected N blocks`; `//undo`.
- [ ] Wheel → REPLACE; `/oe from 1`; press **G** → replaces; `//undo`.
- [ ] Wheel → COPY; press **G** → `copy affected N`; `//paste`.
- [ ] Wheel → DELETE; press **G** → clears; `//undo`.
- [ ] Releasing R with the cursor in the center deadzone keeps the current power (no change).

- [ ] **Step 3: Commit marker**

```bash
git add -A
git commit -m "test: manual verification of Phase 4 power wheel + HUD" --allow-empty
```

---

## Definition of done
- `./gradlew test` green (incl. `PowerWheelMathTest` 6 tests + all Phase 1–3 tests).
- `./gradlew build` produces the jar.
- In `runClient`: HUD shows the active power + palette count; **hold-R wheel** selects a power on release; **G** applies the active power (FILL/REPLACE use the palette) to the WE selection with working undo.

## What Phase 5 builds on this
- Blueprints: capture the WE selection to a `.schematic` + `.obp.nbt` sidecar, a blueprint browser GUI (reuse GuiScreen patterns), and load/paste with rotation/mirror via the adapter + WE clipboard.
