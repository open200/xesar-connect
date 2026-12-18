# Xesar-Connect usage

## Dependencies

You need the following dependencies in  your `build.gradle.kts` file.

### Xesar-Connect

The Xesar-Connect dependency.

```kotlin
dependencies {
    implementation("com.open200:xesar-connect:1.0.0")
}
```

### SLF4J API implementation

A logging framework that provides an implementation of the SLF4J API like `logback`

```kotlin
dependencies {
    implementation("ch.qos.logback:logback-classic")
}
```

### Kotlin version

Xesar-Connect is built with Kotlin 2.4 for Java 17 and pulls in the Kotlin 2.4 standard library, so your
project needs Java 17 and Kotlin 2.3 or newer. No additional Java security provider (e.g. BouncyCastle) is
needed.

`kotlinx-coroutines-core` 1.11 and `kotlinx-serialization-json` 1.11 are `api` dependencies, as their types
(`Deferred`, `Flow`, `@Serializable`) are part of the public API. You don't need to declare them yourself.
`kotlinx-serialization-json` is kept at 1.11, the version Spring Boot 4.x manages, so Spring's dependency
management does not downgrade it below the version Xesar-Connect is compiled against.
