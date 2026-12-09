package com.hiresmart;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.sql.Connection;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

class DatabaseMigrationTest {
    @Test
    void migratesExistingSchemaWithProfileAndNotificationFields() throws Exception {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:profile_migration;MODE=MySQL;DB_CLOSE_DELAY=-1");

        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE users (id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY)");
            statement.execute("CREATE TABLE candidates (id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY)");
            statement.execute("CREATE TABLE recruiters (id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY)");
        }

        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .baselineVersion("1")
                .load()
                .migrate();

        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement()) {
            assertNotNull(statement.executeQuery(
                    "SELECT achievements_json, preferred_job_roles_json, preferred_locations_json, "
                            + "expected_salary, career_interests FROM candidates"));
            assertNotNull(statement.executeQuery("SELECT company_email FROM recruiters"));
            assertNotNull(statement.executeQuery(
                    "SELECT recipient_id, type, title, message, target_path, read_at, created_at "
                            + "FROM notifications"));
        }
    }
}
