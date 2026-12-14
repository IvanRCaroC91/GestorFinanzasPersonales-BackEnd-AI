package com.smartkash.asistente.clasificacion.adaptadores.persistencia;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntSupplier;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CuotaDeIaJdbcPostgresTest {

    private static final String FUNCION = "SUGERENCIA";
    private static final LocalDate FECHA = LocalDate.of(2026, 12, 14);
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:18").withInitScript("db/roles-de-prueba.sql");

    private static JdbcTemplate jdbc;
    private static CuotaDeIaJdbc cuota;

    @BeforeAll
    static void prepararPostgres() throws Exception {
        POSTGRES.start();
        DataSource fuente = new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        try (Connection conexion = fuente.getConnection()) {
            ScriptUtils.executeSqlScript(conexion, new ClassPathResource("db/migration/V1__uso_diario.sql"));
        }
        jdbc = new JdbcTemplate(fuente);
        cuota = new CuotaDeIaJdbc(new NamedParameterJdbcTemplate(fuente));
    }

    @AfterAll
    static void cerrarPostgres() {
        POSTGRES.stop();
    }

    @Test
    void la_reserva_atomica_concurrente_nunca_supera_el_limite_diario() throws Exception {
        UUID usuario = UUID.randomUUID();

        List<Integer> concedidas = enParalelo(24, () -> cuota.reservar(usuario, FECHA, FUNCION, 1, 7));

        assertThat(concedidas).hasSize(24).allMatch(valor -> valor == 0 || valor == 1);
        assertThat(concedidas.stream().mapToInt(Integer::intValue).sum()).isEqualTo(7);
        assertThat(contador(usuario)).isEqualTo(7);
    }

    @Test
    void lotes_concurrentes_se_reparten_la_cuota_sin_excederla() throws Exception {
        UUID usuario = UUID.randomUUID();

        List<Integer> concedidas = enParalelo(12, () -> cuota.reservar(usuario, FECHA, FUNCION, 2, 9));

        assertThat(concedidas).hasSize(12).allMatch(valor -> valor >= 0 && valor <= 2);
        assertThat(concedidas.stream().mapToInt(Integer::intValue).sum()).isEqualTo(9);
        assertThat(contador(usuario)).isEqualTo(9);
    }

    @Test
    void separa_la_cuota_por_usuario_fecha_y_funcion_y_acepta_limite_cero() {
        UUID usuario = UUID.randomUUID();
        assertThat(cuota.reservar(usuario, FECHA, FUNCION, 2, 2)).isEqualTo(2);
        assertThat(cuota.reservar(usuario, FECHA, FUNCION, 1, 2)).isZero();
        assertThat(cuota.reservar(usuario, FECHA.plusDays(1), FUNCION, 1, 2)).isEqualTo(1);
        assertThat(cuota.reservar(UUID.randomUUID(), FECHA, FUNCION, 1, 2)).isEqualTo(1);
        assertThat(cuota.reservar(usuario, FECHA, "OTRA_FUNCION", 1, 2)).isEqualTo(1);
        assertThat(cuota.reservar(UUID.randomUUID(), FECHA, FUNCION, 1, 0)).isZero();
        assertThat(contador(usuario)).isEqualTo(2);
    }

    private static int contador(UUID usuario) {
        Integer total = jdbc.queryForObject("""
                SELECT coalesce(sum(solicitudes), 0)
                FROM uso_diario
                WHERE usuario_ref = ? AND fecha = ? AND funcion = ?
                """, Integer.class, usuario, FECHA, FUNCION);
        return total == null ? 0 : total;
    }

    private static void insertarUso(UUID usuario, LocalDate fecha, String funcion, int solicitudes) {
        jdbc.update("""
                INSERT INTO uso_diario (usuario_ref, fecha, funcion, solicitudes)
                VALUES (?, ?, ?, ?)
                """, usuario, fecha, funcion, solicitudes);
    }

    @Test
    void rechaza_reservas_invalidas_sin_escribir_en_la_tabla() {
        UUID usuario = UUID.randomUUID();

        assertThatThrownBy(() -> cuota.reservar(usuario, FECHA, FUNCION, 0, 5))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> cuota.reservar(usuario, FECHA, FUNCION, 1, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(contador(usuario)).isZero();
    }

    @Test
    void tabla_tiene_solo_las_columnas_y_la_clave_compuesta_requeridas() {
        List<String> columnas = jdbc.queryForList("""
                SELECT column_name
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'uso_diario'
                ORDER BY ordinal_position
                """, String.class);

        assertThat(columnas).containsExactly("usuario_ref", "fecha", "funcion", "solicitudes");

        UUID usuario = UUID.randomUUID();
        insertarUso(usuario, FECHA, FUNCION, 1);
        assertThatThrownBy(() -> insertarUso(usuario, FECHA, FUNCION, 2))
                .isInstanceOf(DataIntegrityViolationException.class);
        insertarUso(usuario, FECHA.plusDays(1), FUNCION, 1);
        insertarUso(usuario, FECHA, "OTRA_FUNCION", 1);
        insertarUso(UUID.randomUUID(), FECHA, FUNCION, 1);
    }

    @Test
    void la_base_rechaza_un_valor_negativo_de_solicitudes() {
        assertThatThrownBy(() -> insertarUso(UUID.randomUUID(), FECHA, FUNCION, -1))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rol_de_aplicacion_recibe_unicamente_permisos_de_lectura_y_escritura() {
        List<String> permisos = jdbc.queryForList("""
                SELECT privilege_type
                FROM information_schema.role_table_grants
                WHERE grantee = 'asistente_app'
                  AND table_schema = 'public'
                  AND table_name = 'uso_diario'
                """, String.class);

        assertThat(permisos).containsExactlyInAnyOrder("SELECT", "INSERT", "UPDATE");
    }

    private static List<Integer> enParalelo(int cantidad, IntSupplier trabajo) throws Exception {
        var executor = Executors.newFixedThreadPool(cantidad);
        CountDownLatch listos = new CountDownLatch(cantidad);
        CountDownLatch inicio = new CountDownLatch(1);
        List<Future<Integer>> futuros = new ArrayList<>(cantidad);
        try {
            for (int i = 0; i < cantidad; i++) {
                futuros.add(executor.submit(() -> {
                    listos.countDown();
                    if (!inicio.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("No se liberó la barrera de concurrencia");
                    }
                    return trabajo.getAsInt();
                }));
            }
            assertThat(listos.await(10, TimeUnit.SECONDS)).isTrue();
            inicio.countDown();
            List<Integer> resultados = new ArrayList<>(cantidad);
            for (Future<Integer> futuro : futuros) {
                resultados.add(futuro.get(15, TimeUnit.SECONDS));
            }
            return resultados;
        } finally {
            inicio.countDown();
            executor.shutdownNow();
        }
    }
}
