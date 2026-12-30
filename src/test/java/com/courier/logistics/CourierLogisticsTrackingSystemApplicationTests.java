package com.courier.logistics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:mysql://localhost:3306/courier_logistics_test_db",
    "spring.datasource.username=courier_test",
    "spring.datasource.password=${COURIER_TEST_DB_PASSWORD}"
})
@ActiveProfiles("test")
class CourierLogisticsTrackingSystemApplicationTests {

    @Autowired
    private DataSource dataSource;

    @Test
    void contextLoads() {
    }

    @Test
    void verifyTestDatabaseConnection() throws SQLException {

        try (Connection connection = dataSource.getConnection()) {

            assertEquals(
                "courier_logistics_test_db",
                connection.getCatalog()
            );

            System.out.println(
                "Connected Database: " + connection.getCatalog()
            );
        }
    }
}