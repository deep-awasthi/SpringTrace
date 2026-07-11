package io.springtrace.destinations.impl;

import io.springtrace.core.destination.LogDestination;
import io.springtrace.core.model.LogEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * DatadogDestination pushes logs to Datadog Logs API via HTTP POST.
 */
public class DatadogDestination implements LogDestination {
    private static final Logger log = LoggerFactory.getLogger(DatadogDestination.class);

    private final HttpClient httpClient;
    private String url = "https://http-intake.logs.datadoghq.com/api/v2/logs";
    private String apiKey = "datadog-api-key-placeholder";

    public DatadogDestination() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    public DatadogDestination(String url, String apiKey) {
        this();
        if (url != null && !url.trim().isEmpty()) {
            this.url = url;
        }
        if (apiKey != null && !apiKey.trim().isEmpty()) {
            this.apiKey = apiKey;
        }
    }

    @Override
    public void write(LogEvent event, String serializedJson) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .header("DD-API-KEY", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(serializedJson))
                    .timeout(Duration.ofSeconds(3))
                    .build();

            httpClient.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                    .handle((response, ex) -> {
                        if (ex != null) {
                            log.error("Failed to push log to Datadog [{}]: {}", url, ex.getMessage());
                        } else if (response.statusCode() >= 300) {
                            log.warn("Datadog endpoint returned unexpected status code: {}", response.statusCode());
                        }
                        return null;
                    });
        } catch (Exception e) {
            log.error("Error pushing log to Datadog: {}", e.getMessage());
        }
    }

    @Override
    public String getName() {
        return "datadog";
    }
}
