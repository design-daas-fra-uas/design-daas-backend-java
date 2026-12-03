package de.frauas.design.backend.integration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import de.frauas.design.backend.auth.service.TokenHasher;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.AfterAll;

import java.io.IOException;
import java.util.Arrays;
import java.util.Comparator;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the real Flyway migrations against PostgreSQL, as in production, and lets Hibernate
 * validate the entities against the resulting schema ({@code ddl-auto: validate}).
 *
 * <p>The other tests use H2 with a schema generated from the entities, so a broken
 * migration would only show up here. PostgreSQL is started from downloaded binaries as the user
 * who runs the tests, so neither Docker nor a database server is needed.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Flyway migrations on PostgreSQL")
class FlywayPostgresIntegrationTest {

    static EmbeddedPostgres postgres;

    /** Starts PostgreSQL before the Spring context, which needs its address. */
    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) throws IOException {
        if (postgres == null) {
            postgres = EmbeddedPostgres.start();
        }
        registry.add("spring.datasource.url", () -> postgres.getJdbcUrl("postgres", "postgres"));
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @AfterAll
    static void stopPostgres() throws IOException {
        if (postgres != null) {
            postgres.close();
        }
    }

    @Autowired
    Flyway flyway;

    @Test
    @DisplayName("applies every migration and the entities match the schema")
    void migrationsApplyAndSchemaValidates() throws IOException {
        var applied = flyway.info().applied();

        assertThat(applied).isNotEmpty();
        assertThat(applied[applied.length - 1].getVersion()).isEqualTo(latestMigrationVersion());
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    @DisplayName("an existing database is upgraded: tokens are hashed in place and get a family")
    void upgradeKeepsExistingRefreshTokens() throws Exception {
        try (var admin = postgres.getPostgresDatabase().getConnection();
                var statement = admin.createStatement()) {
            statement.execute("CREATE DATABASE upgrade_test");
        }
        var dataSource = postgres.getDatabase("postgres", "upgrade_test");

        // The schema as the last release left it (version 3), with a login and its refresh token
        Flyway.configure().dataSource(dataSource).target("3").load().migrate();
        String token = "a".repeat(64);
        try (var connection = dataSource.getConnection();
                var statement = connection.createStatement()) {
            statement.execute("INSERT INTO users (role, name, email, password, enabled) "
                    + "VALUES ('user', 'U', 'u@example.com', 'hash', true)");
            statement.execute("INSERT INTO refresh_tokens (token_value, user_id, scope, created_at, expires_at) "
                    + "SELECT '" + token + "', id, 'user', now(), now() + interval '30 days' FROM users");
        }

        Flyway.configure().dataSource(dataSource).load().migrate();

        try (var connection = dataSource.getConnection();
                var statement = connection.createStatement()) {
            var row = statement.executeQuery("SELECT token_hash, family_id FROM refresh_tokens");
            assertThat(row.next()).isTrue();
            // the same hash the application computes for the token the client still holds
            assertThat(row.getString("token_hash")).isEqualTo(TokenHasher.sha256(token));
            assertThat(row.getString("family_id")).isNotBlank();
            var columns = statement.executeQuery("SELECT column_name FROM information_schema.columns "
                    + "WHERE table_name = 'users' AND column_name IN ('failed_login_attempts', 'locked_until')");
            assertThat(columns.next()).isFalse();
        }
    }

    /**
     * Highest version among the scripts in {@code db/migration}, so the test does not need
     * to change when a new migration is added.
     */
    private static MigrationVersion latestMigrationVersion() throws IOException {
        Resource[] scripts = new PathMatchingResourcePatternResolver()
                .getResources("classpath:db/migration/V*__*.sql");
        return Arrays.stream(scripts)
                .map(Resource::getFilename)
                .map(name -> MigrationVersion.fromVersion(name.substring(1, name.indexOf("__"))))
                .max(Comparator.naturalOrder())
                .orElseThrow();
    }
}
