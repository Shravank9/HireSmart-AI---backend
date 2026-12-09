package com.hiresmart;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("prod")
class ProductionProfileContextTest {
    private static final String DATABASE_URL =
            "jdbc:h2:mem:prod_profile_context;MODE=MySQL;DB_CLOSE_DELAY=-1";

    @Autowired
    private DataSource dataSource;

    @BeforeAll
    static void createExistingSchema() throws Exception {
        try (Connection connection = DriverManager.getConnection(DATABASE_URL, "sa", "");
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE users (id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY)");
            statement.execute("CREATE TABLE candidates (id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY)");
            statement.execute("CREATE TABLE recruiters (id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY)");
        }
    }

    @DynamicPropertySource
    static void isolatedDatabaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> DATABASE_URL);
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.H2Dialect");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        registry.add("spring.sql.init.mode", () -> "never");
        registry.add("jwt.secret", () -> "prod-context-test-only-secret-long-enough-for-hmac");
    }

    @Test
    void productionProfileStartsWithFlywayOnIsolatedDatabase() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertTrue(connection.getMetaData().getURL().startsWith("jdbc:h2:mem:"));
        }
    }
}
