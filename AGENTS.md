# Remote Executor - AI Agent Instructions

Welcome, Agent! This `AGENTS.md` file contains the essential guidelines, commands, and conventions for operating within the `remote-executor` repository. Adhere to these instructions to ensure consistency, maintainability, and code quality.

## 1. Project Overview & Tech Stack

The Remote Executor is a Java-based web service designed to manage and execute remote scripts/jobs.

**Tech Stack:**
- **Language:** Java 21
- **Framework:** Spring Boot 3.2.4 (Spring Web, Spring Scheduling)
- **Build Tool:** Maven
- **Core Libraries:** Lombok, JSch (for SSH operations)
- **Architecture:** Standard Spring Boot tiered architecture (Controllers, Services, Models)

## 2. Build, Lint, and Test Commands

As an AI agent, you should verify your code changes by running the appropriate Maven commands.

### 2.1 Building the Project
To compile the application and build the executable JAR:
```bash
# Clean and package the application (skips tests)
mvn clean package -DskipTests

# Clean and install to local Maven repository
mvn clean install
```

### 2.2 Running Tests
It is crucial to verify your changes. Use the following commands to run tests.

```bash
# Run all unit tests
mvn test

# Run a single test class (replace TestClassName with the actual class name)
mvn -Dtest=TestClassName test

# Run a single test method within a class
mvn -Dtest=TestClassName#methodName test

# Run all tests in a specific package
mvn -Dtest=com.example.remoteexecutor.controller.* test
```

### 2.3 Running the Application Locally
To start the Spring Boot application locally for manual verification:
```bash
mvn spring-boot:run
```

### 2.4 Linting & Code Quality
Currently, standard Maven compilation serves as the primary code check. Always ensure your code compiles without warnings:
```bash
mvn clean compile
```

## 3. Code Style Guidelines

Follow the existing patterns established in the repository to maintain uniformity.

### 3.1 Formatting & Syntax
- **Indentation:** Use 4 spaces for indentation. Never use tabs.
- **Braces:** Use standard Java formatting (K&R style). Opening braces `{` should be on the same line as the declaration.
- **Line Length:** Try to keep lines under 120 characters to maintain readability.
- **Blank Lines:** Use empty lines to group logically related code blocks within methods.

### 3.2 Naming Conventions
- **Classes/Interfaces:** `PascalCase` (e.g., `JobManager`, `ExecutionJob`).
- **Methods/Variables:** `camelCase` (e.g., `submitJob`, `jobId`).
- **Constants:** `UPPER_SNAKE_CASE` (e.g., `MAX_RETRY_COUNT`).
- **Packages:** lowercase (e.g., `com.example.remoteexecutor.service`).

### 3.3 Dependency Injection & Lombok
- **Constructor Injection:** Always use constructor injection for Spring components.
- **Lombok:** Use Lombok's `@RequiredArgsConstructor` on the class level to automatically generate the constructor for `final` fields.
- **Avoid `@Autowired`:** Do not use field-level `@Autowired` injection.
- **Data Models:** Use `@Builder`, `@Data`, `@Getter`, or `@Setter` where appropriate for model/DTO classes (e.g., `ExecutionJob`).

### 3.4 Imports
- **Explicit Imports:** Avoid wildcard imports (`import java.util.*;`) unless a very large number of classes from the same package are used (e.g., standard Spring Web annotations in controllers).
- **Ordering:** Standard IntelliJ/Eclipse order: Java standard library (`java.*`), extensions (`javax.*`), third-party libraries (`org.*`, `com.*`), and finally project-specific imports.

### 3.5 Error Handling
- **Exceptions:** Throw specific, meaningful exceptions (e.g., `IllegalArgumentException` for invalid inputs).
- **Controllers:** Handle expected exceptions gracefully and return appropriate HTTP status codes (e.g., `ResponseEntity.badRequest().body(...)`).
- **Avoid Swallowing Exceptions:** Never catch an exception and do nothing. At minimum, log the error.

### 3.6 Logging
- **Framework:** Use SLF4J via Lombok's `@Slf4j` annotation.
- **Placeholders:** Always use parameterized logging to avoid unnecessary string concatenation.
  - *Good:* `log.info("Job {} submitted with CPU count: {}", jobId, cpus);`
  - *Bad:* `log.info("Job " + jobId + " submitted with CPU count: " + cpus);`
- **Levels:** Use `log.debug` for tracing, `log.info` for state changes/lifecycle events, and `log.error` for exceptions.

### 3.7 Concurrency and Thread Safety
- **State Management:** The application manages in-memory state (e.g., `JobManager`). Always use thread-safe collections when sharing data across threads.
- **Collections:** Use `ConcurrentHashMap` for maps and `ConcurrentLinkedQueue` for queues.
- **Counters:** Use `AtomicInteger` or `AtomicLong` for shared counters (e.g., `currentlyUsedCpus`).
- **Asynchronous Execution:** Use `CompletableFuture` for asynchronous tasks (e.g., `remoteExecutor.execute()`). Ensure callbacks (`whenComplete`) properly handle both success and error states.

### 3.8 REST API Design
- **Annotations:** Use standard Spring Web annotations (`@RestController`, `@RequestMapping`, `@GetMapping`, `@PostMapping`).
- **Responses:** Always wrap responses in `ResponseEntity<T>` to explicitly control HTTP status codes.
- **Path Variables & Request Bodies:** Use `@PathVariable` for identifying resources and `@RequestBody` for complex input data.

## 4. Workflows & Proactiveness

- **Understand First:** Before modifying a file, read the surrounding code, especially the class imports and member variables, to grasp the context.
- **Test What You Write:** If you add a new feature or fix a bug, try to add a corresponding unit test if a test suite exists.
- **Don't Assume Libraries:** Do not introduce new dependencies in `pom.xml` unless explicitly requested by the user. Rely on existing utilities and the Java standard library.
- **Safety First:** If a requested shell command or code modification might have destructive consequences, explain the impact to the user first.

---
*By following these guidelines, you will seamlessly integrate into the Remote Executor project and provide high-quality, idiomatic Java contributions.*
