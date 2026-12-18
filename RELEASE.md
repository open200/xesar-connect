# Release Guide

This document describes how to publish xesar-connect to Maven Central via Sonatype.

## Prerequisites (One-Time Setup)

### 1. Install GPG

```bash
brew install gpg
```

### 2. Import GPG Keys

Import your public and private keys, then export the secret keyring:

```bash
gpg --import public-key.asc
gpg --import private-key.asc
gpg --list-secret-keys  # note the last 8 characters of the key ID
gpg --export-secret-keys -o ~/.gnupg/secring.gpg
```

### 3. Configure Gradle Properties

Obtain the Sonatype credentials and GPG passphrase from our OpenBao instance.

Add the following to `~/.gradle/gradle.properties`:

```properties
ossrhUsername=<sonatype-username>
ossrhPassword=<sonatype-password>
signing.keyId=<last-8-chars-of-gpg-key-id>
signing.password=<gpg-passphrase>
signing.secretKeyRingFile=/Users/<you>/.gnupg/secring.gpg
```

## Release Process

`main` is protected, so a release goes through a pull request from a `release/vX.Y.Z` branch.
The examples below release `2.2.0`.

### 1. Update main and Create the Release Branch

```bash
git checkout main
git pull
git checkout -b release/v2.2.0
```

### 2. Set the Release Version

Check the current version in `gradle.properties`. It should look like this:

```properties
version=2.2.0-SNAPSHOT
```

Remove the `-SNAPSHOT` suffix to set the release version:

```properties
version=2.2.0
```

Then update the docs:

- `README.md`: set the new version (e.g. 2.2.0) in the installation instructions.
- `CHANGELOG.md`: rename the `## Unreleased` heading to the version and release date,
  e.g. `## 2.2.0 - 2026-12-18`.

### 3. Run Tests and Build the Artifact

```bash
./gradlew clean spotlessApply test --rerun prepareMavenPublish
```

This will:
- Remove old build output (`clean`). Without it, artifacts of earlier versions stay in
  `xesar-connect/build/xesar-connect-artifact/` and end up in the ZIP, and Sonatype rejects
  the upload because those versions are already published.
- Format the code
- Run all tests (`--rerun` makes sure they really run and are not taken from the build cache)
- Build, sign, and publish artifacts to `xesar-connect/build/xesar-connect-artifact/`
- Create the ZIP archive `xesar-connect/build/xesar-connect-2.2.0.zip`

Check that the ZIP contains only the new version and that every file has a `.asc` signature:

```bash
unzip -l xesar-connect/build/xesar-connect-2.2.0.zip
```

### 4. Upload to Sonatype

Manually upload `xesar-connect/build/xesar-connect-2.2.0.zip` to the
[Sonatype Central Portal](https://central.sonatype.com/) and publish it.

### 5. Commit and Tag the Release

```bash
git commit -am "release: v2.2.0"
git tag v2.2.0
```

### 6. Bump to Next Development Version

In `gradle.properties`, bump the version and add the `-SNAPSHOT` suffix back:

```properties
version=2.2.1-SNAPSHOT
```

This ensures that ongoing development builds are clearly marked as unreleased snapshots.

```bash
git commit -am "chore: bump version to 2.2.1-SNAPSHOT"
```

### 7. Push and Open the Pull Request

```bash
git push -u origin release/v2.2.0
git push origin v2.2.0
gh pr create --base main --title "release: v2.2.0"
```

Merge the pull request with a **merge commit**, not a squash merge: a squash merge would leave
the tagged commit out of `main`'s history.
