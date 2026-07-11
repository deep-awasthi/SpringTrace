package io.springtrace.destinations.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.springtrace.core.destination.LogDestination;
import io.springtrace.core.model.LogEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * LokiDestination sends logs to Grafana Loki using Loki's HTTP push API.
 */
public class LokiDestination implements LogDestination {
    private static final Logger log = LoggerFactory.getLogger(LokiDestination.class);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private String url = "http://localhost:3100/loki/api/v1/push";
    private String serviceName = "spring-trace";

    public LokiDestination() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        this.objectMapper = new ObjectMapper();
    }

    public LokiDestination(String url, String serviceName) {
        this();
        if (url != null && !url.trim().isEmpty()) {
            this.url = url;
        }
        if (serviceName != null && !serviceName.trim().isEmpty()) {
            this.serviceName = serviceName;
        }
    }

    @Override
    public void write(LogEvent event, String serializedJson) {
        try {
            Instant timestamp = event.getTimestamp() != null ? event.getTimestamp() : Instant.now();
            long nanos = timestamp.getEpochSecond() * 1_000_000_000L + timestamp.getNano();
            String nanosStr = String.valueOf(nanos);

            // Construct standard Loki Push API JSON Payload:
            // { "streams": [ { "stream": { "service": "...", "level": "..." }, "values": [ [ "nanos", "serializedJson" ] ] } ] }
            Map<String, String> streamLabels = Map.of(
                    "service", serviceName,
                    "level", event.getLogLevel() != null ? event.getLogLevel().name() : "INFO",
                    "class", event.getClassName() != null ? event.getClassName() : "unknown"
            );

            List<List<String>> values = List.of(List.of(nanosStr, serializedJson));
            Map<String, Object> streamObject = Map.of(
                    "stream", streamLabels,
                    "values", values
            );
            Map<String, Object> payload = Map.of("streams", List.of(streamObject));

            String requestBody = objectMapper.writeValueAsString(payload);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .timeout(Duration.ofSeconds(3))
                    .build();

            httpClient.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                    .handle((response, ex) -> {
                        if (ex != null) {
                            log.error("Failed to push log to Grafana Loki [{}]: {}", url, ex.getMessage());
                        } else if (response.statusCode() >= 300) {
                            log.warn("Loki endpoint returned unexpected status code: {}", response.statusCode());
                        }
                        return null;
                    });
        } catch (Exception e) {
            log.error("Error pushing log to Loki: {}", e.getMessage());
        }
    }

    @Override
    public String getName() {
        return "loki";
    }
}
