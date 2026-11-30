package com.jayanagar.traffic.sim;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Thread-safe event log shared by all simulation threads. */
public class EventLog {
    private static final int MAX_LINES = 400;

    private final SimClock clock;
    private final Deque<String> lines = new ArrayDeque<>();
    private final List<Consumer<String>> listeners = new CopyOnWriteArrayList<>();

    public EventLog(SimClock clock) {
        this.clock = clock;
    }

    public void info(String message) {
        add("", message);
    }

    public void warn(String message) {
        add("! ", message);
    }

    private void add(String prefix, String message) {
        String line = String.format("[%s] %s%s", SimClock.format(clock.now()), prefix, message);
        synchronized (this) {
            lines.addLast(line);
            while (lines.size() > MAX_LINES) {
                lines.removeFirst();
            }
        }
        for (Consumer<String> listener : listeners) {
            listener.accept(line);
        }
    }

    public synchronized List<String> recent(int count) {
        List<String> all = new ArrayList<>(lines);
        return all.subList(Math.max(0, all.size() - count), all.size());
    }

    public void addListener(Consumer<String> listener) {
        listeners.add(listener);
    }

    public void removeListener(Consumer<String> listener) {
        listeners.remove(listener);
    }
}
