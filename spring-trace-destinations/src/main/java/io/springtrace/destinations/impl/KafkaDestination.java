package io.springtrace.destinations.impl;

import io.springtrace.core.destination.LogDestination;
import io.springtrace.core.model.LogEvent;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Properties;

/**
 * KafkaDestination publishes JSON logs to a Apache Kafka topic.
 */
public class KafkaDestination implements LogDestination {
    private static final Logger log = LoggerFactory.getLogger(KafkaDestination.class);

    private KafkaProducer<String, String> producer;
    private String bootstrapServers = "localhost:9092";
    private String topic = "spring-trace-logs";
    private boolean initialized = false;

    public KafkaDestination() {
        // Deferred initialization or default config
    }

    public KafkaDestination(String bootstrapServers, String topic) {
        if (bootstrapServers != null && !bootstrapServers.trim().isEmpty()) {
            this.bootstrapServers = bootstrapServers;
        }
        if (topic != null && !topic.trim().isEmpty()) {
            this.topic = topic;
        }
        initProducer();
    }

    private synchronized void initProducer() {
        if (initialized) return;
        try {
            Properties props = new Properties();
            props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
            props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
            props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
            props.put(ProducerConfig.ACKS_CONFIG, "1");
            props.put(ProducerConfig.RETRIES_CONFIG, 2);
            props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 3000);
            props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 4000);
            
            // Lock-free / non-blocking producer configuration
            props.put(ProducerConfig.LINGER_MS_CONFIG, 10);
            props.put(ProducerConfig.BATCH_SIZE_CONFIG, 16384);

            this.producer = new KafkaProducer<>(props);
            this.initialized = true;
            log.info("Initialized SpringTrace KafkaProducer for bootstrapServers={} and topic={}", bootstrapServers, topic);
        } catch (Exception e) {
            log.error("Failed to initialize KafkaProducer for SpringTrace logging: {}", e.getMessage());
        }
    }

    @Override
    public void write(LogEvent event, String serializedJson) {
        if (!initialized) {
            initProducer();
        }
        if (initialized && producer != null) {
            try {
                producer.send(new ProducerRecord<>(topic, event.getTraceId(), serializedJson), (metadata, exception) -> {
                    if (exception != null) {
                        log.error("Kafka failed to write log record: {}", exception.getMessage());
                    }
                });
            } catch (Exception e) {
                log.error("Failed to submit record to Kafka: {}", e.getMessage());
            }
        }
    }

    @Override
    public String getName() {
        return "kafka";
    }

    public synchronized void close() {
        if (producer != null) {
            try {
                producer.close();
            } catch (Exception e) {
                log.error("Error closing SpringTrace KafkaProducer: {}", e.getMessage());
            }
            producer = null;
            initialized = false;
        }
    }
}
