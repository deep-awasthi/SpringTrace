package io.springtrace.tests;

import io.springtrace.core.model.LogEvent;
import io.springtrace.core.queue.RingBuffer;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

public class RingBufferTest {

    @Test
    public void testBufferInitialization() {
        RingBuffer rb = new RingBuffer(10);
        // Should align to next power of 2 (16)
        assertEquals(16, rb.getCapacity());
        assertEquals(0, rb.getPendingCount());
        assertEquals(0, rb.getDroppedCount());
    }

    @Test
    public void testSequentialPublishAndPoll() {
        RingBuffer rb = new RingBuffer(4);
        long seq = rb.claimSequence();
        assertTrue(seq >= 0);

        LogEvent event = rb.getEvent(seq);
        assertNotNull(event);
        event.setMethodName("testMethod");

        rb.publish(seq);

        LogEvent polled = rb.poll();
        assertNotNull(polled);
        assertEquals("testMethod", polled.getMethodName());
    }

    @Test
    public void testBufferFullCondition() {
        RingBuffer rb = new RingBuffer(2); // Aligns to 2
        
        long s1 = rb.claimSequence();
        long s2 = rb.claimSequence();
        long s3 = rb.claimSequence(); // Should fail/drop and return -1

        assertTrue(s1 >= 0);
        assertTrue(s2 >= 0);
        assertEquals(-1L, s3);
        assertEquals(1L, rb.getDroppedCount());
    }

    @Test
    public void testConcurrentProducers() throws InterruptedException {
        int capacity = 1024;
        RingBuffer rb = new RingBuffer(capacity);
        int threadCount = 8;
        int iterations = 1000;
        
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(threadCount);
        
        AtomicInteger successWrites = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int j = 0; j < iterations; j++) {
                        long seq = rb.claimSequence();
                        if (seq != -1L) {
                            LogEvent event = rb.getEvent(seq);
                            event.reset();
                            event.setMethodName("method-" + seq);
                            rb.publish(seq);
                            successWrites.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    fail("Exception during concurrent publishing: " + e.getMessage());
                } finally {
                    endLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        endLatch.await(5, TimeUnit.SECONDS);
        executor.shutdown();

        // Read and count elements polled
        int polledCount = 0;
        LogEvent event;
        long startTime = System.currentTimeMillis();
        // Wait up to 3 seconds to drain
        while (polledCount < successWrites.get() && (System.currentTimeMillis() - startTime) < 3000) {
            event = rb.poll();
            if (event != null) {
                polledCount++;
            } else {
                Thread.yield();
            }
        }

        assertEquals(successWrites.get(), polledCount);
        logPendingStats(rb);
    }

    private void logPendingStats(RingBuffer rb) {
        System.out.println("Pending Count: " + rb.getPendingCount());
        System.out.println("Dropped Count: " + rb.getDroppedCount());
    }
}
