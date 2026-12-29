package com.nova.config;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import org.springframework.cache.Cache;
import org.springframework.cache.support.SimpleValueWrapper;

/** A per-process cache with bounded entries and expiration after each write. */
final class BoundedLocalCache implements Cache {
    private record Entry(Object value, long written) {}
    private final String name;
    private final int maximum;
    private final long ttl;
    private final Map<Object, Entry> entries = new LinkedHashMap<>(16, 0.75f, true);

    BoundedLocalCache(String name, int maximum, Duration ttl) {
        this.name = name;
        this.maximum = maximum;
        this.ttl = ttl.toNanos();
    }

    @Override public String getName() { return name; }
    @Override public Object getNativeCache() { return this; }

    @Override public synchronized ValueWrapper get(Object key) {
        Entry entry = entries.get(key);
        if (entry == null) return null;
        if (System.nanoTime() - entry.written() >= ttl) {
            entries.remove(key);
            return null;
        }
        return new SimpleValueWrapper(entry.value());
    }

    @Override public <T> T get(Object key, Class<T> type) {
        ValueWrapper wrapper = get(key);
        Object value = wrapper == null ? null : wrapper.get();
        if (value != null && type != null && !type.isInstance(value)) {
            throw new IllegalStateException("Cached value has an unexpected type");
        }
        @SuppressWarnings("unchecked") T result = (T) value;
        return result;
    }

    @Override public synchronized <T> T get(Object key, Callable<T> loader) {
        ValueWrapper wrapper = get(key);
        if (wrapper != null) {
            @SuppressWarnings("unchecked") T value = (T) wrapper.get();
            return value;
        }
        try {
            T value = loader.call();
            put(key, value);
            return value;
        } catch (Exception error) {
            throw new ValueRetrievalException(key, loader, error);
        }
    }

    @Override public synchronized void put(Object key, Object value) {
        if (value == null) return;
        entries.put(key, new Entry(value, System.nanoTime()));
        while (entries.size() > maximum) entries.remove(entries.keySet().iterator().next());
    }

    @Override public synchronized ValueWrapper putIfAbsent(Object key, Object value) {
        ValueWrapper existing = get(key);
        if (existing == null) put(key, value);
        return existing;
    }

    @Override public synchronized void evict(Object key) { entries.remove(key); }
    @Override public synchronized void clear() { entries.clear(); }
}
