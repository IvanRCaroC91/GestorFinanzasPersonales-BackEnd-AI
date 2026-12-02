package com.smartkash.finanzas.cuentas.aplicacion;

import com.smartkash.finanzas.cuentas.dominio.ConflictoDeCuenta;
import com.smartkash.finanzas.cuentas.dominio.Cuenta;
import com.smartkash.finanzas.cuentas.dominio.TipoDeCuenta;
import com.smartkash.finanzas.cuentas.puertos.RepositorioCuentas;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas del caso de uso {@link CrearCuenta}.
 *
 * <p>Qué hacen: usan un repositorio falso en memoria que guarda las cuentas en un mapa por
 * dueño y cuenta cuántas veces se le pregunta cada cosa. Así se comprueba no solo qué devuelve
 * el caso de uso, sino también qué consultó y si llegó a guardar. No arrancan Spring ni Docker.</p>
 *
 * <p>Por qué importa lo que se consulta: el caso de uso promete no tocar el repositorio cuando
 * los datos son inválidos y no guardar cuando hay un conflicto. Si solo se mirara el resultado,
 * una versión que guardara primero y comprobara después pasaría las pruebas.</p>
 */
class CrearCuentaTest {

    private static final LocalDate FECHA = LocalDate.of(2026, 1, 1);

    private final RepositorioEnMemoria repositorio = new RepositorioEnMemoria();
    private final CrearCuenta crear = new CrearCuenta(repositorio);
    private final UUID ana = UUID.randomUUID();

    // ---------- Lo que se crea ----------

    /**
     * La cuenta nueva recibe un identificador propio, distinto en cada alta, y nunca nace
     * archivada. Lo que devuelve es lo que quedó guardado.
     */
    @Test
    void crea_la_cuenta_con_identificador_nuevo_y_sin_archivar() {
        Cuenta primera = crear.crear(ana, datos("Ahorros", false));
        Cuenta segunda = crear.crear(ana, datos("Cartera", false));

        assertThat(primera.id()).isNotNull().isNotEqualTo(segunda.id());
        assertThat(primera.archivada()).isFalse();
        assertThat(repositorio.cuentasDe(ana)).containsExactly(primera, segunda);
    }

    /** Los datos llegan a la cuenta tal cual, con el saldo normalizado a dos decimales. */
    @Test
    void conserva_los_datos_recibidos() {
        Cuenta cuenta = crear.crear(ana, new NuevaCuenta(
                TipoDeCuenta.CORRIENTE, "Banco", new BigDecimal("-1500.5"), FECHA, true));

        assertThat(cuenta.tipo()).isEqualTo(TipoDeCuenta.CORRIENTE);
        assertThat(cuenta.nombre()).isEqualTo("Banco");
        assertThat(cuenta.saldoInicial()).isEqualTo(new BigDecimal("-1500.50"));
        assertThat(cuenta.fechaInicio()).isEqualTo(FECHA);
        assertThat(cuenta.predeterminada()).isTrue();
    }

    /**
     * El nombre se limpia de espacios sobrantes antes de comprobarlo y de guardarlo. Si se
     * comprobara el nombre sin limpiar, "Ahorros" y " Ahorros " parecerían distintos.
     */
    @Test
    void comprueba_y_guarda_el_nombre_sin_espacios_sobrantes() {
        Cuenta cuenta = crear.crear(ana, datos("   Ahorros  ", false));

        assertThat(cuenta.nombre()).isEqualTo("Ahorros");
        assertThat(repositorio.nombresConsultados).containsExactly("Ahorros");
    }

    /** La cuenta queda a nombre de la persona recibida, que en el servicio sale del token. */
    @Test
    void guarda_la_cuenta_a_nombre_del_dueno_recibido() {
        UUID otra = UUID.randomUUID();

        Cuenta cuenta = crear.crear(ana, datos("Ahorros", false));

        assertThat(repositorio.cuentasDe(ana)).containsExactly(cuenta);
        assertThat(repositorio.cuentasDe(otra)).isEmpty();
    }

    // ---------- Conflictos ----------

    /**
     * Un nombre que la persona ya usa, aunque cambien las mayúsculas, es un conflicto. Se
     * detecta antes de guardar: la segunda cuenta no llega al repositorio.
     */
    @Test
    void rechaza_un_nombre_repetido_sin_guardar() {
        crear.crear(ana, datos("Ahorros", false));

        assertThatThrownBy(() -> crear.crear(ana, datos("AHORROS", false)))
                .isInstanceOfSatisfying(ConflictoDeCuenta.class,
                        conflicto -> assertThat(conflicto.motivo()).isEqualTo(ConflictoDeCuenta.Motivo.NOMBRE_REPETIDO));
        assertThat(repositorio.guardados).isEqualTo(1);
    }

    /**
     * Si ya tiene una cuenta predeterminada, pedir otra es un conflicto: no se reemplaza la
     * anterior en silencio ni se guarda la nueva.
     */
    @Test
    void rechaza_una_segunda_cuenta_predeterminada_sin_guardar() {
        Cuenta anterior = crear.crear(ana, datos("Ahorros", true));

        assertThatThrownBy(() -> crear.crear(ana, datos("Cartera", true)))
                .isInstanceOfSatisfying(ConflictoDeCuenta.class,
                        conflicto -> assertThat(conflicto.motivo())
                                .isEqualTo(ConflictoDeCuenta.Motivo.PREDETERMINADA_EXISTENTE));
        assertThat(repositorio.cuentasDe(ana)).containsExactly(anterior);
    }

    /**
     * Una cuenta que no pide ser predeterminada no necesita esa comprobación: se crea aunque ya
     * exista una predeterminada, sin preguntar por ella.
     */
    @Test
    void sin_pedir_predeterminada_no_consulta_la_predeterminada() {
        repositorio.sembrar(ana, cuenta("Ahorros", true));

        crear.crear(ana, datos("Cartera", false));

        assertThat(repositorio.consultasDePredeterminada).isZero();
        assertThat(repositorio.cuentasDe(ana)).extracting(Cuenta::nombre).containsExactly("Ahorros", "Cartera");
    }

    /** El nombre es único por persona: dos personas distintas pueden usar el mismo. */
    @Test
    void dos_personas_pueden_usar_el_mismo_nombre() {
        UUID otra = UUID.randomUUID();

        crear.crear(ana, datos("Ahorros", true));
        crear.crear(otra, datos("Ahorros", true));

        assertThat(repositorio.cuentasDe(ana)).hasSize(1);
        assertThat(repositorio.cuentasDe(otra)).hasSize(1);
    }

    // ---------- Datos que faltan o no valen ----------

    /** Sin usuario no se hace nada: ni consultas ni guardado. */
    @Test
    void rechaza_un_usuario_nulo_sin_consultar() {
        assertThatNullPointerException()
                .isThrownBy(() -> crear.crear(null, datos("Ahorros", false)))
                .withMessageContaining("usuario");
        assertThat(repositorio.llamadas()).isZero();
    }

    /** Sin datos no se hace nada: ni consultas ni guardado. */
    @Test
    void rechaza_unos_datos_nulos_sin_consultar() {
        assertThatNullPointerException()
                .isThrownBy(() -> crear.crear(ana, null))
                .withMessageContaining("datos");
        assertThat(repositorio.llamadas()).isZero();
    }

    /** Un dato obligatorio ausente dentro de los datos lo rechaza la cuenta, sin consultar. */
    @Test
    void rechaza_un_dato_obligatorio_ausente_sin_consultar() {
        assertThatNullPointerException()
                .isThrownBy(() -> crear.crear(ana, new NuevaCuenta(null, "Ahorros", BigDecimal.ZERO, FECHA, false)))
                .withMessageContaining("tipo");
        assertThat(repositorio.llamadas()).isZero();
    }

    /**
     * Datos que incumplen las reglas de la cuenta (nombre en blanco, nombre demasiado largo,
     * saldo con tres decimales) se rechazan antes de consultar nada.
     *
     * @param caso qué dato se estropea
     */
    @ParameterizedTest(name = "rechaza {0}")
    @ValueSource(strings = {"nombre en blanco", "nombre de 61", "tres decimales"})
    void rechaza_datos_invalidos_sin_consultar(String caso) {
        NuevaCuenta datos = switch (caso) {
            case "nombre en blanco" -> datos("   ", false);
            case "nombre de 61" -> datos("a".repeat(Cuenta.LARGO_MAXIMO_DEL_NOMBRE + 1), false);
            default -> new NuevaCuenta(TipoDeCuenta.AHORROS, "Ahorros", new BigDecimal("1.505"), FECHA, false);
        };

        assertThatIllegalArgumentException().isThrownBy(() -> crear.crear(ana, datos));
        assertThat(repositorio.llamadas()).isZero();
    }

    /** El caso de uso no puede construirse sin repositorio. */
    @Test
    void rechaza_un_repositorio_nulo_en_el_constructor() {
        assertThatNullPointerException()
                .isThrownBy(() -> new CrearCuenta(null))
                .withMessageContaining("repositorio");
    }

    // ---------- Ayudas ----------

    private static NuevaCuenta datos(String nombre, boolean predeterminada) {
        return new NuevaCuenta(TipoDeCuenta.AHORROS, nombre, BigDecimal.ZERO, FECHA, predeterminada);
    }

    private static Cuenta cuenta(String nombre, boolean predeterminada) {
        return new Cuenta(UUID.randomUUID(), TipoDeCuenta.AHORROS, nombre, BigDecimal.ZERO, FECHA,
                predeterminada, false, 0L);
    }

    /**
     * Repositorio en memoria: guarda las cuentas por dueño, responde como lo haría la base de
     * datos (nombre sin distinguir mayúsculas, todo por dueño) y cuenta las llamadas.
     */
    private static final class RepositorioEnMemoria implements RepositorioCuentas {

        private final Map<UUID, List<Cuenta>> porDueno = new HashMap<>();
        private final List<String> nombresConsultados = new ArrayList<>();
        private int consultasDePredeterminada;
        private int guardados;

        void sembrar(UUID dueno, Cuenta cuenta) {
            porDueno.computeIfAbsent(dueno, clave -> new ArrayList<>()).add(cuenta);
        }

        List<Cuenta> cuentasDe(UUID dueno) {
            return porDueno.getOrDefault(dueno, List.of());
        }

        int llamadas() {
            return nombresConsultados.size() + consultasDePredeterminada + guardados;
        }

        @Override
        public List<Cuenta> buscarCuentasUsuario(UUID usuarioId, boolean incluirArchivadas) {
            return List.copyOf(cuentasDe(usuarioId));
        }

        @Override
        public Optional<Cuenta> buscar(UUID usuarioId, UUID cuentaId) {
            throw new UnsupportedOperationException("Crear cuenta no busca una cuenta suelta");
        }

        @Override
        public boolean existeNombre(UUID usuarioId, String nombre) {
            nombresConsultados.add(nombre);
            return cuentasDe(usuarioId).stream().anyMatch(c -> c.nombre().equalsIgnoreCase(nombre));
        }

        @Override
        public boolean existeNombreEnOtraCuenta(UUID usuarioId, String nombre, UUID cuentaPropia) {
            throw new UnsupportedOperationException("Crear cuenta no excluye ninguna cuenta propia");
        }

        @Override
        public boolean existePredeterminada(UUID usuarioId) {
            consultasDePredeterminada++;
            return cuentasDe(usuarioId).stream().anyMatch(Cuenta::predeterminada);
        }

        @Override
        public Cuenta guardar(UUID usuarioId, Cuenta cuenta) {
            guardados++;
            sembrar(usuarioId, cuenta);
            return cuenta;
        }

        @Override
        public Cuenta actualizar(UUID usuarioId, Cuenta cuenta) {
            throw new UnsupportedOperationException("Crear cuenta no actualiza");
        }
    }
}
