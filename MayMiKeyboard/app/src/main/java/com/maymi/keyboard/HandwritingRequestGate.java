package com.maymi.keyboard;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tracks the newest handwriting recognition request.
 * Any edit, mode switch, or accepted candidate invalidates older callbacks.
 */
final class HandwritingRequestGate {
    private final AtomicInteger generation = new AtomicInteger();

    int begin() {
        return generation.incrementAndGet();
    }

    void invalidate() {
        generation.incrementAndGet();
    }

    boolean isCurrent(int requestId) {
        return requestId == generation.get();
    }
}
