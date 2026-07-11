package io.springtrace.core.destination;

import io.springtrace.core.model.LogEvent;

/**
 * Strategy interface representing a log publishing target.
 * Concrete implementations define where and how logs are dispatched (Console, File, ELK, Splunk, etc.).
 */
public interface LogDestination {
    /**
     * Writes the log event to the destination.
     * 
     * @param event          the raw LogEvent containing structured metadata
     * @param serializedJson the pre-serialized, masked JSON representation of the LogEvent
     */
    void write(LogEvent event, String serializedJson);

    /**
     * Returns the unique name of this destination.
     */
    String getName();
}
