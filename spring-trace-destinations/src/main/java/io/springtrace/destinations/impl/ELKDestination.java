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
 * ELKDestination sends JSON logs to Logstash/Elasticsearch via HTTP POST.
 */
public class ELKDestination implements LogDestination {
    private static final Logger log = LoggerFactory.getLogger(ELKDestination.class);

    private final HttpClient httpClient;
    private String url = "http://localhost:8080/logstash";

    public ELKDestination() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    public ELKDestination(String url) {
        this();
        if (url != null && !url.trim().isEmpty()) {
            this.url = url;
        }
    }

    @Override
    public void write(LogEvent event, String serializedJson) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(serializedJson))
                    .timeout(Duration.ofSeconds(3))
                    .build();

            httpClient.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                    .handle((response, ex) -> {
                        if (ex != null) {
                            log.error("Failed to push log to ELK endpoint [{}]: {}", url, ex.getMessage());
                        } else if (response.statusCode() >= 300) {
                            log.warn("ELK endpoint returned unexpected status code: {}", response.statusCode());
                        }
                        return null;
                    });
        } catch (Exception e) {
            log.error("Error creating HTTP request to ELK: {}", e.getMessage());
        }
    }

    @Override
    public String getName() {
        return "elk";
    }
}
