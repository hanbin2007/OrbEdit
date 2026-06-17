package com.orbedit.we;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.MaxChangedBlocksException;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.WorldEditException;
import com.sk89q.worldedit.blocks.BaseBlock;
import com.sk89q.worldedit.entity.Player;
import com.sk89q.worldedit.extent.clipboard.BlockArrayClipboard;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardWriter;
import com.sk89q.worldedit.function.operation.Operation;
import com.sk89q.worldedit.math.transform.AffineTransform;
import com.sk89q.worldedit.forge.ForgeWorldEdit;
import com.sk89q.worldedit.function.operation.ForwardExtentCopy;
import com.sk89q.worldedit.function.operation.Operations;
import com.sk89q.worldedit.patterns.Pattern;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.session.ClipboardHolder;
import net.minecraft.entity.player.EntityPlayerMP;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Set;

/**
 * Single seam between OrbEdit and WorldEdit. All world mutation goes through here so the rest of
 * OrbEdit never imports sk89q types. Methods must be called on the server thread.
 *
 * API verified against WorldEdit 6.3.1 (FalsePattern fork): setBlocks/replaceBlocks throw checked
 * MaxChangedBlocksException; getSelection throws checked IncompleteRegionException; Operations
 * .completeLegacy throws checked MaxChangedBlocksException; ClipboardHolder takes (Clipboard, WorldData).
 * setBlocks/replaceBlocks take the LEGACY com.sk89q.worldedit.patterns.Pattern.
 */
public class WorldEditAdapter {

    private final Player wePlayer;
    private final LocalSession session;

    public WorldEditAdapter(EntityPlayerMP mcPlayer) {
        this.wePlayer = ForgeWorldEdit.inst.wrap(mcPlayer);
        this.session = WorldEdit.getInstance().getSessionManager().get(wePlayer);
    }

    /** @return the player's current WorldEdit selection region. */
    public Region requireSelection() throws WorldEditUnavailableException {
        try {
            return session.getSelection(wePlayer.getWorld());
        } catch (IncompleteRegionException e) {
            throw new WorldEditUnavailableException(
                "Make a WorldEdit selection first (//wand, then left/right click two corners).");
        }
    }

    /** Fills the current selection with the given block id + metadata. Returns blocks changed. */
    public int fill(int blockId, int metadata) throws WorldEditUnavailableException {
        Region region = requireSelection();
        EditSession edit = newEditSession();
        try {
            return edit.setBlocks(region, new BaseBlock(blockId, metadata));
        } catch (MaxChangedBlocksException e) {
            throw new WorldEditUnavailableException("Edit too large: exceeded the block-change limit.");
        } finally {
            finish(edit);
        }
    }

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

    /** Sets the current selection to air. Returns blocks changed. */
    public int delete() throws WorldEditUnavailableException {
        return fill(0, 0); // block id 0 = air
    }

    /**
     * Replaces all occurrences of fromBlockId (any metadata) within the selection with
     * toBlockId + toMetadata. Returns blocks changed.
     */
    public int replace(int fromBlockId, int toBlockId, int toMetadata) throws WorldEditUnavailableException {
        Region region = requireSelection();
        EditSession edit = newEditSession();
        try {
            // WorldEdit 6.3.1 has two Pattern types; replaceBlocks(Region, Mask, Pattern) wants the
            // legacy com.sk89q.worldedit.patterns.Pattern, not function.pattern.Pattern. Use the
            // simpler Set<BaseBlock> overload. -1 metadata = match any data value of fromBlockId.
            Set<BaseBlock> from = Collections.singleton(new BaseBlock(fromBlockId, -1));
            return edit.replaceBlocks(region, from, new BaseBlock(toBlockId, toMetadata));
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

    /** Copies the current selection into the player's WorldEdit clipboard. Returns blocks copied. */
    public int copy() throws WorldEditUnavailableException {
        Region region = requireSelection();
        EditSession edit = newEditSession();
        try {
            BlockArrayClipboard clipboard = new BlockArrayClipboard(region);
            clipboard.setOrigin(region.getMinimumPoint());
            ForwardExtentCopy copyOp =
                new ForwardExtentCopy(edit, region, clipboard, region.getMinimumPoint());
            Operations.completeLegacy(copyOp);
            session.setClipboard(new ClipboardHolder(clipboard, wePlayer.getWorld().getWorldData()));
        } catch (WorldEditException e) {
            throw new WorldEditUnavailableException("Copy failed: " + e.getMessage());
        } finally {
            // copy reads the world into a clipboard; it does not mutate the world, so unlike
            // fill/replace/delete it intentionally does NOT call finish()/session.remember()
            // (clipboard copies are not undo-tracked, matching vanilla WorldEdit).
            edit.flushQueue();
        }
        return region.getArea();
    }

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

    private EditSession newEditSession() {
        return session.createEditSession(wePlayer);
    }

    /** Records the edit for WorldEdit undo and flushes pending block changes. */
    private void finish(EditSession editSession) {
        editSession.flushQueue();
        session.remember(editSession);
    }
}
