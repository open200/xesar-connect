# Changelog

## Unreleased

### Fixed

- `CreateInstallationPointMapi` had no top-level `properties`, which Xesar requires, so
  `createInstallationPointAsync` couldn't set the name or installation ID of the installation
  point. The command got `properties`, and `createInstallationPointAsync` got an overload with a
  `properties` parameter. The overload without it is deprecated and sends `"properties":null`.
- `InstallationPointCreated.nextDstTransition` and `afterNextDstTransition` were decoded as JSON
  strings, but the API documents them as objects, so decoding the whole event failed whenever one
  of them was set. **Source-breaking:** both fields are now `DstTransition?`, like the entries of
  `dstTransitions`. Both fields are deprecated, use `dstTransitions` instead.
- `SmartphoneLocked` didn't match the payload Xesar sends. It required `aggregateId`,
  `mediumIdentifier` and `hasMasterKeyAccess`, so the event couldn't be decoded.
  **Source-breaking:** the event now only has `mediumId`, as in the API. `aggregateId`,
  `installationPoints`, `mediumIdentifier`, `authorizationProfileId`, `individualAuthorizations`,
  `validityEnd`, `zones` and `hasMasterKeyAccess` are removed.
- `MediumRevoked` didn't match the payload Xesar sends. It required `aggregateId`,
  `mediumIdentifier` and `hasMasterKeyAccess`, so the event couldn't be decoded and
  `revokeSmartphoneAsync` failed. **Source-breaking:** the event now has the fields of the API:
  `id` (instead of `aggregateId`), `authorizationProfileId`, `individualAuthorizations` and the
  new `sagaId`. `installationPoints`, `mediumIdentifier`, `validityEnd`, `zones` and
  `hasMasterKeyAccess` are removed.
- `EvvaComponentRemoved` read the field `lockedMediaWithAccessId`, but Xesar sends
  `lockedMediaWithAccess`, so the list was always empty. **Source-breaking:** the property is
  renamed from `lockedMediaWithAccessId` to `lockedMediaWithAccess`.
- `EvvaComponentRemovalPrepared` expected the field `stateChangeAt`, but Xesar sends
  `stateChangedAt`, so the event couldn't be decoded and `prepareRemovalOfEvvaComponentAsync`
  failed. **Source-breaking:** the property is renamed from `stateChangeAt` to `stateChangedAt`.
- `UnassignPersonFromMediumMapi` sent the medium as `mediumId`, but Xesar expects `id`, so
  `unassignPersonFromMediumAsync` didn't work. **Source-breaking:** the property is renamed from
  `mediumId` to `id`, like in the other medium commands. The signature of
  `unassignPersonFromMediumAsync` is unchanged.

### Changed

- Enum values that a newer Xesar version sends, but this library doesn't recognize yet, no longer
  fail the whole query or event with a `ParsingException`. They are decoded as `UNRECOGNIZED` and
  a warning is logged. This also covers required fields (e.g. `IdentificationMedium.mediumState`,
  `AccessProtocolEvent.eventType`), events and lists (e.g. `TimeSerie.days`). Optional query
  fields that were coerced to `null` before are now `UNRECOGNIZED` as well.
- **Source-breaking:** all enums received from Xesar got a new `UNRECOGNIZED` entry. Exhaustive
  `when` expressions over these enums need a branch for `UNRECOGNIZED` or `else`. It's a separate
  entry from values Xesar sends itself, like `EventType.UNKNOWN`. `UNRECOGNIZED` is encoded as
  `"UNRECOGNIZED"`, so don't send it in commands.

## 3.0.1 - 2026-12-18

### Fixed

- `kotlinx-serialization-json` is now an `api` dependency (`compile` scope in the POM). Its
  `@Serializable` annotations are part of the public API, also as type annotations
  (e.g. `Zone.installationPoints`). Kotlin 2.4 consumers failed with
  `Type annotation class 'kotlinx.serialization.Serializable' of the inferred type is inaccessible`
  and had to add kotlinx-serialization themselves; that workaround can now be removed.
- `kotlinx-serialization-json` is lowered from 1.13.0 to 1.11.0, the version Spring Boot 4.x
  manages. Spring's dependency management silently downgraded 1.13.0 to 1.11.0 in consumers.
