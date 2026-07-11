package io.springtrace.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Annotation to mark a method for tracing request and response payloads,
 * along with execution metadata.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface LogWithPayload {
    LogLevel level() default LogLevel.INFO;
    boolean prettyPrint() default false;
    boolean logHeaders() default false;
    boolean logQueryParams() default true;
    int maxPayloadSize() default 5000;
    boolean maskSensitiveFields() default true;
}
