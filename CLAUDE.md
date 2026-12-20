# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working in this repository.

## Repository Purpose

**Xesar-Connect** is a Kotlin/JVM library implementing MQTT communication with the **EVVA Xesar** access control system.

It provides bidirectional communication for:

- **Commands** (grant/revoke access, update entities)
- **Events** (door status changes, access attempts, system updates)
- **Queries** (fetching data from the Xesar system)

**Compatibility**
- Targets **EVVA Xesar 3.3**
- Targets **MQTT API 1.54.0** (keep in sync with the compatibility section in the README)

**Official API documentation**
- EVVA Xesar MQTT API (AsyncAPI): https://integrations.api.xesar.evva.com
- Consult it whenever payloads, topics, query resources/filters, permissions or behavior are unclear
  (it contains all commands, events, query response schemas and a changelog).

---

## Golden Rules (Read First)

When making changes:

1. **Preserve public API stability**
    - Do not rename or restructure exported APIs unless explicitly requested.
2. **Follow existing patterns**
    - This repo has a consistent structure for commands/events/queries and extensions.
3. **Prefer small, incremental diffs**
    - Avoid sweeping refactors unless the task demands it.
4. **Do not introduce new libraries**
    - Unless explicitly requested.
5. **Keep concurrency safe**
    - This project is coroutine-based and stateful in key areas.

---

## Build & Test Commands

Builds need JDK 25 (`mise.toml`, run `mise install`); the library targets Java 17.

```bash
./gradlew build
./gradlew test
./gradlew spotlessApply
./gradlew :xesar-connect:test --tests "com.open200.xesar.connect.ClassName"
```

### Before submitting changes

Run at minimum:

```bash
./gradlew spotlessApply test
```

---

## Project Architecture

### Source Structure

```
xesar-connect/src/main/kotlin/com/open200/xesar/connect/
├── XesarConnect.kt          # Main public API (stateful connection/session)
├── Config.kt                # Configuration (MQTT, certs, API properties)
├── XesarMqttClient.kt       # Low-level MQTT protocol layer
├── Topics.kt                # MQTT topic definitions + topic builder logic
├── extension/               # Domain operations as extension functions
│   ├── XesarConnectPersonExt.kt
│   ├── XesarConnectIdentificationMediumExt.kt
│   └── ...
├── messages/
│   ├── command/             # Command payloads (*Mapi.kt suffix)
│   ├── event/               # Event payloads (*Created, *Changed, *Deleted)
│   └── query/               # Query response types
├── filters/                 # Message filtering (CommandIdFilter, TopicFilter, etc.)
└── exception/               # Custom exceptions
```

---

## Core Design Patterns

### 1) Domain operations via extension functions

All CRUD/domain operations live as extension functions on `XesarConnect`.

- One file per domain model (`Person`, `TimeProfile`, etc.)
- Naming and structure should match existing extensions

✅ Do:
- Add a new `XesarConnectXyzExt.kt` when introducing a new domain

❌ Don’t:
- Add domain operations directly into `XesarConnect.kt`

---

### 2) Message categories

This repo has three main message families:

#### Commands
- Async operations
- Use `*Mapi` suffix
- Tracked by **command ID**
- Usually return a command response type

#### Events
- Notifications from the system
- Typically:
    - `*Created`
    - `*Changed`
    - `*Deleted`

#### Queries
- Request/response for data retrieval
- Usually model a strongly typed response structure

---

### 3) Coroutines + async patterns

- All async operations use Kotlin coroutines
- Methods ending in `Async` return `Deferred<T>`
- Streaming subscriptions use `Flow<T>`

Best practices in this repo:
- Prefer structured concurrency
- Avoid `GlobalScope`
- Avoid blocking calls in suspend functions

---

### 4) MQTT topics

Topic format:

`xs3/1/[userId|ces]/[event|command]`

If changing topic behavior:
- Ensure compatibility with existing topic builders
- Add tests for parsing + topic formatting

---

## Testing

### Tooling

- **Kotest** (FunSpec style)
- **mockk** for mocking
- Integration tests: **testcontainers** with Mosquitto MQTT broker

### Conventions

- Fixtures live in:
    - `src/test/kotlin/.../util/fixture/`
- Tests marked with `@EnableTestLocally` are **not expected to run in CI**
    - Do not rely on them for core correctness

### When adding new features

Add at least one:
- Unit test for payload parsing/serialization
- Test for command tracking and response correlation (if applicable)

Tests for extension functions (commands/queries) use `util/MockedXesarConnect` (no MQTT broker)
and live in `command/` and `query/`. Only a few representative integration tests with
testcontainers remain in `it/` — don't add new ones for plain commands/queries.

---

## Code Style & Formatting

- Formatter: **ktfmt** via Spotless
- Indent: **4 spaces**
- Max line length: **100 characters**

If formatting changes appear unrelated to your task:
- Avoid touching those lines (keep diffs focused)

---

## Commit & PR Expectations

Commit message format:
- **Angular Conventional Commits**
- Include issue references when relevant:
    - `Closes: #<issue>`

---

## Key Dependencies

- MQTT: Eclipse Paho (`org.eclipse.paho.client.mqttv3`)
- Kotlin 2.4 (consumers need Kotlin 2.3+, as the library pulls in the 2.4 stdlib)
- Serialization: `kotlinx-serialization-json` (`api` dependency, `@Serializable` is part of the public API)
    - Keep it at the version Spring Boot manages (`kotlin-serialization.version`, currently 1.11.0),
      otherwise Spring consumers get it silently downgraded and may fail at runtime
- Coroutines: `kotlinx-coroutines-core` (`api` dependency, it's part of the public API)
- Logging: SLF4J API, with the lazy helpers in `utils/Logging.kt` (`log.debug { "..." }`)
    - Consumers must add an SLF4J implementation like logback for actual output
- Security: no extra provider needed, client keys are decoded as PKCS#1 or PKCS#8 with the JDK
- REST: JDK `HttpClient` for `Config.configureFromRestApi` (no extra HTTP library)

---

## Configuration Notes

Certificates can be loaded via:

```kotlin
Config.configureFromZip(pathToZip)
Config.configureFromPaths(caCertPath, clientCertPath, keyPath)
```

When modifying configuration:
- Keep API backwards compatible
- Prefer adding overloads instead of changing existing function signatures

---

## Error Handling Expectations

- Prefer domain-specific exceptions from `exception/`
- Do not swallow MQTT errors silently
- When mapping errors, preserve the original cause

---

## When Unsure

- Check the official API docs: https://integrations.api.xesar.evva.com
- Copy patterns from existing code
- Prefer **explicitness over cleverness**
- Avoid introducing new architectural styles
- If behavior is unclear, add a test that documents expectations
