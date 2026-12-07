package com.smartkash.finanzas;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Comprueba que las migraciones dejan la base de datos de finanzas como se espera y que es la
 * propia base de datos, no solo el código Java, la que hace cumplir las reglas de las cuentas.
 *
 * <p>Qué hace: usa el PostgreSQL real y desechable que comparten las pruebas, levanta el servicio
 * contra él y deja que Flyway aplique los archivos SQL de {@code db/migration}. Después inserta
 * filas directamente con SQL, sin pasar por el código del servicio, y mira si la base las acepta
 * o las rechaza.</p>
 *
 * <p>Por qué probar la base y no solo el código: el código podrá validar estas reglas antes de
 * guardar, pero dos peticiones que lleguen a la vez pueden pasar las dos la validación. La
 * restricción de la base es la última barrera y la única que no tiene esa carrera.</p>
 *
 * <p>Cómo se mantienen independientes las pruebas: cada una crea sus propios usuarios con
 * identificadores al azar ({@link UUID#randomUUID()}). Así lo que deja una prueba en la base
 * compartida nunca choca con lo que hace otra, se ejecuten en el orden que sea.</p>
 *
 * <p>Necesita Docker abierto. Si Docker no está disponible, la prueba falla al arrancar.</p>
 */
@SpringBootTest
class MigracionesTest extends PruebaConContenedores {

    /** Rol con el que se conecta la aplicación; lo crea el script de roles de prueba. */
    private static final String ROL_APLICACION = "finanzas_app";

    /** Todos los permisos que PostgreSQL 18 puede conceder sobre una tabla. */
    private static final List<String> PERMISOS_DE_TABLA = List.of(
            "SELECT", "INSERT", "UPDATE", "DELETE", "TRUNCATE", "REFERENCES", "TRIGGER", "MAINTAIN");

    /*
     * JdbcTemplate es la herramienta de Spring para lanzar SQL a mano. Se conecta con el usuario
     * administrador del contenedor, que puede escribir en cualquier tabla: lo que se prueba aquí
     * son las restricciones de la tabla, no los permisos del rol de la aplicación.
     */
    @Autowired
    private JdbcTemplate jdbc;

    /** La primera migración debe crear la tabla de cuentas en el esquema público. */
    @Test
    void crea_la_tabla_de_cuentas() {
        Integer tablas = jdbc.queryForObject(
                """
                SELECT count(*) FROM information_schema.tables
                WHERE table_schema = 'public' AND table_name = 'cuentas'
                """,
                Integer.class);

        assertThat(tablas).isEqualTo(1);
    }

    /**
     * Una cuenta solo puede ser de uno de los tipos conocidos (efectivo, ahorros, corriente o
     * billetera). Se usa un tipo corto a propósito, para que el rechazo venga de la lista de tipos
     * y no del largo máximo de la columna.
     */
    @Test
    void rechaza_un_tipo_de_cuenta_desconocido() {
        UUID usuario = UUID.randomUUID();

        assertThatThrownBy(() -> insertarCuenta(usuario, "CRIPTO", "Monedero digital", false))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("cuentas_tipo_check");
    }

    /**
     * Un usuario no puede tener dos cuentas con el mismo nombre, aunque solo cambien las
     * mayúsculas: "Nómina" y "NÓMINA" serían la misma cuenta a ojos de la persona.
     */
    @Test
    void rechaza_dos_cuentas_del_mismo_usuario_con_el_mismo_nombre_sin_importar_mayusculas() {
        UUID usuario = UUID.randomUUID();
        insertarCuenta(usuario, "AHORROS", "Nómina", false);

        assertThatThrownBy(() -> insertarCuenta(usuario, "CORRIENTE", "NÓMINA", false))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ix_cuentas_nombre");
    }

    /**
     * La regla del nombre es por usuario: dos personas distintas pueden llamar igual a sus
     * cuentas sin estorbarse.
     */
    @Test
    void permite_el_mismo_nombre_a_usuarios_distintos() {
        UUID primerUsuario = UUID.randomUUID();
        UUID segundoUsuario = UUID.randomUUID();

        insertarCuenta(primerUsuario, "EFECTIVO", "Cartera", false);
        insertarCuenta(segundoUsuario, "EFECTIVO", "Cartera", false);

        Integer cuentas = jdbc.queryForObject(
                "SELECT count(*) FROM cuentas WHERE usuario_ref IN (?, ?) AND nombre = 'Cartera'",
                Integer.class, primerUsuario, segundoUsuario);
        assertThat(cuentas).isEqualTo(2);
    }

    /**
     * Cada usuario tiene como mucho una cuenta predeterminada, la que se le sugiere al registrar un
     * movimiento. Si hubiera dos, el servicio no sabría cuál proponer.
     */
    @Test
    void rechaza_dos_cuentas_predeterminadas_del_mismo_usuario() {
        UUID usuario = UUID.randomUUID();
        insertarCuenta(usuario, "CORRIENTE", "Banco principal", true);

        assertThatThrownBy(() -> insertarCuenta(usuario, "AHORROS", "Banco secundario", true))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ix_cuentas_predeterminada");
    }

    /**
     * Principio de mínimo privilegio: el rol de la aplicación puede leer, crear, modificar y borrar
     * cuentas, y nada más. No puede vaciar la tabla de golpe ({@code TRUNCATE}), ni colgarle
     * disparadores, ni darle mantenimiento; eso queda para quien aplica las migraciones.
     *
     * <p>Funciona aunque el rol de pruebas no pueda iniciar sesión: {@code has_table_privilege}
     * no se conecta como ese rol, solo consulta los permisos que tiene concedidos, ya sea
     * directamente o a través de {@code PUBLIC}.</p>
     */
    @Test
    void la_aplicacion_tiene_exactamente_los_permisos_de_datos_sobre_las_cuentas() {
        assertThat(permisosConcedidos("cuentas"))
                .containsExactlyInAnyOrder("SELECT", "INSERT", "UPDATE", "DELETE");
    }

    /**
     * El historial de migraciones es la tabla donde Flyway anota qué archivos ya aplicó. El rol de
     * la aplicación no debe poder leerla ni cambiarla: si pudiera, un fallo o un ataque en el
     * servicio podría hacer que una migración se repita o se dé por aplicada sin estarlo.
     */
    @Test
    void la_aplicacion_no_tiene_permisos_sobre_el_historial_de_migraciones() {
        assertThat(permisosConcedidos("flyway_schema_history")).isEmpty();
    }

    // ---------- Categorías ----------

    /** La migración de categorías crea su tabla y la del registro de siembra. */
    @Test
    void crea_las_tablas_de_categorias_y_de_siembra() {
        assertThat(existeTabla("categorias")).isTrue();
        assertThat(existeTabla("usuarios_sembrados")).isTrue();
    }

    /** Una categoría solo puede ser de ingreso o de gasto. */
    @Test
    void rechaza_un_tipo_de_categoria_desconocido() {
        assertThatThrownBy(() -> insertarCategoria(UUID.randomUUID(), "AHORRO", "Fondo"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_categorias_tipo");
    }

    /**
     * El nombre no se repite dentro del mismo tipo para el mismo usuario, sin importar
     * mayúsculas; en otro tipo o para otro usuario sí se permite.
     */
    @Test
    void rechaza_un_nombre_de_categoria_repetido_en_el_mismo_tipo() {
        UUID usuario = UUID.randomUUID();
        insertarCategoria(usuario, "GASTO", "Viajes");

        assertThatThrownBy(() -> insertarCategoria(usuario, "GASTO", "VIAJES"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("idx_categorias_nombre");
        insertarCategoria(usuario, "INGRESO", "Viajes");
        insertarCategoria(UUID.randomUUID(), "GASTO", "Viajes");
    }

    /** Un usuario solo puede quedar registrado una vez como sembrado. */
    @Test
    void rechaza_registrar_dos_veces_la_siembra_del_mismo_usuario() {
        UUID usuario = UUID.randomUUID();
        jdbc.update("INSERT INTO usuarios_sembrados (usuario_ref) VALUES (?)", usuario);

        assertThatThrownBy(() -> jdbc.update("INSERT INTO usuarios_sembrados (usuario_ref) VALUES (?)", usuario))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("pk_usuarios_sembrados");
    }

    /** El color es opcional; si llega, debe tener la forma #RRGGBB. */
    @Test
    void rechaza_un_color_de_categoria_que_no_es_rrggbb() {
        UUID usuario = UUID.randomUUID();
        UUID sinColor = insertarCategoria(usuario, "GASTO", "Sin color");
        jdbc.update("UPDATE categorias SET color = '#a1B2c3' WHERE id = ?", sinColor);

        assertThatThrownBy(() -> jdbc.update("UPDATE categorias SET color = 'rojo' WHERE id = ?", sinColor))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_categorias_color");
    }

    /** El ícono es opcional; si llega, es un código de 1 a 30 letras, números, guiones o guiones bajos. */
    @Test
    void rechaza_un_icono_de_categoria_con_caracteres_no_admitidos() {
        UUID categoria = insertarCategoria(UUID.randomUUID(), "GASTO", "Mascotas");
        jdbc.update("UPDATE categorias SET icono = 'dog_house-2' WHERE id = ?", categoria);

        assertThatThrownBy(() -> jdbc.update("UPDATE categorias SET icono = '<b>perro</b>' WHERE id = ?", categoria))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_categorias_icono");
        assertThatThrownBy(() -> jdbc.update("UPDATE categorias SET icono = '' WHERE id = ?", categoria))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_categorias_icono");
    }

    @Test
    void la_aplicacion_tiene_exactamente_los_permisos_de_datos_sobre_las_categorias() {
        assertThat(permisosConcedidos("categorias"))
                .containsExactlyInAnyOrder("SELECT", "INSERT", "UPDATE", "DELETE");
    }

    /** El registro de siembra no se modifica: solo se consulta, se inserta o se borra. */
    @Test
    void la_aplicacion_no_puede_modificar_el_registro_de_siembra() {
        assertThat(permisosConcedidos("usuarios_sembrados"))
                .containsExactlyInAnyOrder("SELECT", "INSERT", "DELETE");
    }

    // ---------- Presupuestos ----------

    @Test
    void crea_la_tabla_de_presupuestos() {
        assertThat(existeTabla("presupuestos")).isTrue();
    }

    /** Un solo presupuesto por usuario, categoría y mes. */
    @Test
    void rechaza_dos_presupuestos_de_la_misma_categoria_y_mes() {
        UUID usuario = UUID.randomUUID();
        UUID categoria = insertarCategoria(usuario, "GASTO", "Mercado");
        insertarPresupuesto(usuario, categoria, LocalDate.of(2026, 12, 1), "100");

        assertThatThrownBy(() -> insertarPresupuesto(usuario, categoria, LocalDate.of(2026, 12, 1), "200"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_presupuestos_categoria_mes");
        insertarPresupuesto(usuario, categoria, LocalDate.of(2027, 1, 1), "100");
    }

    @Test
    void rechaza_un_limite_que_no_es_positivo() {
        UUID usuario = UUID.randomUUID();
        UUID categoria = insertarCategoria(usuario, "GASTO", "Mercado");

        assertThatThrownBy(() -> insertarPresupuesto(usuario, categoria, LocalDate.of(2026, 12, 1), "0"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_presupuestos_limite");
    }

    /** El mes se guarda siempre como el primer día. */
    @Test
    void rechaza_un_mes_que_no_empieza_el_dia_uno() {
        UUID usuario = UUID.randomUUID();
        UUID categoria = insertarCategoria(usuario, "GASTO", "Mercado");

        assertThatThrownBy(() -> insertarPresupuesto(usuario, categoria, LocalDate.of(2026, 12, 15), "100"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_presupuestos_mes");
    }

    @Test
    void rechaza_un_presupuesto_de_una_categoria_inexistente() {
        assertThatThrownBy(() -> insertarPresupuesto(
                UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 12, 1), "100"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_presupuestos_categoria");
    }

    @Test
    void la_aplicacion_tiene_exactamente_los_permisos_de_datos_sobre_los_presupuestos() {
        assertThat(permisosConcedidos("presupuestos"))
                .containsExactlyInAnyOrder("SELECT", "INSERT", "UPDATE", "DELETE");
    }

    // ---------- Comercios y movimientos ----------

    @Test
    void crea_las_tablas_de_comercios_movimientos_y_lineas() {
        assertThat(existeTabla("comercios")).isTrue();
        assertThat(existeTabla("movimientos")).isTrue();
        assertThat(existeTabla("lineas_movimiento")).isTrue();
    }

    /** El nombre del comercio no se repite para el mismo usuario, sin importar mayúsculas. */
    @Test
    void rechaza_un_comercio_repetido_del_mismo_usuario() {
        UUID usuario = UUID.randomUUID();
        UUID categoria = insertarCategoria(usuario, "GASTO", "Mercado");
        insertarComercio(usuario, "Éxito", categoria);

        assertThatThrownBy(() -> insertarComercio(usuario, "ÉXITO", categoria))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_comercios_nombre");
        insertarComercio(UUID.randomUUID(), "Éxito", categoria);
    }

    /** Un ingreso lleva categoría; un gasto no la lleva en la cabecera (va en sus líneas). */
    @Test
    void el_ingreso_exige_categoria_y_el_gasto_no_la_admite() {
        UUID usuario = UUID.randomUUID();
        UUID categoria = insertarCategoria(usuario, "INGRESO", "Salario");
        UUID comercio = insertarComercio(usuario, "Éxito", insertarCategoria(usuario, "GASTO", "Mercado"));

        assertThatThrownBy(() -> insertarMovimiento(usuario, "INGRESO", null, null, "10"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_movimientos_categoria");
        assertThatThrownBy(() -> insertarMovimiento(usuario, "GASTO", categoria, comercio, "10"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_movimientos_categoria");
        assertThatThrownBy(() -> insertarMovimiento(usuario, "INGRESO", categoria, comercio, "10"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_movimientos_comercio");
    }

    @Test
    void rechaza_importes_y_tipos_fuera_de_las_reglas() {
        UUID usuario = UUID.randomUUID();
        UUID categoria = insertarCategoria(usuario, "INGRESO", "Salario");

        assertThatThrownBy(() -> insertarMovimiento(usuario, "INGRESO", categoria, null, "0"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_movimientos_importe");
        assertThatThrownBy(() -> insertarMovimiento(usuario, "TRASPASO", null, null, "10"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_movimientos_tipo");
    }

    /** Las líneas se numeran sin repetir dentro del gasto y se borran con él. */
    @Test
    void las_lineas_no_repiten_numero_y_se_borran_con_su_gasto() {
        UUID usuario = UUID.randomUUID();
        UUID mercado = insertarCategoria(usuario, "GASTO", "Mercado");
        UUID gasto = insertarMovimiento(usuario, "GASTO", null, insertarComercio(usuario, "Éxito", mercado), "10");
        insertarLinea(usuario, gasto, 1, "10", mercado);

        assertThatThrownBy(() -> insertarLinea(usuario, gasto, 1, "5", mercado))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_lineas_movimiento_numero");
        assertThatThrownBy(() -> insertarLinea(usuario, gasto, 2, "0", mercado))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_lineas_movimiento_valor_total");

        jdbc.update("DELETE FROM movimientos WHERE id = ?", gasto);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM lineas_movimiento WHERE movimiento_id = ?",
                Integer.class, gasto)).isZero();
    }

    /** Una categoría usada por un comercio no se puede borrar. */
    @Test
    void no_se_puede_borrar_una_categoria_en_uso() {
        UUID usuario = UUID.randomUUID();
        UUID mercado = insertarCategoria(usuario, "GASTO", "Mercado");
        insertarComercio(usuario, "Éxito", mercado);

        assertThatThrownBy(() -> jdbc.update("DELETE FROM categorias WHERE id = ?", mercado))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_comercios_categoria");
    }

    @Test
    void la_aplicacion_tiene_exactamente_los_permisos_de_datos_sobre_comercios_movimientos_y_lineas() {
        for (String tabla : List.of("comercios", "movimientos", "lineas_movimiento")) {
            assertThat(permisosConcedidos(tabla)).as(tabla)
                    .containsExactlyInAnyOrder("SELECT", "INSERT", "UPDATE", "DELETE");
        }
    }

    // ---------- Metas de ahorro e idempotencia ----------

    @Test
    void crea_las_tablas_de_metas_aportes_e_idempotencia() {
        assertThat(existeTabla("metas")).isTrue();
        assertThat(existeTabla("aportes_meta")).isTrue();
        assertThat(existeTabla("idempotencia")).isTrue();
    }

    /** El objetivo es positivo y el estado, uno de los cuatro conocidos. */
    @Test
    void rechaza_una_meta_con_objetivo_no_positivo_o_estado_desconocido() {
        assertThatThrownBy(() -> insertarMeta(UUID.randomUUID(), "0", "ACTIVA"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_metas_objetivo");
        assertThatThrownBy(() -> insertarMeta(UUID.randomUUID(), "100", "PAUSADA"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_metas_estado");
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO metas (id, usuario_ref, nombre, objetivo, fecha_objetivo) VALUES (?, ?, '  ', 100, ?)",
                UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2027, 1, 1)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_metas_nombre");
    }

    /** Un aporte es de un tipo conocido, con importe positivo, y se borra con su meta. */
    @Test
    void los_aportes_validan_tipo_e_importe_y_se_borran_con_su_meta() {
        UUID usuario = UUID.randomUUID();
        UUID meta = insertarMeta(usuario, "100", "ACTIVA");
        insertarAporte(usuario, meta, "APORTE", "10");

        assertThatThrownBy(() -> insertarAporte(usuario, meta, "REGALO", "10"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_aportes_meta_tipo");
        assertThatThrownBy(() -> insertarAporte(usuario, meta, "RETIRO", "0"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_aportes_meta_importe");

        jdbc.update("DELETE FROM metas WHERE id = ?", meta);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM aportes_meta WHERE meta_id = ?", Integer.class, meta))
                .isZero();
    }

    /** Una clave de idempotencia se guarda una sola vez por operación protegida. */
    @Test
    void rechaza_repetir_una_clave_de_idempotencia_en_la_misma_operacion() {
        String ambito = "prueba:" + UUID.randomUUID();
        insertarClave(ambito, "clave");

        assertThatThrownBy(() -> insertarClave(ambito, "clave"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("pk_idempotencia");
        insertarClave("otra:" + UUID.randomUUID(), "clave");
    }

    @Test
    void la_aplicacion_tiene_exactamente_los_permisos_de_datos_sobre_las_metas() {
        assertThat(permisosConcedidos("metas")).containsExactlyInAnyOrder("SELECT", "INSERT", "UPDATE", "DELETE");
    }

    /** Aportes y claves de idempotencia no se modifican: solo se consultan, se insertan o se borran. */
    @Test
    void la_aplicacion_no_puede_modificar_aportes_ni_claves_de_idempotencia() {
        for (String tabla : List.of("aportes_meta", "idempotencia")) {
            assertThat(permisosConcedidos(tabla)).as(tabla).containsExactlyInAnyOrder("SELECT", "INSERT", "DELETE");
        }
    }

    // ---------- Uso de la IA ----------

    /** La migración de la cuota de IA crea su tabla. */
    @Test
    void crea_la_tabla_de_uso_de_la_ia() {
        assertThat(existeTabla("uso_ia")).isTrue();
    }

    /** Hay un solo contador por usuario y día: así el incremento atómico tiene una fila sobre la que actuar. */
    @Test
    void rechaza_dos_contadores_del_mismo_usuario_y_dia() {
        UUID usuario = UUID.randomUUID();
        LocalDate dia = LocalDate.of(2026, 12, 7);
        insertarUsoDeIa(usuario, dia, 1);

        assertThatThrownBy(() -> insertarUsoDeIa(usuario, dia, 2))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("pk_uso_ia");
        insertarUsoDeIa(usuario, dia.plusDays(1), 1);
        insertarUsoDeIa(UUID.randomUUID(), dia, 1);
    }

    /** El contador nunca es negativo. */
    @Test
    void rechaza_un_contador_negativo() {
        assertThatThrownBy(() -> insertarUsoDeIa(UUID.randomUUID(), LocalDate.of(2026, 12, 7), -1))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_uso_ia_contador");
    }

    /** La aplicación crea e incrementa contadores, pero no los borra. */
    @Test
    void la_aplicacion_puede_leer_crear_e_incrementar_el_uso_de_la_ia_pero_no_borrarlo() {
        assertThat(permisosConcedidos("uso_ia")).containsExactlyInAnyOrder("SELECT", "INSERT", "UPDATE");
    }

    private void insertarUsoDeIa(UUID usuario, LocalDate dia, int contador) {
        jdbc.update("INSERT INTO uso_ia (usuario_ref, dia, contador) VALUES (?, ?, ?)", usuario, dia, contador);
    }

    private UUID insertarMeta(UUID usuario, String objetivo, String estado) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO metas (id, usuario_ref, nombre, objetivo, fecha_objetivo, estado)
                VALUES (?, ?, 'Viaje', ?, ?, ?)
                """, id, usuario, new BigDecimal(objetivo), LocalDate.of(2027, 1, 1), estado);
        return id;
    }

    private void insertarAporte(UUID usuario, UUID meta, String tipo, String importe) {
        jdbc.update("""
                INSERT INTO aportes_meta (id, meta_id, usuario_ref, tipo, importe, fecha)
                VALUES (?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), meta, usuario, tipo, new BigDecimal(importe), LocalDate.of(2026, 12, 1));
    }

    private void insertarClave(String ambito, String clave) {
        jdbc.update("""
                INSERT INTO idempotencia (ambito, clave, usuario_ref, hash_solicitud, codigo_respuesta)
                VALUES (?, ?, ?, ?, 201)
                """, ambito, clave, UUID.randomUUID(), "a".repeat(64));
    }

    private UUID insertarComercio(UUID usuario, String nombre, UUID categoria) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO comercios (id, usuario_ref, nombre, categoria_id) VALUES (?, ?, ?, ?)",
                id, usuario, nombre, categoria);
        return id;
    }

    private UUID insertarMovimiento(UUID usuario, String tipo, UUID categoria, UUID comercio, String importe) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO movimientos (id, usuario_ref, tipo, categoria_id, comercio_id, importe, fecha, descripcion)
                VALUES (?, ?, ?, ?, ?, ?, ?, 'Prueba')
                """, id, usuario, tipo, categoria, comercio, new BigDecimal(importe), LocalDate.of(2026, 12, 1));
        return id;
    }

    private void insertarLinea(UUID usuario, UUID movimiento, int numero, String valor, UUID categoria) {
        jdbc.update("""
                INSERT INTO lineas_movimiento (id, usuario_ref, movimiento_id, numero, descripcion, valor_total, categoria_id)
                VALUES (?, ?, ?, ?, 'Producto', ?, ?)
                """, UUID.randomUUID(), usuario, movimiento, numero, new BigDecimal(valor), categoria);
    }

    private boolean existeTabla(String tabla) {
        Integer tablas = jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public' AND table_name = ?",
                Integer.class, tabla);
        return tablas != null && tablas == 1;
    }

    private UUID insertarCategoria(UUID usuario, String tipo, String nombre) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO categorias (id, usuario_ref, tipo, nombre) VALUES (?, ?, ?, ?)",
                id, usuario, tipo, nombre);
        return id;
    }

    private void insertarPresupuesto(UUID usuario, UUID categoria, LocalDate mes, String limite) {
        jdbc.update("INSERT INTO presupuestos (id, usuario_ref, categoria_id, mes, limite) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID(), usuario, categoria, mes, new BigDecimal(limite));
    }

    /**
     * Pregunta a PostgreSQL, permiso por permiso, cuáles tiene el rol de la aplicación sobre una
     * tabla.
     *
     * @param tabla nombre de la tabla en el esquema público
     * @return los permisos concedidos, con el nombre que usa PostgreSQL (por ejemplo {@code SELECT})
     */
    private List<String> permisosConcedidos(String tabla) {
        List<String> concedidos = new ArrayList<>();
        for (String permiso : PERMISOS_DE_TABLA) {
            Boolean loTiene = jdbc.queryForObject(
                    "SELECT has_table_privilege(?, ?, ?)",
                    Boolean.class, ROL_APLICACION, "public." + tabla, permiso);
            if (Boolean.TRUE.equals(loTiene)) {
                concedidos.add(permiso);
            }
        }
        return concedidos;
    }

    /**
     * Inserta una cuenta con lo mínimo que exige la tabla; el resto de columnas toma su valor por
     * defecto.
     *
     * @param usuario        dueño de la cuenta
     * @param tipo           tipo de cuenta tal como se guarda (por ejemplo {@code AHORROS})
     * @param nombre         nombre visible de la cuenta
     * @param predeterminada si es la cuenta sugerida por defecto
     */
    private void insertarCuenta(UUID usuario, String tipo, String nombre, boolean predeterminada) {
        jdbc.update(
                """
                INSERT INTO cuentas (id, usuario_ref, tipo, nombre, fecha_inicio, predeterminada)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(), usuario, tipo, nombre, LocalDate.of(2026, 1, 1), predeterminada);
    }
}
