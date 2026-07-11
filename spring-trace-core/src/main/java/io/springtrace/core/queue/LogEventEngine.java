package io.springtrace.core.queue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.springtrace.annotations.LogLevel;
import io.springtrace.core.destination.LogDestination;
import io.springtrace.core.model.LogEvent;
import io.springtrace.core.util.MaskingUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * LogEventEngine is the core background processor that manages the RingBuffer queue
 * and drains events to publish them to configured destinations.
 */
public class LogEventEngine {
    private static final Logger log = LoggerFactory.getLogger(LogEventEngine.class);

    private final RingBuffer ringBuffer;
    private final List<LogDestination> destinations = new CopyOnWriteArrayList<>();
    private final ObjectMapper objectMapper;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Set<String> redactFields = new HashSet<>();

    private ExecutorService dispatcherExecutor;
    private int threadPoolSize = 1;
    private long flushIntervalMs = 1000L;

    public LogEventEngine(int queueCapacity) {
        this.ringBuffer = new RingBuffer(queueCapacity);
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    public void setThreadPoolSize(int size) {
        this.threadPoolSize = Math.max(1, size);
    }

    public void setFlushIntervalMs(long ms) {
        this.flushIntervalMs = Math.max(10, ms);
    }

    public void setRedactFields(List<String> fields) {
        this.redactFields.clear();
        if (fields != null) {
            this.redactFields.addAll(fields);
        }
    }

    public void addDestination(LogDestination destination) {
        if (destination != null) {
            this.destinations.add(destination);
        }
    }

    public void setDestinations(List<LogDestination> newDestinations) {
        this.destinations.clear();
        if (newDestinations != null) {
            this.destinations.addAll(newDestinations);
        }
    }

    public RingBuffer getRingBuffer() {
        return ringBuffer;
    }

    /**
     * Starts the background dispatcher thread pool.
     */
    public synchronized void start() {
        if (running.compareAndSet(false, true)) {
            log.info("Starting SpringTrace LogEventEngine with threadPoolSize={}", threadPoolSize);
            dispatcherExecutor = Executors.newFixedThreadPool(threadPoolSize, r -> {
                Thread t = new Thread(r, "spring-trace-dispatcher");
                t.setDaemon(true);
                return t;
            });

            for (int i = 0; i < threadPoolSize; i++) {
                dispatcherExecutor.submit(this::dispatchLoop);
            }
        }
    }

    /**
     * Gracefully stops the engine, flushing any remaining logs in the RingBuffer.
     */
    public synchronized void stop() {
        if (running.compareAndSet(true, false)) {
            log.info("Stopping SpringTrace LogEventEngine, flushing remaining logs...");
            if (dispatcherExecutor != null) {
                dispatcherExecutor.shutdown();
                try {
                    if (!dispatcherExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                        dispatcherExecutor.shutdownNow();
                    }
                } catch (InterruptedException e) {
                    dispatcherExecutor.shutdownNow();
                    Thread.currentThread().interrupt();
                }
            }
            // Final drain
            drainRemaining();
            log.info("SpringTrace LogEventEngine stopped.");
        }
    }

    private void dispatchLoop() {
        // Wait strategy variables
        int spinCount = 0;
        final int maxSpins = 2000;

        while (running.get() || ringBuffer.getPendingCount() > 0) {
            try {
                LogEvent event = ringBuffer.poll();
                if (event != null) {
                    processAndPublish(event);
                    spinCount = 0;
                } else {
                    spinCount++;
                    if (spinCount > maxSpins) {
                        // Backoff to avoid spinning 100% CPU when idle
                        if (spinCount > maxSpins + 100) {
                            Thread.sleep(1); // Sleep for 1ms
                        } else {
                            Thread.yield();  // Yield
                        }
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.error("Error in background log dispatcher loop: ", e);
            }
        }
    }

    private void drainRemaining() {
        LogEvent event;
        while ((event = ringBuffer.poll()) != null) {
            try {
                processAndPublish(event);
            } catch (Exception e) {
                log.error("Error draining remaining log: ", e);
            }
        }
    }

    /**
     * Serializes, masks, and publishes a single LogEvent.
     */
    public void processAndPublish(LogEvent event) {
        try {
            // Apply data masking on structured metadata (Headers, QueryParams, PathVariables)
            if (event.isMaskSensitiveFields()) {
                event.setHeaders(MaskingUtils.maskSimpleMap(event.getHeaders(), redactFields));
                event.setQueryParams(MaskingUtils.maskSimpleMap(event.getQueryParams(), redactFields));
                event.setPathVariables(MaskingUtils.maskSimpleMap(event.getPathVariables(), redactFields));
            }

            // Lazy payload serialization & masking
            if (event.isWithPayload()) {
                String reqBodyStr = serializePayload(
                        event.getRequestBody(), 
                        event.getMaxPayloadSize(), 
                        event.isPrettyPrint(), 
                        event.isMaskSensitiveFields()
                );
                event.setRequestBody(reqBodyStr);

                String resBodyStr = serializePayload(
                        event.getResponseBody(), 
                        event.getMaxPayloadSize(), 
                        event.isPrettyPrint(), 
                        event.isMaskSensitiveFields()
                );
                event.setResponseBody(resBodyStr);
            } else {
                // If without payload, ensure request/response body are null/ignored
                event.setRequestBody(null);
                event.setResponseBody(null);
            }

            // Create global structured JSON representation of the LogEvent
            String serializedJson;
            try {
                serializedJson = event.isPrettyPrint() 
                        ? objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(event)
                        : objectMapper.writeValueAsString(event);
            } catch (Exception e) {
                log.error("Failed to serialize LogEvent itself to JSON: {}", e.getMessage());
                serializedJson = "{\"error\":\"Failed to serialize LogEvent: " + e.getMessage() + "\"}";
            }

            // Dispatch to all registered destinations
            if (destinations.isEmpty()) {
                // Default to Console if empty
                log.warn("No destinations configured for SpringTrace. Defaulting to system console.");
            } else {
                for (LogDestination destination : destinations) {
                    try {
                        destination.write(event, serializedJson);
                    } catch (Exception e) {
                        log.error("Destination '{}' failed to write log: {}", destination.getName(), e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            log.error("Fatal error during log processing: ", e);
        }
    }

    private String serializePayload(Object payload, int maxSize, boolean pretty, boolean mask) {
        if (payload == null) {
            return null;
        }
        try {
            if (payload instanceof String) {
                String str = (String) payload;
                if ((str.startsWith("{") && str.endsWith("}")) || (str.startsWith("[") && str.endsWith("]"))) {
                    try {
                        JsonNode node = objectMapper.readTree(str);
                        if (mask) {
                            MaskingUtils.maskJsonNode(node, redactFields);
                        }
                        String result = pretty 
                                ? objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(node)
                                : objectMapper.writeValueAsString(node);
                        return truncate(result, maxSize);
                    } catch (Exception parseException) {
                        // Not valid JSON, process as plain string
                        return truncate(str, maxSize);
                    }
                }
                return truncate(str, maxSize);
            }

            // Object payload
            if (mask) {
                com.fasterxml.jackson.databind.JsonNode node = objectMapper.valueToTree(payload);
                MaskingUtils.maskJsonNode(node, redactFields);
                String result = pretty 
                        ? objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(node)
                        : objectMapper.writeValueAsString(node);
                return truncate(result, maxSize);
            } else {
                String result = pretty 
                        ? objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload)
                        : objectMapper.writeValueAsString(payload);
                return truncate(result, maxSize);
            }
        } catch (Exception e) {
            log.error("SpringTrace failed to serialize payload: {}", e.getMessage());
            return "SerializationError: " + e.getMessage();
        }
    }

    private String truncate(String text, int maxSize) {
        if (text == null) return null;
        if (text.length() <= maxSize) return text;
        return text.substring(0, maxSize) + " ... [Truncated due to size limit]";
    }
}
