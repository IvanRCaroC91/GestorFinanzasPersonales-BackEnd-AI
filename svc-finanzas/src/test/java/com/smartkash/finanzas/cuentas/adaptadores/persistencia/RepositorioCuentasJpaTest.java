package com.smartkash.finanzas.cuentas.adaptadores.persistencia;

import com.smartkash.finanzas.PruebaConContenedores;
import com.smartkash.finanzas.cuentas.dominio.ConflictoDeCuenta;
import com.smartkash.finanzas.cuentas.dominio.Cuenta;
import com.smartkash.finanzas.cuentas.dominio.CuentaNoEncontrada;
import com.smartkash.finanzas.cuentas.dominio.TipoDeCuenta;
import com.smartkash.finanzas.cuentas.puertos.RepositorioCuentas;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Comprueba que el adaptador JPA lee las cuentas de un PostgreSQL real y las convierte bien en
 * cuentas del negocio.
 *
 * <p>Qué hace: arranca el servicio contra el PostgreSQL desechable que comparten las pruebas,
 * siembra filas directamente con SQL ({@link JdbcTemplate}) y las pide a través del puerto
 * {@link RepositorioCuentas}, igual que lo hará el caso de uso. Sembrar con SQL y no con el
 * propio código asegura que se prueba la lectura sola: si el adaptador escribiera y leyera mal
 * de la misma manera, los dos errores se taparían entre sí.</p>
 *
 * <p>Por qué está en este paquete: la entidad y la interfaz de Spring Data son privadas al
 * paquete. La prueba no las usa directamente; pide el bean por el puerto, que es lo que verá el
 * resto del servicio.</p>
 *
 * <p>Independencia: cada prueba usa usuarios al azar, así que lo que deja una en la base
 * compartida no afecta a otra.</p>
 *
 * <p>Necesita Docker abierto.</p>
 */
@SpringBootTest
class RepositorioCuentasJpaTest extends PruebaConContenedores {

    private static final LocalDate FECHA = LocalDate.of(2026, 1, 1);

    @Autowired
    private RepositorioCuentas repositorio;

    @Autowired
    private JdbcTemplate jdbc;

    /** Una persona sin cuentas recibe una lista vacía, no un error ni un nulo. */
    @Test
    void devuelve_una_lista_vacia_si_el_usuario_no_tiene_cuentas() {
        assertThat(repositorio.buscarCuentasUsuario(UUID.randomUUID(), true)).isEmpty();
    }

    /**
     * Cada columna llega a su campo: identificador, tipo convertido al {@code enum}, nombre,
     * saldo con sus céntimos y su signo, fecha de inicio, los dos indicadores y la versión. Se usan valores
     * distintos de los de por defecto (tipo distinto de efectivo, saldo negativo, cuenta
     * predeterminada) para que un campo mal copiado no pase desapercibido.
     */
    @Test
    void devuelve_la_cuenta_con_todos_sus_datos() {
        UUID usuario = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO cuentas (id, usuario_ref, tipo, nombre, saldo_inicial, fecha_inicio,
                                     predeterminada, archivada, version)
                VALUES (?, ?, 'BILLETERA', 'Monedero digital', -1250.50, ?, true, false, 4)
                """,
                id, usuario, LocalDate.of(2025, 12, 31));

        List<Cuenta> cuentas = repositorio.buscarCuentasUsuario(usuario, true);

        assertThat(cuentas).containsExactly(new Cuenta(
                id, TipoDeCuenta.BILLETERA, "Monedero digital", new BigDecimal("-1250.50"),
                LocalDate.of(2025, 12, 31), true, false, 4L));
    }

    /**
     * Las cuentas salen ordenadas por nombre, de la A a la Z, aunque se hayan guardado en otro
     * orden.
     *
     * <p>Por qué se apagan los índices: el índice único de nombre por usuario guarda las filas
     * ya ordenadas. Si PostgreSQL lo usa para buscar, devuelve las cuentas en orden aunque la
     * consulta no lo pida, y la prueba pasaría por casualidad. Con más datos, PostgreSQL puede
     * elegir otro camino y ese orden accidental desaparece. Por eso aquí se le obliga a leer la
     * tabla entera: así solo un {@code ORDER BY} en la consulta deja las cuentas en orden.</p>
     *
     * <p>Qué es {@code @Transactional} en una prueba: todo el método corre en una sola
     * transacción, que Spring deshace al terminar. Eso permite que {@code SET LOCAL} (que solo
     * vale dentro de la transacción actual) afecte también a la consulta del repositorio, y no
     * deja las filas sembradas en la base.</p>
     *
     * <p>Los tres nombres empiezan por mayúscula a propósito. Cómo se ordenan las mayúsculas
     * frente a las minúsculas no lo decide el código, sino el cotejamiento de la base de datos:
     * con {@code en_US.utf8} (el de estas pruebas) "alfa" va antes que "Banco", y con {@code C}
     * iría después. Esta prueba protege el orden, no esa decisión.</p>
     */
    @Test
    @Transactional
    void ordena_las_cuentas_por_nombre_ascendente() {
        jdbc.execute("SET LOCAL enable_indexscan = off");
        jdbc.execute("SET LOCAL enable_bitmapscan = off");
        jdbc.execute("SET LOCAL enable_indexonlyscan = off");
        UUID usuario = UUID.randomUUID();
        insertarCuenta(usuario, "Cartera", false);
        insertarCuenta(usuario, "Ahorros", false);
        insertarCuenta(usuario, "Banco", false);

        List<Cuenta> cuentas = repositorio.buscarCuentasUsuario(usuario, true);

        assertThat(cuentas).extracting(Cuenta::nombre).containsExactly("Ahorros", "Banco", "Cartera");
    }

    /**
     * Aislamiento entre personas: aunque otra persona tenga cuentas, incluso con el mismo nombre,
     * la búsqueda solo devuelve las del usuario pedido.
     */
    @Test
    void no_devuelve_cuentas_de_otro_usuario() {
        UUID usuario = UUID.randomUUID();
        UUID otroUsuario = UUID.randomUUID();
        UUID propia = insertarCuenta(usuario, "Ahorros", false);
        insertarCuenta(otroUsuario, "Ahorros", false);
        insertarCuenta(otroUsuario, "Cartera", false);

        List<Cuenta> cuentas = repositorio.buscarCuentasUsuario(usuario, true);

        assertThat(cuentas).extracting(Cuenta::id).containsExactly(propia);
    }

    /**
     * Con el filtro abierto, archivar una cuenta no la hace desaparecer: la persona puede
     * seguir viéndola, con su indicador de archivada.
     */
    @Test
    void con_el_filtro_abierto_devuelve_tambien_las_archivadas() {
        UUID usuario = UUID.randomUUID();
        insertarCuenta(usuario, "Activa", false);
        insertarCuenta(usuario, "Vieja", true);

        List<Cuenta> cuentas = repositorio.buscarCuentasUsuario(usuario, true);

        assertThat(cuentas).extracting(Cuenta::nombre, Cuenta::archivada)
                .containsExactly(tuple("Activa", false), tuple("Vieja", true));
    }

    /**
     * Sin el filtro, las archivadas quedan fuera desde la propia consulta: no se traen para
     * descartarlas después en memoria.
     */
    @Test
    void sin_el_filtro_deja_fuera_las_archivadas() {
        UUID usuario = UUID.randomUUID();
        insertarCuenta(usuario, "Activa", false);
        insertarCuenta(usuario, "Vieja", true);

        List<Cuenta> cuentas = repositorio.buscarCuentasUsuario(usuario, false);

        assertThat(cuentas).extracting(Cuenta::nombre).containsExactly("Activa");
    }

    // ---------- Guardar ----------

    /**
     * Lo que se guarda se relee idéntico: mismos datos, a nombre del dueño indicado y con el
     * saldo en dos decimales. La comparación es con {@code equals} del record, que también mira
     * la cantidad de decimales; si la cuenta no se normalizara, 1000000 y 1000000.00 no
     * coincidirían.
     */
    @Test
    void guardar_y_releer_devuelve_la_misma_cuenta() {
        UUID usuario = UUID.randomUUID();
        Cuenta nueva = new Cuenta(UUID.randomUUID(), TipoDeCuenta.AHORROS, "Ahorros Banco X",
                new BigDecimal("1000000"), LocalDate.of(2026, 3, 15), true, false, 0L);

        Cuenta guardada = repositorio.guardar(usuario, nueva);

        assertThat(guardada).isEqualTo(nueva);
        assertThat(guardada.saldoInicial()).isEqualTo(new BigDecimal("1000000.00"));
        assertThat(repositorio.buscarCuentasUsuario(usuario, true)).containsExactly(nueva);
        assertThat(jdbc.queryForObject("SELECT usuario_ref FROM cuentas WHERE id = ?", UUID.class, nueva.id()))
                .isEqualTo(usuario);
    }

    /**
     * La comprobación de nombre no distingue mayúsculas y solo mira las cuentas del dueño
     * indicado: el nombre de otra persona no cuenta.
     */
    @Test
    void existe_nombre_ignora_mayusculas_y_es_por_dueno() {
        UUID usuario = UUID.randomUUID();
        UUID otroUsuario = UUID.randomUUID();
        insertarCuenta(usuario, "Ahorros", false);
        insertarCuenta(otroUsuario, "Cartera", false);

        assertThat(repositorio.existeNombre(usuario, "AHORROS")).isTrue();
        assertThat(repositorio.existeNombre(usuario, "ahorros")).isTrue();
        assertThat(repositorio.existeNombre(usuario, "Cartera")).isFalse();
        assertThat(repositorio.existeNombre(otroUsuario, "Ahorros")).isFalse();
    }

    /** La comprobación de predeterminada solo mira las cuentas del dueño indicado. */
    @Test
    void existe_predeterminada_es_por_dueno() {
        UUID conPredeterminada = UUID.randomUUID();
        UUID sinPredeterminada = UUID.randomUUID();
        repositorio.guardar(conPredeterminada, cuenta("Principal", true));
        repositorio.guardar(sinPredeterminada, cuenta("Secundaria", false));

        assertThat(repositorio.existePredeterminada(conPredeterminada)).isTrue();
        assertThat(repositorio.existePredeterminada(sinPredeterminada)).isFalse();
    }

    // ---------- Carreras: lo que impide la base de datos ----------

    /**
     * Simula dos peticiones simultáneas que pasaron la comprobación previa: se llama directo al
     * adaptador dos veces con el mismo nombre (cambiando mayúsculas). El índice único rechaza la
     * segunda y el adaptador lo convierte en el conflicto de nombre repetido, conservando el
     * fallo original como causa para el registro. Solo queda una fila.
     */
    @Test
    void un_nombre_repetido_que_llega_a_la_base_es_un_conflicto() {
        UUID usuario = UUID.randomUUID();
        repositorio.guardar(usuario, cuenta("Ahorros", false));

        assertThatThrownBy(() -> repositorio.guardar(usuario, cuenta("AHORROS", false)))
                .isInstanceOfSatisfying(ConflictoDeCuenta.class, conflicto -> {
                    assertThat(conflicto.motivo()).isEqualTo(ConflictoDeCuenta.Motivo.NOMBRE_REPETIDO);
                    assertThat(conflicto.getCause()).isInstanceOf(DataIntegrityViolationException.class);
                    assertThat(conflicto.getCause().getMessage()).contains("ix_cuentas_nombre");
                });
        assertThat(repositorio.buscarCuentasUsuario(usuario, true)).hasSize(1);
    }

    /** Lo mismo con dos cuentas predeterminadas del mismo dueño. */
    @Test
    void una_segunda_predeterminada_que_llega_a_la_base_es_un_conflicto() {
        UUID usuario = UUID.randomUUID();
        repositorio.guardar(usuario, cuenta("Principal", true));

        assertThatThrownBy(() -> repositorio.guardar(usuario, cuenta("Otra", true)))
                .isInstanceOfSatisfying(ConflictoDeCuenta.class, conflicto -> {
                    assertThat(conflicto.motivo()).isEqualTo(ConflictoDeCuenta.Motivo.PREDETERMINADA_EXISTENTE);
                    assertThat(conflicto.getCause()).isInstanceOf(DataIntegrityViolationException.class);
                    assertThat(conflicto.getCause().getMessage()).contains("ix_cuentas_predeterminada");
                });
        assertThat(repositorio.buscarCuentasUsuario(usuario, true)).hasSize(1);
    }

    /**
     * Una violación que no es de esos dos índices no se disfraza de conflicto: sale tal cual,
     * porque es un error real del programa y debe verse como tal.
     *
     * <p>Cómo se provoca: el dominio no permite crear un tipo inválido, así que se estrecha por
     * un momento la restricción de la tabla con SQL para que deje fuera las billeteras, y se
     * guarda una. La restricción original se repone al terminar, pase lo que pase, con el mismo
     * nombre que le dio la migración.</p>
     */
    @Test
    void otra_violacion_de_la_base_no_se_traduce() {
        jdbc.execute("ALTER TABLE cuentas DROP CONSTRAINT cuentas_tipo_check");
        jdbc.execute("ALTER TABLE cuentas ADD CONSTRAINT cuentas_tipo_check "
                + "CHECK (tipo IN ('EFECTIVO', 'AHORROS', 'CORRIENTE')) NOT VALID");
        try {
            Cuenta billetera = new Cuenta(UUID.randomUUID(), TipoDeCuenta.BILLETERA, "Monedero",
                    BigDecimal.ZERO, FECHA, false, false, 0L);

            assertThatThrownBy(() -> repositorio.guardar(UUID.randomUUID(), billetera))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .isNotInstanceOf(ConflictoDeCuenta.class)
                    .hasMessageContaining("cuentas_tipo_check");
        } finally {
            jdbc.execute("ALTER TABLE cuentas DROP CONSTRAINT cuentas_tipo_check");
            jdbc.execute("ALTER TABLE cuentas ADD CONSTRAINT cuentas_tipo_check "
                    + "CHECK (tipo IN ('EFECTIVO', 'AHORROS', 'CORRIENTE', 'BILLETERA'))");
        }
    }

    // ---------- Buscar una cuenta ----------

    /** La cuenta propia se encuentra con todos sus datos, versión incluida. */
    @Test
    void buscar_devuelve_la_cuenta_del_dueno() {
        UUID usuario = UUID.randomUUID();
        Cuenta guardada = repositorio.guardar(usuario, cuenta("Ahorros", false));

        assertThat(repositorio.buscar(usuario, guardada.id())).contains(guardada);
    }

    /**
     * Regla de seguridad: la cuenta de otra persona no se encuentra, igual que una que no
     * existe. El dueño va en la condición de la consulta, así que la fila ajena ni se lee.
     */
    @Test
    void buscar_no_encuentra_cuentas_de_otro_dueno_ni_inexistentes() {
        UUID usuario = UUID.randomUUID();
        UUID ajena = insertarCuenta(UUID.randomUUID(), "Cartera", false);

        assertThat(repositorio.buscar(usuario, ajena)).isEmpty();
        assertThat(repositorio.buscar(usuario, UUID.randomUUID())).isEmpty();
    }

    /**
     * Al comprobar un nombre se puede dejar fuera una cuenta: así, al renombrar, la cuenta no
     * choca consigo misma, pero sí con las demás del mismo dueño.
     */
    @Test
    void existe_nombre_en_otra_cuenta_deja_fuera_la_cuenta_indicada() {
        UUID usuario = UUID.randomUUID();
        UUID ahorros = insertarCuenta(usuario, "Ahorros", false);
        UUID cartera = insertarCuenta(usuario, "Cartera", false);

        assertThat(repositorio.existeNombreEnOtraCuenta(usuario, "AHORROS", ahorros)).isFalse();
        assertThat(repositorio.existeNombreEnOtraCuenta(usuario, "AHORROS", cartera)).isTrue();
        assertThat(repositorio.existeNombreEnOtraCuenta(UUID.randomUUID(), "Ahorros", cartera)).isFalse();
    }

    // ---------- Actualizar ----------

    /**
     * Guardar cambios escribe el nombre y la marca de archivada nuevos y sube la versión en
     * uno. La versión la sube la base de datos a través de JPA, no el código: es la prueba de
     * que el bloqueo optimista está activo.
     */
    @Test
    void actualizar_guarda_los_cambios_y_sube_la_version() {
        UUID usuario = UUID.randomUUID();
        Cuenta original = repositorio.guardar(usuario, cuenta("Ahorros", false));

        Cuenta actualizada = repositorio.actualizar(usuario, original.renombrar("Ahorros viejos").archivar());

        assertThat(actualizada.version()).isEqualTo(original.version() + 1);
        assertThat(actualizada.nombre()).isEqualTo("Ahorros viejos");
        assertThat(actualizada.archivada()).isTrue();
        assertThat(repositorio.buscar(usuario, original.id())).contains(actualizada);
        assertThat(jdbc.queryForObject("SELECT version FROM cuentas WHERE id = ?", Long.class, original.id()))
                .isEqualTo(1L);
    }

    /**
     * Al guardar un cambio, la fecha de última modificación pasa a ser la del momento del
     * guardado, y la fecha de creación no se toca. Para que el cambio se note, la prueba
     * retrasa antes ambas fechas un día con SQL.
     *
     * <p>Por qué importa: es un dato de auditoría, y editar es justo cuando debe cambiar.</p>
     */
    @Test
    void actualizar_renueva_la_fecha_de_modificacion_y_no_la_de_creacion() {
        UUID usuario = UUID.randomUUID();
        Cuenta original = repositorio.guardar(usuario, cuenta("Ahorros", false));
        jdbc.update("UPDATE cuentas SET creado_en = now() - interval '1 day', "
                + "actualizado_en = now() - interval '1 day' WHERE id = ?", original.id());
        OffsetDateTime creadoAntes = fecha("creado_en", original.id());
        OffsetDateTime antesDelCambio = jdbc.queryForObject("SELECT now()", OffsetDateTime.class);

        repositorio.actualizar(usuario, original.renombrar("Ahorros viejos"));

        assertThat(fecha("actualizado_en", original.id())).isAfterOrEqualTo(antesDelCambio);
        assertThat(fecha("creado_en", original.id())).isEqualTo(creadoAntes);
    }

    /**
     * Carrera: dos peticiones leyeron la cuenta en la versión 0 y las dos intentan guardar.
     * La primera gana y sube la versión a 1; la segunda llega con una versión vieja, el
     * bloqueo optimista la rechaza y el adaptador lo convierte en el conflicto de versión,
     * conservando el fallo original como causa. El cambio de la primera no se pierde.
     *
     * <p>Se llama directo al adaptador, sin pasar por el caso de uso, para probar que la
     * protección existe en la base de datos aunque la comprobación previa no la viera.</p>
     */
    @Test
    void dos_actualizaciones_con_la_misma_version_solo_deja_ganar_a_una() {
        UUID usuario = UUID.randomUUID();
        Cuenta leidaPorLasDos = repositorio.guardar(usuario, cuenta("Ahorros", false));

        repositorio.actualizar(usuario, leidaPorLasDos.renombrar("Primera"));

        assertThatThrownBy(() -> repositorio.actualizar(usuario, leidaPorLasDos.renombrar("Segunda")))
                .isInstanceOfSatisfying(ConflictoDeCuenta.class, conflicto -> {
                    assertThat(conflicto.motivo()).isEqualTo(ConflictoDeCuenta.Motivo.VERSION_DESACTUALIZADA);
                    assertThat(conflicto.getCause()).isInstanceOf(OptimisticLockingFailureException.class);
                });
        assertThat(repositorio.buscar(usuario, leidaPorLasDos.id()))
                .hasValueSatisfying(guardada -> {
                    assertThat(guardada.nombre()).isEqualTo("Primera");
                    assertThat(guardada.version()).isEqualTo(1);
                });
    }

    /**
     * Regla de seguridad: aunque alguien llame al adaptador con la cuenta de otra persona, no
     * la cambia ni se la apropia: responde que no existe y la fila queda igual.
     */
    @Test
    void actualizar_la_cuenta_de_otro_dueno_no_la_encuentra_y_no_la_toca() {
        UUID dueno = UUID.randomUUID();
        Cuenta ajena = repositorio.guardar(dueno, cuenta("Cartera", false));

        assertThatThrownBy(() -> repositorio.actualizar(UUID.randomUUID(), ajena.renombrar("Robada")))
                .isInstanceOf(CuentaNoEncontrada.class);
        assertThat(repositorio.buscar(dueno, ajena.id())).contains(ajena);
    }

    /**
     * Carrera de nombres: si al renombrar se llega directo al adaptador con un nombre que otra
     * cuenta del mismo dueño ya usa (cambiando mayúsculas), el índice único lo impide y el
     * adaptador lo convierte en el conflicto de nombre repetido, con el fallo original como
     * causa. La cuenta conserva su nombre y su versión.
     */
    @Test
    void renombrar_a_un_nombre_ya_usado_que_llega_a_la_base_es_un_conflicto() {
        UUID usuario = UUID.randomUUID();
        repositorio.guardar(usuario, cuenta("Cartera", false));
        Cuenta ahorros = repositorio.guardar(usuario, cuenta("Ahorros", false));

        assertThatThrownBy(() -> repositorio.actualizar(usuario, ahorros.renombrar("CARTERA")))
                .isInstanceOfSatisfying(ConflictoDeCuenta.class, conflicto -> {
                    assertThat(conflicto.motivo()).isEqualTo(ConflictoDeCuenta.Motivo.NOMBRE_REPETIDO);
                    assertThat(conflicto.getCause()).isInstanceOf(DataIntegrityViolationException.class);
                    assertThat(conflicto.getCause().getMessage()).contains("ix_cuentas_nombre");
                });
        assertThat(repositorio.buscar(usuario, ahorros.id())).contains(ahorros);
    }

    /**
     * Al actualizar, una violación que no es de los índices conocidos tampoco se disfraza de
     * conflicto. Se provoca como en la prueba de guardar: se estrecha por un momento la
     * restricción de tipos para que deje fuera las billeteras (sin revisar las filas que ya
     * existen) y se renombra una billetera, lo que obliga a la base a revisar la fila.
     */
    @Test
    void otra_violacion_al_actualizar_no_se_traduce() {
        UUID usuario = UUID.randomUUID();
        Cuenta billetera = repositorio.guardar(usuario, new Cuenta(UUID.randomUUID(), TipoDeCuenta.BILLETERA,
                "Monedero", BigDecimal.ZERO, FECHA, false, false, 0L));
        jdbc.execute("ALTER TABLE cuentas DROP CONSTRAINT cuentas_tipo_check");
        jdbc.execute("ALTER TABLE cuentas ADD CONSTRAINT cuentas_tipo_check "
                + "CHECK (tipo IN ('EFECTIVO', 'AHORROS', 'CORRIENTE')) NOT VALID");
        try {
            assertThatThrownBy(() -> repositorio.actualizar(usuario, billetera.renombrar("Monedero nuevo")))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .isNotInstanceOf(ConflictoDeCuenta.class)
                    .hasMessageContaining("cuentas_tipo_check");
        } finally {
            jdbc.execute("ALTER TABLE cuentas DROP CONSTRAINT cuentas_tipo_check");
            jdbc.execute("ALTER TABLE cuentas ADD CONSTRAINT cuentas_tipo_check "
                    + "CHECK (tipo IN ('EFECTIVO', 'AHORROS', 'CORRIENTE', 'BILLETERA'))");
        }
    }

    /* Lee una de las columnas de fecha de control de una cuenta. */
    private OffsetDateTime fecha(String columna, UUID id) {
        return jdbc.queryForObject("SELECT " + columna + " FROM cuentas WHERE id = ?", OffsetDateTime.class, id);
    }

    private static Cuenta cuenta(String nombre, boolean predeterminada) {
        return new Cuenta(UUID.randomUUID(), TipoDeCuenta.AHORROS, nombre, BigDecimal.ZERO, FECHA,
                predeterminada, false, 0L);
    }

    /**
     * Siembra una cuenta de ahorros con saldo cero.
     *
     * @param usuario   dueño de la cuenta
     * @param nombre    nombre visible
     * @param archivada si la cuenta está archivada
     * @return el identificador de la fila creada
     */
    private UUID insertarCuenta(UUID usuario, String nombre, boolean archivada) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                INSERT INTO cuentas (id, usuario_ref, tipo, nombre, fecha_inicio, archivada)
                VALUES (?, ?, 'AHORROS', ?, ?, ?)
                """,
                id, usuario, nombre, FECHA, archivada);
        return id;
    }
}
