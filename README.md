# SpringTrace: Production-Grade Spring Boot Logging Starter

SpringTrace is a plug-and-play, high-performance, asynchronous, and annotation-driven logging library for Spring Boot 3.x applications. It allows developers to trace request/response payloads, HTTP metadata, and system execution with near-zero latency overhead.

---

## 🏗 System Architecture

SpringTrace uses a lock-free circular RingBuffer based on a Multi-Producer Single-Consumer (MPSC) queue pattern. High-throughput request threads write raw references into pre-allocated event objects, leaving heavy JSON serialization, masking, and transport to background threads.

### Component Diagram
```mermaid
graph TD
    Client[HTTP Client] -->|Request| Controller[Spring REST Controller]
    Controller -->|AOP Aspect| Aspect[SpringTraceAspect]
    
    subgraph SpringTrace Core Engine
        Aspect -->|Claim Sequence| RingBuffer[Lock-Free RingBuffer]
        Aspect -->|Publish Event| RingBuffer
        
        BackgroundThread[spring-trace-dispatcher] -->|Polls| RingBuffer
        BackgroundThread -->|Lazy Serialize & Mask| MaskingEngine[MaskingUtils]
        BackgroundThread -->|Publish JSON| Router[LogDestination Router]
    end
    
    Router -->|Console| Console[ConsoleDestination]
    Router -->|File| File[FileDestination]
    Router -->|Kafka| Kafka[KafkaDestination]
    Router -->|Splunk| Splunk[SplunkDestination]
    Router -->|Loki| Loki[LokiDestination]
    Router -->|Datadog| Datadog[DatadogDestination]
```

### Sequence Diagram
```mermaid
sequenceDiagram
    autonumber
    actor User as Client
    participant Controller as REST Controller
    participant Aspect as SpringTrace Aspect
    participant RingBuffer as RingBuffer Queue
    participant Dispatcher as Dispatcher Thread
    participant Dest as Log Destination
    
    User->>Controller: HTTP Request (Payload)
    activate Controller
    Controller->>Aspect: Intercept Before Method
    activate Aspect
    Aspect->>Aspect: Start Timer & Capture Context (MDC/OTEL)
    Aspect-->>Controller: Proceed Execution
    deactivate Aspect
    
    Controller->>Controller: Business Logic
    
    Controller->>Aspect: Intercept After Return / Exception
    activate Aspect
    Aspect->>Aspect: Stop Timer (Duration)
    Aspect->>RingBuffer: Claim Sequence & Populate Event (No Allocation)
    RingBuffer-->>Aspect: Acknowledge Sequence
    Aspect->>RingBuffer: Publish Sequence
    Aspect-->>Controller: Rethrow or Return Response
    deactivate Aspect
    
    Controller-->>User: HTTP Response (Payload)
    deactivate Controller
    
    Note over RingBuffer, Dispatcher: Asynchronous Processing (Lock-Free)
    
    Dispatcher->>RingBuffer: Poll next available sequence
    RingBuffer-->>Dispatcher: Reusable LogEvent
    Dispatcher->>Dispatcher: Lazy JSON Serialization & Recursive Masking
    Dispatcher->>Dest: write(LogEvent, serializedJson)
```

---

## 📦 Installation

Add the SpringTrace starter dependency to your `pom.xml`:

```xml
<dependency>
    <groupId>io.springtrace</groupId>
    <artifactId>spring-trace-starter</artifactId>
    <version>1.0.0</version>
</dependency>
```

No manual bean configuration is required. Auto-configuration activates immediately.

---

## 🚀 Quick Start (How to Use)

Follow these 4 simple steps to integrate SpringTrace in any Spring Boot 3.x application.

### Step 1: Add the Dependency
Add the starter to your project's `pom.xml`:
```xml
<dependency>
    <groupId>io.springtrace</groupId>
    <artifactId>spring-trace-starter</artifactId>
    <version>1.0.0</version>
</dependency>
```

### Step 2: Configure Logging Destination
Specify where you want to output your logs. By default, it prints to the console. You can customize this in your `application.yml` or `application.properties`:
```yaml
springtrace:
  enabled: true
  destination: console        # Output target: console, file, elk, loki, splunk, etc.
  pretty-json: true           # Format request/response JSON in console
  redact-fields:              # Automatically mask fields
    - password
    - token
    - creditCard
```

### Step 3: Annotate Your Controller or Service Methods
Annotate any method where you want request, response, and performance tracing. SpringTrace intercepts executions automatically.

* **To log everything including payloads (Request and Response bodies):**
```java
@PostMapping("/register")
@LogWithPayload(level = LogLevel.INFO)
public User createUser(@RequestBody UserRequest request) {
    return userService.register(request);
}
```

* **To log execution details, headers, and metadata, but skip the body payloads:**
```java
@GetMapping("/profile/{id}")
@LogWithoutPayload(level = LogLevel.DEBUG)
public User getUser(@PathVariable String id) {
    return userService.find(id);
}
```

### Step 4: Run Your Application and View Logs
When you invoke the `/register` endpoint, SpringTrace will output the execution details asynchronously to the Console using the aligned report format:

```text
================================================================================
Timestamp      : 2026-07-09T14:20:10Z
Service        : UserController
Method         : createUser
HTTP Method    : POST
URI            : /users/register
Status         : 201
Duration       : 18.25 ms
Thread         : http-nio-8080-exec-2
TraceId        : 4f81d2...
CorrelationId  : 98bc...
Request
{
   "username": "john_doe",
   "password": "********",
   "role": "USER"
}
Response
{
   "id": "a1b2c3d4",
   "username": "john_doe",
   "role": "USER",
   "createdAt": "2026-07-09T14:20:10.050Z"
}
================================================================================
```
> [!NOTE]  
> Any sensitive parameters (like `password`) are automatically obfuscated as `********` by the masking engine before the JSON gets serialized!

---

## 🛠 Usage & Annotations

### `@LogWithPayload`
Logs the entire request/response payloads along with HTTP status, URL, thread name, durations, trace context, and user info.

```java
@RestController
@RequestMapping("/users")
public class UserController {

    @PostMapping
    @LogWithPayload(
        level = LogLevel.INFO,
        prettyPrint = true,
        logHeaders = true,
        maxPayloadSize = 10000,
        maskSensitiveFields = true
    )
    public User createUser(@RequestBody UserRequest request) {
        return userService.register(request);
    }
}
```

### `@LogWithoutPayload`
Logs execution durations and metadata, but excludes Request and Response bodies to preserve memory or security boundaries.

```java
@GetMapping("/{id}")
@LogWithoutPayload(level = LogLevel.DEBUG, logHeaders = false)
public User getUserById(@PathVariable String id) {
    return userService.find(id);
}
```

---

## ⚙️ Configuration Reference

Configure properties in `application.yml` or `application.properties`:

```yaml
springtrace:
  enabled: true                  # Globally enable/disable logging starter
  destination: console           # console, file, elk, loki, splunk, datadog, kafka, rabbitmq, custom
  async: true                    # Run asynchronously using the lock-free queue
  pretty-json: true              # Format JSON outputs
  include-request: true          # Log HTTP request bodies
  include-response: true         # Log HTTP response bodies
  include-query-params: true     # Log query parameters
  include-path-variables: true   # Log path variables
  include-headers: false         # Log HTTP headers (disabled by default)
  max-payload-size: 10000        # Truncate payloads exceeding 10KB
  thread-pool-size: 4            # Number of background worker threads
  queue-capacity: 50000          # Bounded capacity of circular ring buffer
  slow-request-threshold-ms: 500 # Threshold to flag slow executions
  
  # Log files path
  file-path: logs/spring-trace.log

  # Sensitive fields to mask recursively
  redact-fields:
    - password
    - token
    - authorization
    - secret
    - apiKey
    - accessToken
    - refreshToken
    - creditCard
    - cvv
    - otp
    
  # Paths to completely bypass logging
  ignored-paths:
    - /actuator/**
    - /health
    - /swagger-ui/**
    - /v3/api-docs/**
```

---

## 🔌 Implementing a Custom Destination

To redirect logs to custom platforms, implement the `LogDestination` interface and declare it as a Spring Bean:

```java
@Component
public class MyCustomRegistry implements LogDestination {

    @Override
    public void write(LogEvent event, String serializedJson) {
        // Send logs to custom monitoring tool or metrics collector
    }

    @Override
    public String getName() {
        return "my-custom-destination";
    }
}
```

SpringTrace automatically auto-discovers all `LogDestination` beans and registers them.

---

## ❔ FAQ

#### Q: How does SpringTrace ensure low latency?
A: Intercepted calls execute a thread-safe atomic pointer check to claim a pre-allocated `LogEvent` in our custom circular ring buffer. There are no memory allocations or Jackson serialization blocks on the worker request threads. The processing overhead is typically under 100 microseconds.

#### Q: What happens if the background dispatcher pool fills up?
A: When the ring buffer is full, SpringTrace automatically drops new log events and increments a counter. This guarantees the application request threads never block or experience degradation.

#### Q: How does it extract User Info?
A: It reflectively inspects the classpath for Spring Security. If available, it extracts the authenticated principal name from the `SecurityContextHolder`.

---

## 🚀 Publishing to Maven Central

SpringTrace is fully pre-configured to be deployed directly to Maven Central via Sonatype OSSRH. The release profile includes standard GPG signing, Javadoc attachment, source code mapping, and auto-staging deployment settings.

### 1. Prerequisites
1. **GPG Key**: Generate a GPG key pair and distribute the public key to a keyserver (e.g., `keys.openpgp.org`).
2. **Sonatype Account**: Register at [Sonatype JIRA / Portal](https://central.sonatype.org/) and claim your namespace/groupId (`io.springtrace`).

### 2. Configure `~/.m2/settings.xml`
Add your Sonatype credentials to your local Maven configuration:

```xml
<settings>
    <servers>
        <server>
            <id>ossrh</id>
            <username>YOUR_SONATYPE_USERNAME</username>
            <password>YOUR_SONATYPE_PASSWORD</password>
        </server>
    </servers>
    <profiles>
        <profile>
            <id>gpg</id>
            <properties>
                <gpg.executable>gpg</gpg.executable>
                <gpg.passphrase>YOUR_GPG_KEY_PASSPHRASE</gpg.passphrase>
            </properties>
        </profile>
    </profiles>
    <activeProfiles>
        <activeProfile>gpg</activeProfile>
    </activeProfiles>
</settings>
```

### 3. Deploy to Maven Central
Run the standard Maven release command. Internal testing, benchmarking, and sample modules are automatically configured to skip deployment to prevent release pollution:

```bash
mvn clean deploy -P release
```

---

## 📄 License
MIT License.
