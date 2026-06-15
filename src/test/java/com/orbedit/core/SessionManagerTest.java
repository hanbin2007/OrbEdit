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
