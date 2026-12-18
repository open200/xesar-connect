# Changelog

## 3.0.1 - 2026-12-18

### Fixed

- `kotlinx-serialization-json` is now an `api` dependency (`compile` scope in the POM). Its
  `@Serializable` annotations are part of the public API, also as type annotations
  (e.g. `Zone.installationPoints`). Kotlin 2.4 consumers failed with
  `Type annotation class 'kotlinx.serialization.Serializable' of the inferred type is inaccessible`
  and had to add kotlinx-serialization themselves; that workaround can now be removed.
- `kotlinx-serialization-json` is lowered from 1.13.0 to 1.11.0, the version Spring Boot 4.x
  manages. Spring's dependency management silently downgraded 1.13.0 to 1.11.0 in consumers.
