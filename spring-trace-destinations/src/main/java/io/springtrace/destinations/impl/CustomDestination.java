package io.springtrace.destinations.impl;

import io.springtrace.core.destination.LogDestination;
import io.springtrace.core.model.LogEvent;

import java.util.function.BiConsumer;

/**
 * CustomDestination allows registering a custom callback function
 * to handle log events, making it easy to plug in arbitrary targets.
 */
public class CustomDestination implements LogDestination {

    private final BiConsumer<LogEvent, String> consumer;
    private final String name;

    public CustomDestination(BiConsumer<LogEvent, String> consumer) {
        this("custom", consumer);
    }

    public CustomDestination(String name, BiConsumer<LogEvent, String> consumer) {
        this.name = name != null ? name : "custom";
        this.consumer = consumer != null ? consumer : (event, json) -> {};
    }

    @Override
    public void write(LogEvent event, String serializedJson) {
        consumer.accept(event, serializedJson);
    }

    @Override
    public String getName() {
        return name;
    }
}
