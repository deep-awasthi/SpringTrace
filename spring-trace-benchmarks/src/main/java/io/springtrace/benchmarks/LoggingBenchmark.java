package io.springtrace.benchmarks;

import io.springtrace.annotations.LogLevel;
import io.springtrace.core.model.LogEvent;
import io.springtrace.core.queue.LogEventEngine;
import io.springtrace.core.queue.RingBuffer;
import io.springtrace.core.util.MaskingUtils;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.infra.Blackhole;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(1)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class LoggingBenchmark {

    private RingBuffer ringBuffer;
    private LogEventEngine engine;
    private Map<String, Object> payloadToMask;
    private Set<String> sensitiveFields;

    @Setup(Level.Trial)
    public void setup() {
        this.ringBuffer = new RingBuffer(65536);
        this.engine = new LogEventEngine(1024);
        
        // Sample request body map to benchmark masking overhead
        this.payloadToMask = new HashMap<>();
        payloadToMask.put("username", "john_doe");
        payloadToMask.put("email", "john@example.com");
        payloadToMask.put("password", "superSecret123!");
        payloadToMask.put("creditCard", "1234-5678-9876-5432");
        
        Map<String, Object> nested = new HashMap<>();
        nested.put("token", "xyz-auth-token-12345");
        nested.put("address", "123 Main St");
        
        payloadToMask.put("authDetails", nested);

        this.sensitiveFields = Set.of("password", "token", "creditcard");
    }

    @Benchmark
    public void baseline(Blackhole bh) {
        // Direct method call baseline (do nothing)
        bh.consume(System.nanoTime());
    }

    @Benchmark
    public void benchmarkQueueIngestion(Blackhole bh) {
        long sequence = ringBuffer.claimSequence();
        if (sequence != -1L) {
            LogEvent event = ringBuffer.getEvent(sequence);
            event.reset();
            event.setTimestamp(Instant.now());
            event.setClassName("UserService");
            event.setMethodName("createUser");
            event.setLogLevel(LogLevel.INFO);
            event.setThreadName(Thread.currentThread().getName());
            
            ringBuffer.publish(sequence);
            bh.consume(event);
        }
    }

    @Benchmark
    public void benchmarkMaskingEngine(Blackhole bh) {
        Map<String, Object> masked = MaskingUtils.maskMap(payloadToMask, sensitiveFields);
        bh.consume(masked);
    }
}
