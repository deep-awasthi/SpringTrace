package io.springtrace.tests;

import io.springtrace.annotations.LogLevel;
import io.springtrace.annotations.LogWithPayload;
import io.springtrace.annotations.LogWithoutPayload;
import io.springtrace.autoconfigure.SpringTraceAutoConfiguration;
import io.springtrace.core.destination.LogDestination;
import io.springtrace.core.model.LogEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = SpringTraceAspectTest.TestConfig.class, properties = {
        "springtrace.enabled=true",
        "springtrace.destination=custom",
        "springtrace.async=true",
        "springtrace.redact-fields=password,secret"
})
public class SpringTraceAspectTest {

    @Autowired
    private TestService testService;

    @Autowired
    private TestDestination testDestination;

    @BeforeEach
    public void setup() {
        testDestination.clear();
    }

    @Test
    public void testLogWithPayloadInterception() throws InterruptedException {
        testDestination.setExpectedCount(1);
        
        TestService.TestData data = new TestService.TestData("user1", "secretPassword");
        TestService.TestData response = testService.createData(data);

        assertNotNull(response);
        assertEquals("user1", response.username());

        // Wait for background worker to process log event
        boolean completed = testDestination.await(2, TimeUnit.SECONDS);
        assertTrue(completed, "Log event was not processed in time");

        List<LogEvent> events = testDestination.getEvents();
        assertEquals(1, events.size());

        LogEvent event = events.get(0);
        assertEquals("TestService", event.getClassName());
        assertEquals("createData", event.getMethodName());
        assertEquals(LogLevel.INFO, event.getLogLevel());
        assertTrue(event.isWithPayload());
        assertTrue(event.getDurationNs() > 0);

        // Verify request payload is present and password is masked
        assertNotNull(event.getRequestBody());
        String reqBody = event.getRequestBody().toString();
        assertTrue(reqBody.contains("user1"));
        assertTrue(reqBody.contains("********")); // Password masked
        assertFalse(reqBody.contains("secretPassword"));

        // Verify response payload is present and password is masked
        assertNotNull(event.getResponseBody());
        String resBody = event.getResponseBody().toString();
        assertTrue(resBody.contains("user1"));
        assertTrue(resBody.contains("********"));
        assertFalse(resBody.contains("secretPassword"));
    }

    @Test
    public void testLogWithoutPayloadInterception() throws InterruptedException {
        testDestination.setExpectedCount(1);

        String result = testService.simpleCall("param1");
        assertEquals("Hello param1", result);

        boolean completed = testDestination.await(2, TimeUnit.SECONDS);
        assertTrue(completed);

        List<LogEvent> events = testDestination.getEvents();
        assertEquals(1, events.size());

        LogEvent event = events.get(0);
        assertEquals("TestService", event.getClassName());
        assertEquals("simpleCall", event.getMethodName());
        assertFalse(event.isWithPayload());

        // Body must be null/omitted
        assertNull(event.getRequestBody());
        assertNull(event.getResponseBody());
    }

    @Test
    public void testExceptionCaptureAndRethrow() throws InterruptedException {
        testDestination.setExpectedCount(1);

        assertThrows(RuntimeException.class, () -> testService.throwError("bad payload"));

        boolean completed = testDestination.await(2, TimeUnit.SECONDS);
        assertTrue(completed);

        List<LogEvent> events = testDestination.getEvents();
        assertEquals(1, events.size());

        LogEvent event = events.get(0);
        assertEquals("TestService", event.getClassName());
        assertEquals("throwError", event.getMethodName());
        assertEquals(LogLevel.ERROR, event.getLogLevel()); // Overridden to ERROR
        assertEquals("java.lang.RuntimeException", event.getExceptionClass());
        assertEquals("bad payload", event.getExceptionMessage());
        assertNotNull(event.getStackTrace());
    }

    @org.springframework.boot.SpringBootConfiguration
    @org.springframework.boot.autoconfigure.EnableAutoConfiguration
    @Import(SpringTraceAutoConfiguration.class)
    static class TestConfig {

        @Bean
        public TestService testService() {
            return new TestService();
        }

        @Bean
        public TestDestination testDestination() {
            return new TestDestination();
        }
    }

    @Service
    static class TestService {

        record TestData(String username, String password) {}

        @LogWithPayload(level = LogLevel.INFO, maskSensitiveFields = true)
        public TestData createData(TestData data) {
            return data;
        }

        @LogWithoutPayload(level = LogLevel.DEBUG)
        public String simpleCall(String param) {
            return "Hello " + param;
        }

        @LogWithPayload
        public void throwError(String msg) {
            throw new RuntimeException(msg);
        }
    }

    static class TestDestination implements LogDestination {
        private final List<LogEvent> events = new ArrayList<>();
        private CountDownLatch latch;

        public synchronized void setExpectedCount(int count) {
            this.latch = new CountDownLatch(count);
        }

        public synchronized void clear() {
            events.clear();
            latch = null;
        }

        public boolean await(long timeout, TimeUnit unit) throws InterruptedException {
            if (latch == null) return true;
            return latch.await(timeout, unit);
        }

        public synchronized List<LogEvent> getEvents() {
            return new ArrayList<>(events);
        }

        @Override
        public synchronized void write(LogEvent event, String serializedJson) {
            // Snapshot fields because event object itself gets reset in RingBuffer reuse
            LogEvent snapshot = LogEvent.builder()
                    .className(event.getClassName())
                    .methodName(event.getMethodName())
                    .packageName(event.getPackageName())
                    .logLevel(event.getLogLevel())
                    .withPayload(event.isWithPayload())
                    .durationNs(event.getDurationNs())
                    .requestBody(event.getRequestBody())
                    .responseBody(event.getResponseBody())
                    .exceptionClass(event.getExceptionClass())
                    .exceptionMessage(event.getExceptionMessage())
                    .stackTrace(event.getStackTrace())
                    .build();
            events.add(snapshot);
            if (latch != null) {
                latch.countDown();
            }
        }

        @Override
        public String getName() {
            return "custom";
        }
    }
}
