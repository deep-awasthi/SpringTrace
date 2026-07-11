package io.springtrace.destinations.impl;

import io.springtrace.core.destination.LogDestination;
import io.springtrace.core.model.LogEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;

/**
 * FileDestination writes JSON-serialized logs to a configured file path.
 */
public class FileDestination implements LogDestination {
    private static final Logger log = LoggerFactory.getLogger(FileDestination.class);

    private String filePath = "spring-trace.log";
    private BufferedWriter writer;

    public FileDestination() {
        initWriter();
    }

    public FileDestination(String filePath) {
        if (filePath != null && !filePath.trim().isEmpty()) {
            this.filePath = filePath;
        }
        initWriter();
    }

    private synchronized void initWriter() {
        try {
            if (writer != null) {
                try {
                    writer.close();
                } catch (IOException ignored) {}
            }
            this.writer = new BufferedWriter(new FileWriter(filePath, true));
        } catch (IOException e) {
            log.error("Failed to initialize SpringTrace FileDestination for path '{}': {}", filePath, e.getMessage());
        }
    }

    @Override
    public synchronized void write(LogEvent event, String serializedJson) {
        if (writer == null) {
            initWriter();
        }
        if (writer != null) {
            try {
                writer.write(serializedJson);
                writer.newLine();
                writer.flush();
            } catch (IOException e) {
                log.error("Failed to write log to file '{}': {}", filePath, e.getMessage());
                // Attempt to re-initialize writer
                initWriter();
            }
        }
    }

    @Override
    public String getName() {
        return "file";
    }

    public synchronized void close() {
        if (writer != null) {
            try {
                writer.close();
            } catch (IOException ignored) {}
            writer = null;
        }
    }
}
