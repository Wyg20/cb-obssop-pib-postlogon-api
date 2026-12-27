package com.hsbc.hbap.obssop.pib.postlogon.api.config.tlr;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.springframework.stereotype.Component;

/** Bounded TTL-aware local ring buffer for TLR event lines. */
@Component
public class TlrLogBuffer {

    private record Entry(Instant createdAt, String line) {
    }

    private final Deque<Entry> entries = new ArrayDeque<>();
    private final int capacity;
    private final long ttlSeconds;

    public TlrLogBuffer(TlrProperties properties) {
        this.capacity = properties.getBufferCapacity();
        this.ttlSeconds = properties.getTtlSeconds();
    }

    public synchronized void add(String line) {
        purgeExpired();
        while (entries.size() >= capacity) {
            entries.pollFirst();
        }
        entries.addLast(new Entry(Instant.now(), line));
    }

    public synchronized List<String> snapshot() {
        purgeExpired();
        List<String> result = new ArrayList<>(entries.size());
        entries.forEach(entry -> result.add(entry.line()));
        return result;
    }

    public synchronized int size() {
        purgeExpired();
        return entries.size();
    }

    private void purgeExpired() {
        Instant cutoff = Instant.now().minusSeconds(ttlSeconds);
        while (!entries.isEmpty() && entries.peekFirst().createdAt().isBefore(cutoff)) {
            entries.pollFirst();
        }
    }
}
