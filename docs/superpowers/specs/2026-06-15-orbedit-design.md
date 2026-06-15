# OrbEdit — Design Spec

**Date:** 2026-06-15
**Status:** Approved (brainstorming) — ready for implementation planning
**Working name:** OrbEdit (rename freely)

## 1. Summary

OrbEdit is a Minecraft **Forge 1.7.10** mod that makes editing worlds convenient by combining:

- **All of WorldEdit's functionality**, obtained by building on the existing
  *WorldEdit Enhanced* (1.7.10) fork rather than reimplementing it, and
- An **intuitive GUI for ORBIS-style structure features** — a power wheel, a
  palette grid, and a blueprint save/load/paste workflow — layered on top of
  WorldEdit's engine.

The central design bet: our ORBIS "powers" are **thin GUI front-ends over
WorldEdit's existing engine**. WorldEdit already provides selection, region
operations, clipboard, schematics, and undo/redo. We reuse all of it, so v1 is
mostly **GUI + glue**, not block-editing reimplementation.

## 2. Goals / Non-goals

### Goals (v1)
- Ship a Forge 1.7.10 mod that depends on WorldEdit Enhanced and adds:
  - **Power wheel + powers** (Fill / Delete / Replace / Copy) with a HUD
    active-power indicator.
  - **Palette grid** (4×4 weighted block set) feeding Fill/Replace.
  - **Blueprint save / load / paste** (capture a selection, browse saved
    blueprints, paste with rotation/mirror).
- Server-authoritative architecture that is multiplayer-safe, but **single-player
  is the priority surface for v1**.
- Every power inherits WorldEdit's **undo/redo** for free.

### Non-goals (deferred to later phases)
- **Layered procedural blueprints** (per-layer palettes/conditions that vary per
  placement) — the most complex ORBIS idea; explicitly deferred.
- **Per-player design pocket dimension** (ORBIS Designer Gamemode sandbox).
- **GUI for *every* WorldEdit operation** — WorldEdit stays command/tool-driven;
  only a small quick-action panel is in scope.
- Reimplementing WorldEdit features from scratch.
- Full automated integration testing of in-client behavior (Minecraft makes this
  impractical; see Testing).

## 3. Background / research findings

- **ORBIS Library** is a Gilded Games (Aether II team) tool/library, **1.12.2
  only, half-finished, abandoned since 2018**. There is no spec or code to port.
  We recreate its *concepts*: layered procedural blueprints, palette grids, the
  power wheel UX, and a design pocket dimension. Only the first three concepts'
  basics are in v1 scope (and "layered/procedural" is deferred).
- **WorldEdit for 1.7.10**: realistic feature ceiling is the **6.1.1** feature
  set (modern 7.x-only commands never existed for 1.7.10). Maintained "enhanced"
  forks exist: **FalsePattern's WorldEdit Enhanced** (clean, requires
  FalsePatternLib), the **GTNH** fork, and **KAWE** (async FAWE backport). All
  are **GPL-3.0**.
- **1.7.10 tech constraints**: Java 8; anatawa12's ForgeGradle fork; numeric
  block ID + 4-bit metadata (no blockstates); MCEdit `.schematic` NBT format
  (`Blocks[]`, `Data[]`, `W/H/L`, **YZX** index order, separate `TileEntities`
  / `Entities`) for interop; `GuiScreen` / `GuiContainer` for UI;
  `SimpleNetworkWrapper` for networking. **Gotcha:** network handlers run off the
  main thread — schedule world edits back onto the main server thread.

## 4. Key decisions

| Decision | Choice | Rationale |
|---|---|---|
| Get WorldEdit functionality | **Build on FalsePattern's WorldEdit Enhanced** | Fastest path to "all of WorldEdit"; actively maintained. |
| Integration method | **Hard runtime dependency** against WorldEdit's Java API (not a fork) | Deep integration without fork maintenance; updates flow in. |
| License | **GPL-3.0** | Required by linking against GPL WorldEdit code. |
| GUI scope | **Rich GUI for structures; WorldEdit stays commands + wand/brush tools** (+ small quick-action panel) | Focus UI effort where it adds the most value. |
| Deployment | **Both; single-player first** — server-authoritative, per-player state, SP prioritized for v1 | Clean architecture without over-investing in server hardening early. |
| ORBIS v1 features | **Power wheel + powers, palette grid, blueprint save/load/paste** | High value, achievable as glue over WorldEdit. |
| Blueprint storage | **Standard `.schematic` + `.obp.nbt` sidecar** | Cross-tool interop preserved; our metadata kept separate. |

## 5. Architecture

### Powers as front-ends over WorldEdit

| Power / feature | WorldEdit call |
|---|---|
| **Fill** | `EditSession.setBlocks(region, pattern)` |
| **Replace** | `EditSession.replaceBlocks(region, mask, pattern)` |
| **Delete** | `setBlocks(region, air)` |
| **Copy** | WorldEdit clipboard copy |
| **Blueprint save** | WorldEdit `.schematic` writer + `.obp.nbt` sidecar |
| **Blueprint paste** | WorldEdit clipboard paste (rotation/mirror) |
| **Palette (4×4 grid)** | mapped to a WorldEdit weighted `RandomPattern` |

Powers operate on the **player's current WorldEdit selection**, so the existing
wand/`//pos` workflow feeds straight into our GUI, and every op is covered by
WE's history.

### Module layout

```
orbedit/
├─ core/        session state, per-player power/palette/selection (server-authoritative)
├─ we/          thin adapter over WorldEdit API (the table above lives here)
├─ structure/   blueprint model, .schematic + sidecar I/O, blueprint registry
├─ net/         SimpleNetworkWrapper messages (client GUI → server intents)
├─ client/
│   ├─ gui/     power wheel, palette grid, blueprint browser (GuiScreen)
│   ├─ hud/     active-power indicator over hotbar
│   └─ input/   keybinds (hold-to-open wheel)
└─ command/     small command surface + quick-action panel
```

### Server authority

The client GUI **only sends intents** (e.g. "Fill with current palette"). The
server validates permissions, then runs the WorldEdit op **on the main server
thread**. The GUI never edits the world directly.

## 6. Data model & file format

### Blueprint = structure + sidecar

```
blueprints/
├─ castle_tower.schematic    # standard MCEdit NBT: Blocks[], Data[], TileEntities, Entities, W/H/L (YZX)
└─ castle_tower.obp.nbt      # OrbEdit sidecar (our metadata)
```

Reusing `.schematic` for block data preserves interop with MCEdit / Schematica /
WorldEdit; our extras live in the sidecar so we never corrupt the standard file.

### Sidecar `.obp.nbt` (v1 keys)
- `name`, `author`, `createdAt` (timestamp injected by caller, not generated mid-edit)
- `size` (w/h/l), `anchor`/paste offset
- `thumbnailHint` (a few representative block IDs for the browser icon — no render)
- `tags[]` (free-text, browser filtering)
- `formatVersion` (forward-compat; deferred `layers[]` / `conditions[]` slot in later)

### Palette model
```
Palette { slots[16]: { block, metadata, weight } }   // weight default 1
```
- Maps directly to WorldEdit's weighted `RandomPattern` for Fill/Replace.
- Part of per-player session state; a palette can be **saved/named** for reuse.
- Empty hand + Delete power = palette ignored.

### Blueprint registry
- Scans `blueprints/` (per-world for SP; server-global dir for MP), watches for
  changes, serves the list to the browser GUI.
- Paste loads the `.schematic` into the WorldEdit clipboard, then uses WE paste
  with rotation/mirror controlled from our GUI.

## 7. GUI screens

### (a) Power wheel — hold keybind (default `R`), mouse-to-sector or scroll, release to select
```
            ┌─ FILL ─┐
            │   ▲    │
   COPY ◄───┤   ●    ├───► REPLACE
            │  (you) │
            └─ DELETE┘
   release key = confirm · scroll = cycle · center = current palette swatch
```

### (b) Palette grid — click slot, pick block, right-drag for weight
```
┌──────────────  PALETTE: "stonebrick mix"  ──────────────┐
│  ┌──┐┌──┐┌──┐┌──┐    slot info:                          │
│  │▓▓││░░││▒▒││  │     ▓ Stone Brick                      │
│  └──┘└──┘└──┘└──┘     weight: [ 3 ]  ◄ ►                 │
│  ┌──┐┌──┐┌──┐┌──┐                                        │
│  │  ││  ││  ││  │    [ pick block ]  [ clear slot ]      │
│  └──┘└──┘└──┘└──┘                                        │
│  ┌──┐┌──┐┌──┐┌──┐    [ Save palette ] [ Load… ]         │
│  │  ││  ││  ││  │                                        │
│  └──┘└──┘└──┘└──┘    selection: 24×12×18  (WE region)    │
│  ┌──┐┌──┐┌──┐┌──┐                                        │
│  │  ││  ││  ││  │    [ Apply FILL ]  [ Apply REPLACE ]   │
│  └──┘└──┘└──┘└──┘                                        │
└──────────────────────────────────────────────────────────┘
```

### (c) Blueprint browser
```
┌──────────────────  BLUEPRINTS  ──────────────────┐
│ search: [____________]   tags: [all ▾]           │
│ ┌─────────┬──────────────────────────────────┐  │
│ │ ▦ tower │  castle_tower                     │  │
│ │ ▦ wall  │  24×31×24 · by you · #medieval    │  │
│ │ ▦ house │  rotate: [0°][90°][180°][270°]    │  │
│ │ ▦ ...   │  mirror: [none][X][Z]             │  │
│ │         │  [ Load to clipboard ] [ Paste ]  │  │
│ └─────────┴──────────────────────────────────┘  │
│ [ Save current selection as blueprint… ]         │
└───────────────────────────────────────────────────┘
```

### HUD indicator (visible while a power is active, above hotbar)
```
        ◣ FILL · palette: stonebrick mix ◢
   [ hotbar slots… ]
```

### Networking flow
GUI click → `SimpleNetworkWrapper` intent (e.g. `ApplyPowerMsg{power, paletteId}`)
→ server validates perms → schedules WorldEdit `EditSession` op on the main
server thread → WE handles result + undo.

## 8. Build phases

Each phase is independently testable; architecture is MP-safe throughout, SP is
the priority test surface.

- **Phase 0 — Scaffold.** anatawa12 ForgeGradle fork, Java 8, Forge
  `10.13.4.1614`; declare runtime deps on WorldEdit Enhanced + FalsePatternLib;
  empty mod loads in dev client alongside WE.
- **Phase 1 — WE adapter (no GUI).** `we/` module: read player's WE selection;
  run Fill/Delete/Replace/Copy via `EditSession`; confirm WE undo/redo covers
  them. Drive via a temporary debug command.
- **Phase 2 — Core session + net.** Per-player server-authoritative state
  (active power, current palette, selection ref) + `SimpleNetworkWrapper` intents
  with perm checks and main-thread scheduling.
- **Phase 3 — Palette.** Palette model + 4×4 grid GUI + weighted `RandomPattern`
  mapping; Apply Fill/Replace.
- **Phase 4 — Power wheel + HUD.** Hold-key radial menu, keybind, active-power
  HUD indicator; wire powers to the adapter.
- **Phase 5 — Blueprints.** `.schematic` + `.obp.nbt` I/O, folder registry/scan,
  blueprint browser GUI, load-to-clipboard + paste with rotation/mirror.
- **Phase 6 — Polish + MP hardening.** Op/permission gating, async/throttle
  tuning for large edits, quick-action command panel.

## 9. Testing

- **Unit-testable pure logic (TDD here):** palette→`RandomPattern` mapping,
  `.obp.nbt` serialize/deserialize, blueprint registry scan/filter, schematic
  index math (YZX), session state transitions. Run headless, no Minecraft client.
- **Integration/manual (dev client):** GUI behavior, world ops, undo, paste —
  driven by a **per-phase manual test checklist**. Each phase ends with its
  checklist green in the dev client.
- WorldEdit ops are trusted (tested upstream); we test **our glue and data**.

## 10. Tech constraints & dependencies

- **Java 8**; anatawa12 ForgeGradle fork; **Forge `10.13.4.1614-1.7.10`**.
- Runtime deps: **WorldEdit Enhanced (FalsePattern)** + **FalsePatternLib**.
- Block model: numeric ID + 4-bit metadata; `World.setBlock(x,y,z,Block,meta,flags)`
  (mind the `flags` for batched edits); copy/restore `TileEntity` separately.
- Interop format: MCEdit `.schematic` (NBT, YZX, `AddBlocks` nibble for IDs > 255).
- UI: `GuiScreen` (standalone screens) / `GuiContainer` + `Container` (slot-backed);
  open via `IGuiHandler` + `player.openGui(...)`.
- Net: `SimpleNetworkWrapper`; schedule edits onto the main server thread
  (`IThreadListener` / `addScheduledTask`).

## 11. Risks & open questions

- **WorldEdit Enhanced API stability/visibility.** Some integration points may be
  internal and need reflection or a thin compatibility shim in `we/`. Validate in
  Phase 1.
- **Fork vs. hard-dependency** is settled as hard-dependency, but if required APIs
  prove inaccessible, revisit a minimal fork in `we/` only.
- **GPL-3.0** applies to the whole distributed mod. Confirm acceptable for any
  future distribution plans.
- **Blueprint storage location** for MP (server-global vs per-world) — finalize in
  Phase 5.
- **Default keybind** (`R`) may collide with other mods — make it configurable.

## 12. Deferred / future work
- Layered procedural blueprints (`layers[]` / `conditions[]` in the sidecar).
- Per-player design pocket dimension.
- Full GUI coverage of WorldEdit operations.
- Palette slots that hold **blueprints** (not just blocks), per ORBIS.
- Async/large-edit performance study against KAWE/FAWE techniques.
