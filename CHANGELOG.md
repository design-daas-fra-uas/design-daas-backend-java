# Changelog

All notable changes to this project are documented in this file. The format follows [Keep a
Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/).


## [Unreleased]

### Changed

- The test that runs the Flyway migrations on PostgreSQL no longer needs Docker: it starts PostgreSQL 18 from downloaded binaries (`io.zonky.test:embedded-postgres`) as the user who runs the tests, so `mvn verify` has no skipped test. Testcontainers is removed. A second test upgrades a version-3 database with an existing refresh token and checks that V4 hashes it in place.
- Refresh tokens are stored as SHA-256 only (migration `V4`, existing tokens are hashed in place, so clients keep working). Every token belongs to a login family: a token that was already rotated and is used again revokes the whole family. A repeat within 10 seconds of the rotation (two tabs refreshing at once) is only rejected.
- The failed-login counter is per account **and client address** in a new table `login_attempts` (migration `V5`, the `users` columns `failed_login_attempts` and `locked_until` are dropped). The counter is one SQL statement, so parallel attempts are all counted, and typing wrong passwords for an account from one address no longer locks the owner out from another. Unknown e-mails are counted the same way. Tests: reuse, family, per-address lock, parallel failures.
- The 22 request and response DTOs are Java records; their JSON is unchanged (new `DtoJsonContractTest`, 6 tests).
- Lombok is removed: explicit constructors, accessors and `LoggerFactory` loggers; `pom.xml` has no Lombok dependency, annotation processor or `--add-opens` flags.
- `@Data` was only used on DTOs, so there was nothing to change on the JPA entities beyond writing their accessors.

## [2.0.0] - 2026-11-18

Spring Boot backend for DESIGN DaaS that replaces the earlier PHP backend: authentication with JWT access and refresh
tokens, user, admin and user group management, desktops and desktop groups, and the permission check used by the DaaS
platform. Java 21, Spring Boot 4.1 (Spring Framework 7, Spring Security 7), PostgreSQL with Flyway, 378 tests, 95.8 % line
and 88.1 % branch coverage.