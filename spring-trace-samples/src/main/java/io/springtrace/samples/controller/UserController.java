package io.springtrace.samples.controller;

import io.springtrace.annotations.LogLevel;
import io.springtrace.annotations.LogWithPayload;
import io.springtrace.annotations.LogWithoutPayload;
import io.springtrace.samples.model.User;
import io.springtrace.samples.model.UserRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/users")
public class UserController {

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @LogWithPayload(
            level = LogLevel.INFO,
            prettyPrint = true,
            logHeaders = true,
            logQueryParams = true,
            maxPayloadSize = 10000,
            maskSensitiveFields = true
    )
    public User createUser(@RequestBody UserRequest request) {
        // Simulate User registration logic
        return new User(UUID.randomUUID().toString(), request.username(), request.email(), request.role());
    }

    @GetMapping("/{id}")
    @LogWithoutPayload(
            level = LogLevel.DEBUG,
            prettyPrint = true,
            logHeaders = true,
            logQueryParams = true,
            maskSensitiveFields = true
    )
    public User getUser(@PathVariable String id, @RequestParam(required = false) String search) {
        return new User(id, "john_doe", "john@example.com", "USER");
    }

    @GetMapping("/error")
    @LogWithPayload
    public User triggerError() {
        throw new IllegalArgumentException("Simulated business error for SpringTrace testing.");
    }

    @GetMapping("/slow")
    @LogWithPayload
    public User triggerSlowRequest() throws InterruptedException {
        Thread.sleep(600); // Exceeds slow request threshold (500ms)
        return new User(UUID.randomUUID().toString(), "lazy_developer", "lazy@example.com", "ADMIN");
    }
}
