package com.orbedit.core;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * One PlayerSession per player UUID. Server-side. Mutated on the main server thread; the
 * concurrent map is defensive insurance against any stray off-thread read.
 */
public class SessionManager {
    /** Live instance used by message handlers and event hooks. Tests construct their own. */
    public static final SessionManager INSTANCE = new SessionManager();

    private final Map<UUID, PlayerSession> sessions = new ConcurrentHashMap<UUID, PlayerSession>();

    /** Returns the player's session, creating it on first access (atomic get-or-create). */
    public PlayerSession get(UUID playerId) {
        return sessions.computeIfAbsent(playerId, new Function<UUID, PlayerSession>() {
            @Override
            public PlayerSession apply(UUID id) {
                return new PlayerSession();
            }
        });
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
