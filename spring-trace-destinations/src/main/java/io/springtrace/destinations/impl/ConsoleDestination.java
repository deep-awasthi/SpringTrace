package io.springtrace.destinations.impl;

import io.springtrace.core.destination.LogDestination;
import io.springtrace.core.model.LogEvent;

import java.time.format.DateTimeFormatter;

/**
 * Default ConsoleDestination that outputs structured logs to System.out in a readable template format.
 */
public class ConsoleDestination implements LogDestination {

    private static final String SEPARATOR = "================================================================================";

    @Override
    public void write(LogEvent event, String serializedJson) {
        StringBuilder sb = new StringBuilder();
        sb.append(SEPARATOR).append("\n");
        sb.append(String.format("Timestamp      : %s\n", event.getTimestamp() != null ? event.getTimestamp().toString() : ""));
        sb.append(String.format("Service        : %s\n", event.getClassName() != null ? event.getClassName() : ""));
        sb.append(String.format("Method         : %s\n", event.getMethodName() != null ? event.getMethodName() : ""));
        
        if (event.getHttpMethod() != null) {
            sb.append(String.format("HTTP Method    : %s\n", event.getHttpMethod()));
        }
        if (event.getUri() != null) {
            sb.append(String.format("URI            : %s\n", event.getUri()));
        }
        if (event.getStatusCode() != null) {
            sb.append(String.format("Status         : %d\n", event.getStatusCode()));
        }

        // Convert duration nanoseconds to milliseconds
        double durationMs = event.getDurationNs() / 1_000_000.0;
        sb.append(String.format("Duration       : %.2f ms\n", durationMs));
        sb.append(String.format("Thread         : %s\n", event.getThreadName() != null ? event.getThreadName() : ""));

        if (event.getTraceId() != null) {
            sb.append(String.format("TraceId        : %s\n", event.getTraceId()));
        }
        if (event.getCorrelationId() != null) {
            sb.append(String.format("CorrelationId  : %s\n", event.getCorrelationId()));
        }
        if (event.getUserId() != null) {
            sb.append(String.format("UserId         : %s\n", event.getUserId()));
        }

        // Print request payload if present
        if (event.isWithPayload() && event.getRequestBody() != null) {
            sb.append("Request\n").append(event.getRequestBody()).append("\n");
        }

        // Print response payload if present
        if (event.isWithPayload() && event.getResponseBody() != null) {
            sb.append("Response\n").append(event.getResponseBody()).append("\n");
        }

        // Print exception if present
        if (event.getExceptionClass() != null) {
            sb.append(String.format("Exception      : %s\n", event.getExceptionClass()));
            sb.append(String.format("Message        : %s\n", event.getExceptionMessage()));
            if (event.getStackTrace() != null) {
                sb.append("Stacktrace     :\n").append(event.getStackTrace()).append("\n");
            }
        }

        sb.append(SEPARATOR);
        // Direct print to System.out as requested
        System.out.println(sb.toString());
    }

    @Override
    public String getName() {
        return "console";
    }
}
