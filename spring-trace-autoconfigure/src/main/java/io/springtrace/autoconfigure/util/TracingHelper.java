package io.springtrace.autoconfigure.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.util.UUID;

/**
 * TracingHelper resolves Trace ID, Span ID, and Correlation ID.
 * It checks SLF4J MDC, OpenTelemetry Context (if available), and request headers.
 */
public class TracingHelper {
    private static final Logger log = LoggerFactory.getLogger(TracingHelper.class);
    private static final boolean OPENTELEMETRY_AVAILABLE;

    static {
        boolean available = false;
        try {
            Class.forName("io.opentelemetry.api.trace.Span");
            available = true;
        } catch (ClassNotFoundException e) {
            // OpenTelemetry API not on classpath
        }
        OPENTELEMETRY_AVAILABLE = available;
    }

    public static String getTraceId() {
        // 1. Try MDC
        String traceId = MDC.get("traceId");
        if (traceId == null) {
            traceId = MDC.get("trace_id");
        }

        // 2. Try OpenTelemetry
        if (traceId == null && OPENTELEMETRY_AVAILABLE) {
            traceId = OpenTelemetryExtractor.extractTraceId();
        }

        return traceId;
    }

    public static String getSpanId() {
        // 1. Try MDC
        String spanId = MDC.get("spanId");
        if (spanId == null) {
            spanId = MDC.get("span_id");
        }

        // 2. Try OpenTelemetry
        if (spanId == null && OPENTELEMETRY_AVAILABLE) {
            spanId = OpenTelemetryExtractor.extractSpanId();
        }

        return spanId;
    }

    public static String getCorrelationId() {
        // 1. Try MDC
        String cid = MDC.get("correlationId");
        if (cid == null) {
            cid = MDC.get("correlation_id");
        }
        if (cid == null) {
            cid = MDC.get("X-Correlation-ID");
        }
        
        // 2. Fallback to generating one (stored in MDC if needed, or just returned)
        if (cid == null) {
            cid = UUID.randomUUID().toString();
            MDC.put("correlationId", cid);
        }
        return cid;
    }

    private static class OpenTelemetryExtractor {
        public static String extractTraceId() {
            try {
                io.opentelemetry.api.trace.SpanContext spanContext = 
                        io.opentelemetry.api.trace.Span.current().getSpanContext();
                if (spanContext.isValid()) {
                    return spanContext.getTraceId();
                }
            } catch (Throwable t) {
                log.trace("OpenTelemetry Trace ID extraction failed: {}", t.getMessage());
            }
            return null;
        }

        public static String extractSpanId() {
            try {
                io.opentelemetry.api.trace.SpanContext spanContext = 
                        io.opentelemetry.api.trace.Span.current().getSpanContext();
                if (spanContext.isValid()) {
                    return spanContext.getSpanId();
                }
            } catch (Throwable t) {
                log.trace("OpenTelemetry Span ID extraction failed: {}", t.getMessage());
            }
            return null;
        }
    }
}
