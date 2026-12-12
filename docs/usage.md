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

Xesar-Connect is built with Kotlin 2.1 for Java 17 and depends on `kotlinx-coroutines-core` 1.10, so
your project needs Java 17 and Kotlin 2.0 or newer. No additional Java security provider (e.g. BouncyCastle) is needed.
