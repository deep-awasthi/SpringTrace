package io.springtrace.destinations.impl;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import io.springtrace.core.destination.LogDestination;
import io.springtrace.core.model.LogEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;

/**
 * RabbitMQDestination publishes JSON logs to a RabbitMQ Exchange or Queue.
 */
public class RabbitMQDestination implements LogDestination {
    private static final Logger log = LoggerFactory.getLogger(RabbitMQDestination.class);

    private Connection connection;
    private Channel channel;
    private String host = "localhost";
    private int port = 5672;
    private String username = "guest";
    private String password = "guest";
    private String exchange = "spring-trace-exchange";
    private String routingKey = "log.event";
    private boolean initialized = false;

    public RabbitMQDestination() {
        // Deferred initialization or default config
    }

    public RabbitMQDestination(String host, int port, String username, String password, String exchange, String routingKey) {
        this.host = host;
        this.port = port;
        this.username = username;
        this.password = password;
        this.exchange = exchange;
        this.routingKey = routingKey;
        initRabbit();
    }

    private synchronized void initRabbit() {
        if (initialized) return;
        try {
            ConnectionFactory factory = new ConnectionFactory();
            factory.setHost(host);
            factory.setPort(port);
            factory.setUsername(username);
            factory.setPassword(password);
            
            // Non-blocking timeout config
            factory.setConnectionTimeout(3000);
            
            this.connection = factory.newConnection();
            this.channel = this.connection.createChannel();
            
            // Declare exchange (topic exchange is suitable for logs routing)
            this.channel.exchangeDeclare(exchange, "topic", true);
            this.initialized = true;
            log.info("Initialized SpringTrace RabbitMQ connection to {}:{} exchange={}", host, port, exchange);
        } catch (Exception e) {
            log.error("Failed to initialize RabbitMQ client: {}", e.getMessage());
        }
    }

    @Override
    public void write(LogEvent event, String serializedJson) {
        if (!initialized) {
            initRabbit();
        }
        if (initialized && channel != null && channel.isOpen()) {
            try {
                byte[] messageBytes = serializedJson.getBytes(StandardCharsets.UTF_8);
                channel.basicPublish(exchange, routingKey, null, messageBytes);
            } catch (Exception e) {
                log.error("Failed to publish log event to RabbitMQ: {}", e.getMessage());
            }
        }
    }

    @Override
    public String getName() {
        return "rabbitmq";
    }

    public synchronized void close() {
        try {
            if (channel != null && channel.isOpen()) {
                channel.close();
            }
            if (connection != null && connection.isOpen()) {
                connection.close();
            }
        } catch (Exception e) {
            log.error("Error closing RabbitMQ connection: {}", e.getMessage());
        }
        channel = null;
        connection = null;
        initialized = false;
    }
}
