package com.vaultnote.cache;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

class LRUCacheTest {

    @Test
    void evictsLeastRecentlyUsed() {
        LRUCache<Integer, String> cache = new LRUCache<>(2);

        cache.put(1, "a");
        cache.put(2, "b");
        cache.get(1);          // 1 is now "recently used", 2 is now the oldest
        cache.put(3, "c");     // should evict 2, not 1

        assertEquals("a", cache.get(1));
        assertNull(cache.get(2));
        assertEquals("c", cache.get(3));
    }

    @Test
    void invalidateRemovesEntry() {
        LRUCache<Integer, String> cache = new LRUCache<>(2);
        cache.put(1, "a");
        cache.invalidate(1);
        assertNull(cache.get(1));
        assertEquals(0, cache.size());
    }

    @Test
    void handlesConcurrentAccessWithoutCorruption() throws InterruptedException {
        LRUCache<Integer, Integer> cache = new LRUCache<>(50);
        int threadCount = 20;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int t = 0; t < threadCount; t++) {
            final int id = t;
            pool.submit(() -> {
                try {
                    for (int i = 0; i < 1000; i++) {
                        cache.put(id * 1000 + i, i);
                        cache.get(id * 1000 + i);
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        pool.shutdown();

        // If the linked list got corrupted, size() would likely throw
        // or return something impossible. This just proves it survives.
        assertTrue(cache.size() <= 50);
    }
}