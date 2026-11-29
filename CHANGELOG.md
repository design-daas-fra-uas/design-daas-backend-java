# Changelog

All notable changes to this project are documented in this file. The format follows [Keep a
Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/).


## [Unreleased]

### Changed

- The 22 request and response DTOs are Java records; their JSON is unchanged (new `DtoJsonContractTest`, 6 tests).
- Lombok is removed: explicit constructors, accessors and `LoggerFactory` loggers; `pom.xml` has no Lombok dependency, annotation processor or `--add-opens` flags.
- `@Data` was only used on DTOs, so there was nothing to change on the JPA entities beyond writing their accessors.

## [2.0.0] - 2026-11-18

Spring Boot backend for DESIGN DaaS that replaces the earlier PHP backend: authentication with JWT access and refresh
tokens, user, admin and user group management, desktops and desktop groups, and the permission check used by the DaaS
platform. Java 21, Spring Boot 4.1 (Spring Framework 7, Spring Security 7), PostgreSQL with Flyway, 378 tests, 95.8 % line
and 88.1 % branch coverage.