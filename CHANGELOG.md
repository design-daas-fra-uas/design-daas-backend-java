# Changelog

All notable changes to this project are documented in this file. The format follows [Keep a
Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/).


## [2.1.0]

### Changed

- No more Docker for tests: The Flyway/PostgreSQL test now runs on embedded PostgreSQL 18 instead of Testcontainers
- Count the Failed logins per account and per client address in a new login_attempts table.
- Change DTO classes to records
- Remove Lombok
- Store Tokens only as SHA-256 hashes. 

## [2.0.0] - 2026-11-18

Spring Boot backend for DESIGN DaaS that replaces the earlier PHP backend: authentication with JWT access and refresh
tokens, user, admin and user group management, desktops and desktop groups, and the permission check used by the DaaS
platform. Java 21, Spring Boot 4.1 (Spring Framework 7, Spring Security 7), PostgreSQL with Flyway, 378 tests, 95.8 % line
and 88.1 % branch coverage.