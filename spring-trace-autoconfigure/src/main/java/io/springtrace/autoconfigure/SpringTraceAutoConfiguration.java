package io.springtrace.autoconfigure;

import io.springtrace.core.destination.LogDestination;
import io.springtrace.core.queue.LogEventEngine;
import io.springtrace.destinations.impl.*;
import io.springtrace.autoconfigure.aspect.SpringTraceAspect;
import io.springtrace.autoconfigure.properties.SpringTraceProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@AutoConfiguration
@EnableConfigurationProperties(SpringTraceProperties.class)
@ConditionalOnProperty(prefix = "springtrace", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SpringTraceAutoConfiguration {
    private static final Logger log = LoggerFactory.getLogger(SpringTraceAutoConfiguration.class);

    private final SpringTraceProperties properties;
    private LogEventEngine engine;

    public SpringTraceAutoConfiguration(SpringTraceProperties properties) {
        this.properties = properties;
    }

    @Bean(destroyMethod = "stop")
    @ConditionalOnMissingBean
    public LogEventEngine logEventEngine(List<LogDestination> registeredDestinations) {
        log.info("Configuring SpringTrace LogEventEngine...");
        LogEventEngine logEngine = new LogEventEngine(properties.getQueueCapacity());
        logEngine.setThreadPoolSize(properties.getThreadPoolSize());
        logEngine.setFlushIntervalMs(properties.getFlushIntervalMs());
        logEngine.setRedactFields(properties.getRedactFields());

        // Gather all destinations from the Spring context
        List<LogDestination> activeDestinations = new ArrayList<>(registeredDestinations);
        
        // If no destinations are registered as beans, add the configured default destination
        if (activeDestinations.isEmpty()) {
            activeDestinations.add(resolveConfiguredDestination());
        }

        logEngine.setDestinations(activeDestinations);
        logEngine.start(); // Start background threads immediately
        return logEngine;
    }

    @Bean
    @ConditionalOnMissingBean
    public SpringTraceAspect springTraceAspect(LogEventEngine engine) {
        return new SpringTraceAspect(engine, properties);
    }

    // Built-in Destination Beans based on properties

    @Bean
    @ConditionalOnProperty(prefix = "springtrace", name = "destination", havingValue = "console", matchIfMissing = true)
    @ConditionalOnMissingBean(ConsoleDestination.class)
    public ConsoleDestination consoleDestination() {
        return new ConsoleDestination();
    }

    @Bean
    @ConditionalOnProperty(prefix = "springtrace", name = "destination", havingValue = "file")
    @ConditionalOnMissingBean(FileDestination.class)
    public FileDestination fileDestination() {
        return new FileDestination(properties.getFilePath());
    }

    @Bean
    @ConditionalOnProperty(prefix = "springtrace", name = "destination", havingValue = "elk")
    @ConditionalOnMissingBean(ELKDestination.class)
    public ELKDestination elkDestination() {
        return new ELKDestination(properties.getDestinationUrl());
    }

    @Bean
    @ConditionalOnProperty(prefix = "springtrace", name = "destination", havingValue = "loki")
    @ConditionalOnMissingBean(LokiDestination.class)
    public LokiDestination lokiDestination() {
        return new LokiDestination(properties.getDestinationUrl(), properties.getServiceName());
    }

    @Bean
    @ConditionalOnProperty(prefix = "springtrace", name = "destination", havingValue = "splunk")
    @ConditionalOnMissingBean(SplunkDestination.class)
    public SplunkDestination splunkDestination() {
        return new SplunkDestination(properties.getDestinationUrl(), properties.getApiToken());
    }

    @Bean
    @ConditionalOnProperty(prefix = "springtrace", name = "destination", havingValue = "datadog")
    @ConditionalOnMissingBean(DatadogDestination.class)
    public DatadogDestination datadogDestination() {
        return new DatadogDestination(properties.getDestinationUrl(), properties.getApiToken());
    }

    @Bean
    @ConditionalOnProperty(prefix = "springtrace", name = "destination", havingValue = "kafka")
    @ConditionalOnClass(name = "org.apache.kafka.clients.producer.KafkaProducer")
    @ConditionalOnMissingBean(KafkaDestination.class)
    public KafkaDestination kafkaDestination() {
        return new KafkaDestination(properties.getKafkaBootstrapServers(), properties.getKafkaTopic());
    }

    @Bean
    @ConditionalOnProperty(prefix = "springtrace", name = "destination", havingValue = "rabbitmq")
    @ConditionalOnClass(name = "com.rabbitmq.client.ConnectionFactory")
    @ConditionalOnMissingBean(RabbitMQDestination.class)
    public RabbitMQDestination rabbitMQDestination() {
        return new RabbitMQDestination(
                properties.getRabbitHost(),
                properties.getRabbitPort(),
                properties.getRabbitUsername(),
                properties.getRabbitPassword(),
                properties.getRabbitExchange(),
                properties.getRabbitRoutingKey()
        );
    }

    private LogDestination resolveConfiguredDestination() {
        String destType = properties.getDestination() != null ? properties.getDestination().trim().toLowerCase(Locale.ROOT) : "console";
        log.info("No LogDestination beans were auto-discovered. Resolving configured fallback: '{}'", destType);
        
        switch (destType) {
            case "file":
                return new FileDestination(properties.getFilePath());
            case "elk":
                return new ELKDestination(properties.getDestinationUrl());
            case "loki":
                return new LokiDestination(properties.getDestinationUrl(), properties.getServiceName());
            case "splunk":
                return new SplunkDestination(properties.getDestinationUrl(), properties.getApiToken());
            case "datadog":
                return new DatadogDestination(properties.getDestinationUrl(), properties.getApiToken());
            case "kafka":
                try {
                    return new KafkaDestination(properties.getKafkaBootstrapServers(), properties.getKafkaTopic());
                } catch (Throwable e) {
                    log.error("Could not load KafkaDestination: {}", e.getMessage());
                }
            case "rabbitmq":
                try {
                    return new RabbitMQDestination(
                            properties.getRabbitHost(), properties.getRabbitPort(),
                            properties.getRabbitUsername(), properties.getRabbitPassword(),
                            properties.getRabbitExchange(), properties.getRabbitRoutingKey()
                    );
                } catch (Throwable e) {
                    log.error("Could not load RabbitMQDestination: {}", e.getMessage());
                }
            case "console":
            default:
                return new ConsoleDestination();
        }
    }
}
