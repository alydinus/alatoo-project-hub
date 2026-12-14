package kg.alatoo.hub.db;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.exception.FlywayValidateException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class FlywayLocationSwitchTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"));

    @Test
    void devDataScriptCanRunAgainWithoutChangingData() throws IOException, SQLException {
        migrateWithDevData();
        String script = new ClassPathResource("db/dev/R__dev_data.sql").getContentAsString(StandardCharsets.UTF_8);

        try (Connection connection = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())) {
            String before = devRowCounts(connection);
            connection.createStatement().execute(script);
            assertThat(devRowCounts(connection)).isEqualTo(before);
        }
    }

    @Test
    void startsWithoutDevLocationOnTheSameDatabase() {
        migrateWithDevData();

        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .ignoreMigrationPatterns(configuredIgnorePatterns())
                .load()
                .migrate();
    }

    @Test
    void missingVersionedMigrationStillFails() throws SQLException {
        migrateWithDevData();
        try (Connection connection = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())) {
            connection.createStatement().execute("""
                    INSERT INTO flyway_schema_history
                        (installed_rank, version, description, type, script, checksum, installed_by, installed_on,
                         execution_time, success)
                    SELECT max(installed_rank) + 1, '0.5', 'removed', 'SQL', 'V0_5__removed.sql', 1, 'test', now(), 0, true
                    FROM flyway_schema_history
                    """);
            try {
                assertThatThrownBy(() -> Flyway.configure()
                        .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                        .locations("classpath:db/migration")
                        .ignoreMigrationPatterns(configuredIgnorePatterns())
                        .load()
                        .migrate())
                        .isInstanceOf(FlywayValidateException.class);
            } finally {
                connection.createStatement().execute("DELETE FROM flyway_schema_history WHERE version = '0.5'");
            }
        }
    }

    private void migrateWithDevData() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration", "classpath:db/dev")
                .load()
                .migrate();
    }

    private static String[] configuredIgnorePatterns() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        String value = yaml.getObject().getProperty("spring.flyway.ignore-migration-patterns");
        return value.split(",");
    }

    private static String devRowCounts(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(
                     "SELECT (SELECT count(*) FROM project) || ',' || (SELECT count(*) FROM project_translation) || ','"
                             + " || (SELECT count(*) FROM project_member) || ',' || (SELECT count(*) FROM project_tag) || ','"
                             + " || (SELECT count(*) FROM tag) || ',' || (SELECT count(*) FROM app_user) || ','"
                             + " || (SELECT count(*) FROM program)")) {
            rows.next();
            return rows.getString(1);
        }
    }
}
