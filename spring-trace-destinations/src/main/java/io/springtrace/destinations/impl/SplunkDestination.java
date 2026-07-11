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
 * SplunkDestination pushes log events to Splunk HTTP Event Collector (HEC).
 */
public class SplunkDestination implements LogDestination {
    private static final Logger log = LoggerFactory.getLogger(SplunkDestination.class);

    private final HttpClient httpClient;
    private String url = "http://localhost:8088/services/collector/event";
    private String token = "splunk-hec-token-placeholder";

    public SplunkDestination() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    public SplunkDestination(String url, String token) {
        this();
        if (url != null && !url.trim().isEmpty()) {
            this.url = url;
        }
        if (token != null && !token.trim().isEmpty()) {
            this.token = token;
        }
    }

    @Override
    public void write(LogEvent event, String serializedJson) {
        try {
            // Build the Splunk HEC event wrapper JSON without heavy Map creation:
            // {"sourcetype": "_json", "event": <serializedJson>}
            String requestBody = "{\"sourcetype\": \"_json\", \"event\": " + serializedJson + "}";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Splunk " + token)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .timeout(Duration.ofSeconds(3))
                    .build();

            httpClient.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                    .handle((response, ex) -> {
                        if (ex != null) {
                            log.error("Failed to push log to Splunk HEC [{}]: {}", url, ex.getMessage());
                        } else if (response.statusCode() >= 300) {
                            log.warn("Splunk HEC returned unexpected status code: {}", response.statusCode());
                        }
                        return null;
                    });
        } catch (Exception e) {
            log.error("Error pushing log to Splunk: {}", e.getMessage());
        }
    }

    @Override
    public String getName() {
        return "splunk";
    }
}
