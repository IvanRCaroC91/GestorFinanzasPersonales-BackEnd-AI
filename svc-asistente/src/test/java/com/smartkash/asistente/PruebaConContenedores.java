package com.smartkash.asistente;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Base de pruebas de integración que comparten un PostgreSQL desechable y sus migraciones. */
public abstract class PruebaConContenedores {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18")
            .withDatabaseName("asistente")
            .withInitScript("db/roles-de-prueba.sql");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void configurarBaseDeDatos(DynamicPropertyRegistry propiedades) {
        propiedades.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        propiedades.add("spring.datasource.username", POSTGRES::getUsername);
        propiedades.add("spring.datasource.password", POSTGRES::getPassword);
        propiedades.add("spring.flyway.user", POSTGRES::getUsername);
        propiedades.add("spring.flyway.password", POSTGRES::getPassword);
    }
}
