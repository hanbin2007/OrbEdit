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
