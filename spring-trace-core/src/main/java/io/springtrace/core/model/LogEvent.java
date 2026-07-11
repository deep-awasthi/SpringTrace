package io.springtrace.core.model;

import io.springtrace.annotations.LogLevel;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * LogEvent represents a single structured log entry captured by SpringTrace.
 * It is designed for maximum reuse in a ring buffer to reduce GC allocation pressure.
 */
public class LogEvent {
    private Instant timestamp;
    private long durationNs; // execution time in nanoseconds
    private String className;
    private String methodName;
    private String packageName;
    
    private String httpMethod;
    private String uri;
    private Integer statusCode;
    
    // Reusable pre-allocated maps to avoid GC allocation
    private final Map<String, String> headers = new HashMap<>(32);
    private final Map<String, String> queryParams = new HashMap<>(16);
    private final Map<String, String> pathVariables = new HashMap<>(8);
    
    private Object requestBody;
    private Object responseBody;
    
    private String exceptionClass;
    private String exceptionMessage;
    private String stackTrace;
    
    private String threadName;
    private String traceId;
    private String spanId;
    private String correlationId;
    private String userId;
    private String sessionId;
    
    private LogLevel logLevel;
    
    // Config metadata to drive serialization on background thread
    private boolean prettyPrint;
    private boolean logHeaders;
    private boolean logQueryParams;
    private int maxPayloadSize;
    private boolean maskSensitiveFields;
    private boolean withPayload; // true if @LogWithPayload, false if @LogWithoutPayload

    public LogEvent() {
        // No-arg constructor for pre-allocation
    }

    /**
     * Resets the event to default state for reuse.
     */
    public void reset() {
        this.timestamp = null;
        this.durationNs = 0L;
        this.className = null;
        this.methodName = null;
        this.packageName = null;
        this.httpMethod = null;
        this.uri = null;
        this.statusCode = null;
        
        this.headers.clear();
        this.queryParams.clear();
        this.pathVariables.clear();
        
        this.requestBody = null;
        this.responseBody = null;
        
        this.exceptionClass = null;
        this.exceptionMessage = null;
        this.stackTrace = null;
        
        this.threadName = null;
        this.traceId = null;
        this.spanId = null;
        this.correlationId = null;
        this.userId = null;
        this.sessionId = null;
        
        this.logLevel = null;
        this.prettyPrint = false;
        this.logHeaders = false;
        this.logQueryParams = true;
        this.maxPayloadSize = 5000;
        this.maskSensitiveFields = true;
        this.withPayload = false;
    }

    // Getters and Setters
    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }

    public long getDurationNs() { return durationNs; }
    public void setDurationNs(long durationNs) { this.durationNs = durationNs; }

    public String getClassName() { return className; }
    public void setClassName(String className) { this.className = className; }

    public String getMethodName() { return methodName; }
    public void setMethodName(String methodName) { this.methodName = methodName; }

    public String getPackageName() { return packageName; }
    public void setPackageName(String packageName) { this.packageName = packageName; }

    public String getHttpMethod() { return httpMethod; }
    public void setHttpMethod(String httpMethod) { this.httpMethod = httpMethod; }

    public String getUri() { return uri; }
    public void setUri(String uri) { this.uri = uri; }

    public Integer getStatusCode() { return statusCode; }
    public void setStatusCode(Integer statusCode) { this.statusCode = statusCode; }

    public Map<String, String> getHeaders() { return headers; }
    public void setHeaders(Map<String, String> newHeaders) {
        this.headers.clear();
        if (newHeaders != null) {
            this.headers.putAll(newHeaders);
        }
    }

    public Map<String, String> getQueryParams() { return queryParams; }
    public void setQueryParams(Map<String, String> newQueryParams) {
        this.queryParams.clear();
        if (newQueryParams != null) {
            this.queryParams.putAll(newQueryParams);
        }
    }

    public Map<String, String> getPathVariables() { return pathVariables; }
    public void setPathVariables(Map<String, String> newPathVariables) {
        this.pathVariables.clear();
        if (newPathVariables != null) {
            this.pathVariables.putAll(newPathVariables);
        }
    }

    public Object getRequestBody() { return requestBody; }
    public void setRequestBody(Object requestBody) { this.requestBody = requestBody; }

    public Object getResponseBody() { return responseBody; }
    public void setResponseBody(Object responseBody) { this.responseBody = responseBody; }

    public String getExceptionClass() { return exceptionClass; }
    public void setExceptionClass(String exceptionClass) { this.exceptionClass = exceptionClass; }

    public String getExceptionMessage() { return exceptionMessage; }
    public void setExceptionMessage(String exceptionMessage) { this.exceptionMessage = exceptionMessage; }

    public String getStackTrace() { return stackTrace; }
    public void setStackTrace(String stackTrace) { this.stackTrace = stackTrace; }

    public String getThreadName() { return threadName; }
    public void setThreadName(String threadName) { this.threadName = threadName; }

    public String getTraceId() { return traceId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }

    public String getSpanId() { return spanId; }
    public void setSpanId(String spanId) { this.spanId = spanId; }

    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public LogLevel getLogLevel() { return logLevel; }
    public void setLogLevel(LogLevel logLevel) { this.logLevel = logLevel; }

    public boolean isPrettyPrint() { return prettyPrint; }
    public void setPrettyPrint(boolean prettyPrint) { this.prettyPrint = prettyPrint; }

    public boolean isLogHeaders() { return logHeaders; }
    public void setLogHeaders(boolean logHeaders) { this.logHeaders = logHeaders; }

    public boolean isLogQueryParams() { return logQueryParams; }
    public void setLogQueryParams(boolean logQueryParams) { this.logQueryParams = logQueryParams; }

    public int getMaxPayloadSize() { return maxPayloadSize; }
    public void setMaxPayloadSize(int maxPayloadSize) { this.maxPayloadSize = maxPayloadSize; }

    public boolean isMaskSensitiveFields() { return maskSensitiveFields; }
    public void setMaskSensitiveFields(boolean maskSensitiveFields) { this.maskSensitiveFields = maskSensitiveFields; }

    public boolean isWithPayload() { return withPayload; }
    public void setWithPayload(boolean withPayload) { this.withPayload = withPayload; }

    /**
     * Fluent Builder helper for LogEvent.
     */
    public static class Builder {
        private final LogEvent event = new LogEvent();

        public Builder timestamp(Instant timestamp) { event.setTimestamp(timestamp); return this; }
        public Builder durationNs(long durationNs) { event.setDurationNs(durationNs); return this; }
        public Builder className(String className) { event.setClassName(className); return this; }
        public Builder methodName(String methodName) { event.setMethodName(methodName); return this; }
        public Builder packageName(String packageName) { event.setPackageName(packageName); return this; }
        public Builder httpMethod(String httpMethod) { event.setHttpMethod(httpMethod); return this; }
        public Builder uri(String uri) { event.setUri(uri); return this; }
        public Builder statusCode(Integer statusCode) { event.setStatusCode(statusCode); return this; }
        public Builder headers(Map<String, String> headers) { event.setHeaders(headers); return this; }
        public Builder queryParams(Map<String, String> queryParams) { event.setQueryParams(queryParams); return this; }
        public Builder pathVariables(Map<String, String> pathVariables) { event.setPathVariables(pathVariables); return this; }
        public Builder requestBody(Object requestBody) { event.setRequestBody(requestBody); return this; }
        public Builder responseBody(Object responseBody) { event.setResponseBody(responseBody); return this; }
        public Builder exceptionClass(String exceptionClass) { event.setExceptionClass(exceptionClass); return this; }
        public Builder exceptionMessage(String exceptionMessage) { event.setExceptionMessage(exceptionMessage); return this; }
        public Builder stackTrace(String stackTrace) { event.setStackTrace(stackTrace); return this; }
        public Builder threadName(String threadName) { event.setThreadName(threadName); return this; }
        public Builder traceId(String traceId) { event.setTraceId(traceId); return this; }
        public Builder spanId(String spanId) { event.setSpanId(spanId); return this; }
        public Builder correlationId(String correlationId) { event.setCorrelationId(correlationId); return this; }
        public Builder userId(String userId) { event.setUserId(userId); return this; }
        public Builder sessionId(String sessionId) { event.setSessionId(sessionId); return this; }
        public Builder logLevel(LogLevel logLevel) { event.setLogLevel(logLevel); return this; }
        public Builder prettyPrint(boolean prettyPrint) { event.setPrettyPrint(prettyPrint); return this; }
        public Builder logHeaders(boolean logHeaders) { event.setLogHeaders(logHeaders); return this; }
        public Builder logQueryParams(boolean logQueryParams) { event.setLogQueryParams(logQueryParams); return this; }
        public Builder maxPayloadSize(int maxPayloadSize) { event.setMaxPayloadSize(maxPayloadSize); return this; }
        public Builder maskSensitiveFields(boolean maskSensitiveFields) { event.setMaskSensitiveFields(maskSensitiveFields); return this; }
        public Builder withPayload(boolean withPayload) { event.setWithPayload(withPayload); return this; }

        public LogEvent build() {
            return event;
        }
    }

    public static Builder builder() {
        return new Builder();
    }
}
