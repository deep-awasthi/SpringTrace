package io.springtrace.autoconfigure.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "springtrace")
public class SpringTraceProperties {
    private boolean enabled = true;
    private String destination = "console"; // console, file, elk, loki, splunk, datadog, kafka, rabbitmq, custom
    private boolean async = true;
    private boolean prettyJson = false;
    private boolean includeRequest = true;
    private boolean includeResponse = true;
    private boolean includeQueryParams = true;
    private boolean includePathVariables = true;
    private boolean includeHeaders = false;
    private int maxPayloadSize = 5000;
    private int threadPoolSize = 1;
    private int queueCapacity = 50000;
    private long slowRequestThresholdMs = 500L;
    private int batchSize = 100;
    private long flushIntervalMs = 1000L;
    
    // File configuration
    private String filePath = "spring-trace.log";
    
    // Remote connection configs
    private String destinationUrl;
    private String apiToken;
    private String serviceName = "spring-trace";
    
    // Kafka configs
    private String kafkaBootstrapServers = "localhost:9092";
    private String kafkaTopic = "spring-trace-logs";
    
    // RabbitMQ configs
    private String rabbitHost = "localhost";
    private int rabbitPort = 5672;
    private String rabbitUsername = "guest";
    private String rabbitPassword = "guest";
    private String rabbitExchange = "spring-trace-exchange";
    private String rabbitRoutingKey = "log.event";

    private List<String> redactFields = new ArrayList<>(List.of(
            "password", "passwd", "token", "authorization", "secret",
            "apiKey", "accessToken", "refreshToken", "creditCard", "cvv", "otp"
    ));
    
    private List<String> ignoredPaths = new ArrayList<>(List.of(
            "/actuator/**", "/health", "/swagger-ui/**", "/v3/api-docs/**"
    ));

    // Getters and Setters
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }

    public boolean isAsync() { return async; }
    public void setAsync(boolean async) { this.async = async; }

    public boolean isPrettyJson() { return prettyJson; }
    public void setPrettyJson(boolean prettyJson) { this.prettyJson = prettyJson; }

    public boolean isIncludeRequest() { return includeRequest; }
    public void setIncludeRequest(boolean includeRequest) { this.includeRequest = includeRequest; }

    public boolean isIncludeResponse() { return includeResponse; }
    public void setIncludeResponse(boolean includeResponse) { this.includeResponse = includeResponse; }

    public boolean isIncludeQueryParams() { return includeQueryParams; }
    public void setIncludeQueryParams(boolean includeQueryParams) { this.includeQueryParams = includeQueryParams; }

    public boolean isIncludePathVariables() { return includePathVariables; }
    public void setIncludePathVariables(boolean includePathVariables) { this.includePathVariables = includePathVariables; }

    public boolean isIncludeHeaders() { return includeHeaders; }
    public void setIncludeHeaders(boolean includeHeaders) { this.includeHeaders = includeHeaders; }

    public int getMaxPayloadSize() { return maxPayloadSize; }
    public void setMaxPayloadSize(int maxPayloadSize) { this.maxPayloadSize = maxPayloadSize; }

    public int getThreadPoolSize() { return threadPoolSize; }
    public void setThreadPoolSize(int threadPoolSize) { this.threadPoolSize = threadPoolSize; }

    public int getQueueCapacity() { return queueCapacity; }
    public void setQueueCapacity(int queueCapacity) { this.queueCapacity = queueCapacity; }

    public long getSlowRequestThresholdMs() { return slowRequestThresholdMs; }
    public void setSlowRequestThresholdMs(long slowRequestThresholdMs) { this.slowRequestThresholdMs = slowRequestThresholdMs; }

    public int getBatchSize() { return batchSize; }
    public void setBatchSize(int batchSize) { this.batchSize = batchSize; }

    public long getFlushIntervalMs() { return flushIntervalMs; }
    public void setFlushIntervalMs(long flushIntervalMs) { this.flushIntervalMs = flushIntervalMs; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    public String getDestinationUrl() { return destinationUrl; }
    public void setDestinationUrl(String destinationUrl) { this.destinationUrl = destinationUrl; }

    public String getApiToken() { return apiToken; }
    public void setApiToken(String apiToken) { this.apiToken = apiToken; }

    public String getServiceName() { return serviceName; }
    public void setServiceName(String serviceName) { this.serviceName = serviceName; }

    public String getKafkaBootstrapServers() { return kafkaBootstrapServers; }
    public void setKafkaBootstrapServers(String kafkaBootstrapServers) { this.kafkaBootstrapServers = kafkaBootstrapServers; }

    public String getKafkaTopic() { return kafkaTopic; }
    public void setKafkaTopic(String kafkaTopic) { this.kafkaTopic = kafkaTopic; }

    public String getRabbitHost() { return rabbitHost; }
    public void setRabbitHost(String rabbitHost) { this.rabbitHost = rabbitHost; }

    public int getRabbitPort() { return rabbitPort; }
    public void setRabbitPort(int rabbitPort) { this.rabbitPort = rabbitPort; }

    public String getRabbitUsername() { return rabbitUsername; }
    public void setRabbitUsername(String rabbitUsername) { this.rabbitUsername = rabbitUsername; }

    public String getRabbitPassword() { return rabbitPassword; }
    public void setRabbitPassword(String rabbitPassword) { this.rabbitPassword = rabbitPassword; }

    public String getRabbitExchange() { return rabbitExchange; }
    public void setRabbitExchange(String rabbitExchange) { this.rabbitExchange = rabbitExchange; }

    public String getRabbitRoutingKey() { return rabbitRoutingKey; }
    public void setRabbitRoutingKey(String rabbitRoutingKey) { this.rabbitRoutingKey = rabbitRoutingKey; }

    public List<String> getRedactFields() { return redactFields; }
    public void setRedactFields(List<String> redactFields) { this.redactFields = redactFields; }

    public List<String> getIgnoredPaths() { return ignoredPaths; }
    public void setIgnoredPaths(List<String> ignoredPaths) { this.ignoredPaths = ignoredPaths; }
}
