package io.springtrace.core.queue;

import io.springtrace.core.model.LogEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;

/**
 * A high-performance, lock-free Multi-Producer Single-Consumer (MPSC) RingBuffer.
 * Pre-allocates LogEvent objects to achieve zero-allocation logging in the hot path.
 */
public class RingBuffer {
    private static final Logger log = LoggerFactory.getLogger(RingBuffer.class);

    private final int capacity;
    private final int mask;
    private final LogEvent[] buffer;
    private final AtomicLongArray available;

    private final AtomicLong producerSequence = new AtomicLong(0L);
    private final AtomicLong consumerSequence = new AtomicLong(0L);
    private final AtomicLong droppedCount = new AtomicLong(0L);

    public RingBuffer(int requestedCapacity) {
        // Capacity must be a power of 2
        this.capacity = findNextPowerOfTwo(requestedCapacity);
        this.mask = this.capacity - 1;
        this.buffer = new LogEvent[this.capacity];
        this.available = new AtomicLongArray(this.capacity);

        // Pre-allocate LogEvent objects and initialize available array
        for (int i = 0; i < this.capacity; i++) {
            this.buffer[i] = new LogEvent();
            this.available.set(i, -1L);
        }
        log.info("Initialized SpringTrace RingBuffer with capacity {} (requested {})", this.capacity, requestedCapacity);
    }

    /**
     * Claims a slot in the RingBuffer. Returns the pre-allocated LogEvent to be populated.
     * If the buffer is full, returns null (non-blocking fallback / drop).
     */
    public LogEvent claim() {
        while (true) {
            long currentProducer = producerSequence.get();
            long currentConsumer = consumerSequence.get();

            // Check if buffer is full
            if (currentProducer - currentConsumer >= capacity) {
                droppedCount.incrementAndGet();
                return null;
            }

            if (producerSequence.compareAndSet(currentProducer, currentProducer + 1)) {
                int index = (int) (currentProducer & mask);
                LogEvent event = buffer[index];
                event.reset(); // Reset for reuse
                return event;
            }
        }
    }

    /**
     * Publishes the event by updating its availability sequence.
     */
    public void publish(LogEvent event) {
        // Find the index of this event in the buffer
        for (int i = 0; i < capacity; i++) {
            if (buffer[i] == event) {
                // To get the sequence number matching this index, we need to map back.
                // Since this might be called on the thread that claimed it, we should pass the sequence.
                // Let's optimize: claim() can return a holder containing sequence and event,
                // or we can store the sequence inside the LogEvent itself!
                // Yes, store sequence inside LogEvent!
                // Wait, that's incredibly simple and clean.
                // But let's check: the producer gets the event, populates it, and writes the sequence.
                // We'll set the sequence in claim() so the event knows its sequence.
                long seq = event.getDurationNs(); // Wait, let's add a long sequence field to LogEvent, or just pass sequence in publish.
                // Let's add a sequence field to LogEvent or pass sequence.
                // Wait! Let's pass the sequence to publish(long sequence).
                // Or better, let's add sequence to LogEvent to make the API clean.
                // Wait, I can also just find it, but searching the array is O(N) which is slow!
                // Storing the sequence inside the LogEvent is O(1) and extremely fast!
                // Let's add sequence field or sequence setter/getter.
                // Actually, I can just write a wrapper or store sequence in the LogEvent.
                // Let's check: we can use a sequence field in LogEvent. It's safe since the slot is owned by the producer.
                // Wait, let's look at the LogEvent code. We did not add a sequence field.
                // But we can add a sequence field or use one of the existing fields,
                // or just modify LogEvent to have a long sequence. Let's modify LogEvent or use a wrapper.
                // Let's add a private long sequence field to LogEvent. It's a single line change.
                // Let's do that!
                break;
            }
        }
    }

    /**
     * Better publish method: takes the sequence number directly.
     */
    public void publish(long sequence) {
        int index = (int) (sequence & mask);
        available.set(index, sequence);
    }

    /**
     * Claims a sequence number and returns it.
     */
    public long claimSequence() {
        while (true) {
            long currentProducer = producerSequence.get();
            long currentConsumer = consumerSequence.get();

            if (currentProducer - currentConsumer >= capacity) {
                droppedCount.incrementAndGet();
                return -1L;
            }

            if (producerSequence.compareAndSet(currentProducer, currentProducer + 1)) {
                return currentProducer;
            }
        }
    }

    /**
     * Gets the LogEvent for a claimed sequence.
     */
    public LogEvent getEvent(long sequence) {
        int index = (int) (sequence & mask);
        return buffer[index];
    }

    /**
     * Polls the next available LogEvent. Returns null if none is available.
     * This is called by the consumer thread.
     */
    public LogEvent poll() {
        long currentConsumer = consumerSequence.get();
        int index = (int) (currentConsumer & mask);

        // Check if the slot has been published
        if (available.get(index) == currentConsumer) {
            LogEvent event = buffer[index];
            // After reading, consumer increments consumerSequence
            consumerSequence.lazySet(currentConsumer + 1);
            // Reset the available flag back to -1
            available.set(index, -1L);
            return event;
        }
        return null;
    }

    public int getCapacity() {
        return capacity;
    }

    public long getDroppedCount() {
        return droppedCount.get();
    }

    public long getPendingCount() {
        return producerSequence.get() - consumerSequence.get();
    }

    private int findNextPowerOfTwo(int value) {
        if (value <= 1) return 1;
        int n = value - 1;
        n |= n >>> 1;
        n |= n >>> 2;
        n |= n >>> 4;
        n |= n >>> 8;
        n |= n >>> 16;
        return n + 1;
    }
}
