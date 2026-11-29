package com.teslicek.txoptimizations;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class UniformIds {

    private static final int LIMIT = 4096;

    private static final ConcurrentHashMap<String, Integer> IDS  = new ConcurrentHashMap<>();
    private static final AtomicInteger                      NEXT = new AtomicInteger();

    private UniformIds() {
    }

    public static int id(String name) {
        if (name == null)
            throw new IllegalArgumentException("A uniform name is null");

        Integer id = IDS.get(name);

        if (id != null)
            return id;

        return IDS.computeIfAbsent(name, UniformIds::register);
    }

    public static int count() {
        return NEXT.get();
    }

    private static Integer register(String name) {
        int id = NEXT.getAndIncrement();

        if (id >= LIMIT)
            throw new IllegalStateException("More than " + LIMIT + " uniform names were registered, the last one " + name);

        return id;
    }
}
