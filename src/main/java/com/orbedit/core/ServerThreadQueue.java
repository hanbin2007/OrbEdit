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
