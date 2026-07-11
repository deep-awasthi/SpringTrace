package io.springtrace.autoconfigure.aspect;

import io.springtrace.annotations.LogLevel;
import io.springtrace.annotations.LogWithPayload;
import io.springtrace.annotations.LogWithoutPayload;
import io.springtrace.autoconfigure.properties.SpringTraceProperties;
import io.springtrace.autoconfigure.util.SecurityContextHelper;
import io.springtrace.autoconfigure.util.TracingHelper;
import io.springtrace.core.model.LogEvent;
import io.springtrace.core.queue.LogEventEngine;
import io.springtrace.core.queue.RingBuffer;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.HandlerMapping;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Aspect
public class SpringTraceAspect {
    private static final Logger log = LoggerFactory.getLogger(SpringTraceAspect.class);

    private final LogEventEngine logEventEngine;
    private final SpringTraceProperties properties;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    private final ConcurrentHashMap<Method, MethodMetadata> metadataCache = new ConcurrentHashMap<>();

    public SpringTraceAspect(LogEventEngine logEventEngine, SpringTraceProperties properties) {
        this.logEventEngine = logEventEngine;
        this.properties = properties;
        log.info("Initialized SpringTraceAspect successfully.");
    }

    @Pointcut("@annotation(io.springtrace.annotations.LogWithPayload) || @within(io.springtrace.annotations.LogWithPayload)")
    public void logWithPayloadPointcut() {}

    @Pointcut("@annotation(io.springtrace.annotations.LogWithoutPayload) || @within(io.springtrace.annotations.LogWithoutPayload)")
    public void logWithoutPayloadPointcut() {}

    @Around("logWithPayloadPointcut() || logWithoutPayloadPointcut()")
    public Object trace(ProceedingJoinPoint pjp) throws Throwable {
        if (!properties.isEnabled()) {
            return pjp.proceed();
        }

        MethodSignature signature = (MethodSignature) pjp.getSignature();
        Method method = signature.getMethod();

        // 1. Resolve and Cache Method Metadata
        MethodMetadata metadata = metadataCache.computeIfAbsent(method, this::resolveMetadata);
        if (!metadata.present) {
            return pjp.proceed();
        }

        // 2. HTTP Ignored Paths Check
        HttpServletRequest request = getCurrentRequest();
        if (request != null && isPathIgnored(request.getRequestURI())) {
            return pjp.proceed();
        }

        long startNs = System.nanoTime();
        Instant timestamp = Instant.now();

        Object result = null;
        Throwable thrown = null;

        try {
            result = pjp.proceed();
            return result;
        } catch (Throwable t) {
            thrown = t;
            throw t;
        } finally {
            try {
                long durationNs = System.nanoTime() - startNs;
                captureLogEvent(pjp, metadata, request, result, thrown, timestamp, durationNs);
            } catch (Throwable logError) {
                // Ensure logging issues never impact the business method execution
                log.error("SpringTrace aspect failed to capture log: {}", logError.getMessage());
            }
        }
    }

    private boolean isPathIgnored(String uri) {
        if (uri == null || properties.getIgnoredPaths() == null) {
            return false;
        }
        for (String pattern : properties.getIgnoredPaths()) {
            if (pathMatcher.match(pattern, uri)) {
                return true;
            }
        }
        return false;
    }

    private void captureLogEvent(ProceedingJoinPoint pjp, MethodMetadata metadata, HttpServletRequest request,
                                 Object result, Throwable thrown, Instant timestamp, long durationNs) {
        
        RingBuffer ringBuffer = logEventEngine.getRingBuffer();
        long sequence = ringBuffer.claimSequence();
        
        // If ring buffer is full, claimSequence returns -1L (non-blocking drop)
        if (sequence == -1L) {
            log.warn("SpringTrace RingBuffer is full. Dropped log event for {}#{}", metadata.className, metadata.methodName);
            return;
        }

        LogEvent event = ringBuffer.getEvent(sequence);
        event.reset();

        // Populate basic metadata
        event.setTimestamp(timestamp);
        event.setDurationNs(durationNs);
        event.setClassName(metadata.className);
        event.setMethodName(metadata.methodName);
        event.setPackageName(metadata.packageName);
        event.setThreadName(Thread.currentThread().getName());
        event.setLogLevel(metadata.level);

        // Configuration propagation
        event.setWithPayload(metadata.withPayload);
        event.setPrettyPrint(metadata.prettyPrint);
        event.setLogHeaders(metadata.logHeaders);
        event.setLogQueryParams(metadata.logQueryParams);
        event.setMaxPayloadSize(metadata.maxPayloadSize);
        event.setMaskSensitiveFields(metadata.maskSensitiveFields);

        // Tracing and correlation Context
        event.setTraceId(TracingHelper.getTraceId());
        event.setSpanId(TracingHelper.getSpanId());
        event.setCorrelationId(TracingHelper.getCorrelationId());
        event.setUserId(SecurityContextHelper.getUsername());

        // Extract Servlet context details if present
        if (request != null) {
            event.setHttpMethod(request.getMethod());
            event.setUri(request.getRequestURI());
            
            HttpSession session = request.getSession(false);
            if (session != null) {
                event.setSessionId(session.getId());
            }

            // Extract HTTP headers if enabled
            if (metadata.logHeaders && properties.isIncludeHeaders()) {
                Map<String, String> headers = new HashMap<>();
                Enumeration<String> headerNames = request.getHeaderNames();
                if (headerNames != null) {
                    while (headerNames.hasMoreElements()) {
                        String name = headerNames.nextElement();
                        headers.put(name, request.getHeader(name));
                    }
                }
                event.setHeaders(headers);
            }

            // Extract Query parameters if enabled
            if (metadata.logQueryParams && properties.isIncludeQueryParams()) {
                Map<String, String> queryParams = new HashMap<>();
                Enumeration<String> parameterNames = request.getParameterNames();
                if (parameterNames != null) {
                    while (parameterNames.hasMoreElements()) {
                        String name = parameterNames.nextElement();
                        queryParams.put(name, request.getParameter(name));
                    }
                }
                event.setQueryParams(queryParams);
            }

            // Extract Path variables if enabled
            if (properties.isIncludePathVariables()) {
                @SuppressWarnings("unchecked")
                Map<String, String> pathVariables = (Map<String, String>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
                if (pathVariables != null) {
                    event.setPathVariables(pathVariables);
                }
            }

            // Extract Response status code
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null && attributes.getResponse() != null) {
                event.setStatusCode(attributes.getResponse().getStatus());
            }
        }

        // Capture request/response payloads if enabled
        if (metadata.withPayload) {
            if (properties.isIncludeRequest()) {
                event.setRequestBody(extractRequestBody(pjp, metadata));
            }
            if (properties.isIncludeResponse() && thrown == null) {
                event.setResponseBody(result);
            }
        }

        // Capture Exceptions if present
        if (thrown != null) {
            event.setExceptionClass(thrown.getClass().getName());
            event.setExceptionMessage(thrown.getMessage());
            event.setStackTrace(getStackTraceAsString(thrown));
            
            // If exception, override default status code to 500 if in servlet context
            if (event.getStatusCode() == null || event.getStatusCode() < 400) {
                event.setStatusCode(500);
            }
            // For exceptions, we force ERROR log level
            event.setLogLevel(LogLevel.ERROR);
        }

        // Publish to RingBuffer (wakes up background thread)
        ringBuffer.publish(sequence);
    }

    private Object extractRequestBody(ProceedingJoinPoint pjp, MethodMetadata metadata) {
        Object[] args = pjp.getArgs();
        if (args == null || args.length == 0) {
            return null;
        }

        // Filter and serialize arguments
        Map<String, Object> params = new LinkedHashMap<>();
        String[] paramNames = metadata.parameterNames;

        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            if (isIgnoredType(arg)) {
                continue;
            }
            String name = (paramNames != null && paramNames.length > i) ? paramNames[i] : "arg" + i;
            params.put(name, arg);
        }

        if (params.isEmpty()) {
            return null;
        }
        if (params.size() == 1) {
            // Unpack single parameter for simpler presentation
            return params.values().iterator().next();
        }
        return params;
    }

    private boolean isIgnoredType(Object arg) {
        if (arg == null) return false;
        return arg instanceof HttpServletRequest ||
               arg instanceof HttpServletResponse ||
               arg instanceof HttpSession ||
               arg instanceof java.security.Principal ||
               arg instanceof org.springframework.ui.Model ||
               arg instanceof org.springframework.validation.BindingResult;
    }

    private HttpServletRequest getCurrentRequest() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attributes != null ? attributes.getRequest() : null;
    }

    private String getStackTraceAsString(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }

    private MethodMetadata resolveMetadata(Method method) {
        MethodMetadata meta = new MethodMetadata();
        
        LogWithPayload logWith = method.getAnnotation(LogWithPayload.class);
        if (logWith == null) {
            logWith = method.getDeclaringClass().getAnnotation(LogWithPayload.class);
        }

        LogWithoutPayload logWithout = method.getAnnotation(LogWithoutPayload.class);
        if (logWithout == null) {
            logWithout = method.getDeclaringClass().getAnnotation(LogWithoutPayload.class);
        }

        if (logWith != null) {
            meta.present = true;
            meta.withPayload = true;
            meta.level = logWith.level();
            meta.prettyPrint = logWith.prettyPrint();
            meta.logHeaders = logWith.logHeaders();
            meta.logQueryParams = logWith.logQueryParams();
            meta.maxPayloadSize = logWith.maxPayloadSize();
            meta.maskSensitiveFields = logWith.maskSensitiveFields();
        } else if (logWithout != null) {
            meta.present = true;
            meta.withPayload = false;
            meta.level = logWithout.level();
            meta.prettyPrint = logWithout.prettyPrint();
            meta.logHeaders = logWithout.logHeaders();
            meta.logQueryParams = logWithout.logQueryParams();
            meta.maxPayloadSize = properties.getMaxPayloadSize(); // Default
            meta.maskSensitiveFields = logWithout.maskSensitiveFields();
        } else {
            meta.present = false;
            return meta;
        }

        meta.className = method.getDeclaringClass().getSimpleName();
        meta.methodName = method.getName();
        meta.packageName = method.getDeclaringClass().getPackageName();

        // Parameter names caching
        Parameter[] params = method.getParameters();
        if (params != null) {
            meta.parameterNames = new String[params.length];
            for (int i = 0; i < params.length; i++) {
                meta.parameterNames[i] = params[i].getName();
            }
        }

        return meta;
    }

    private static class MethodMetadata {
        boolean present;
        boolean withPayload;
        LogLevel level;
        boolean prettyPrint;
        boolean logHeaders;
        boolean logQueryParams;
        int maxPayloadSize;
        boolean maskSensitiveFields;
        
        String className;
        String methodName;
        String packageName;
        String[] parameterNames;
    }
}
