package io.springtrace.autoconfigure.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * SecurityContextHelper safely retrieves username from Spring Security Context
 * if Spring Security is available on the classpath.
 */
public class SecurityContextHelper {
    private static final Logger log = LoggerFactory.getLogger(SecurityContextHelper.class);
    private static final boolean SPRING_SECURITY_AVAILABLE;

    static {
        boolean available = false;
        try {
            Class.forName("org.springframework.security.core.context.SecurityContextHolder");
            available = true;
        } catch (ClassNotFoundException e) {
            // Spring Security not on classpath
        }
        SPRING_SECURITY_AVAILABLE = available;
    }

    public static String getUsername() {
        if (!SPRING_SECURITY_AVAILABLE) {
            return null;
        }
        try {
            return SpringSecurityExtractor.extractUsername();
        } catch (Throwable t) {
            log.trace("Spring Security context extraction failed: {}", t.getMessage());
            return null;
        }
    }

    // Inner class to prevent eager class loading of Spring Security classes
    private static class SpringSecurityExtractor {
        public static String extractUsername() {
            org.springframework.security.core.context.SecurityContext context = 
                    org.springframework.security.core.context.SecurityContextHolder.getContext();
            if (context != null && context.getAuthentication() != null) {
                org.springframework.security.core.Authentication auth = context.getAuthentication();
                if (auth != null && auth.isAuthenticated()) {
                    return auth.getName();
                }
            }
            return null;
        }
    }
}
