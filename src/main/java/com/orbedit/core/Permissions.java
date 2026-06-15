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
