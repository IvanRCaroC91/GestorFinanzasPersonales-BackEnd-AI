package com.smartkash.finanzas.cuentas.aplicacion;

import com.smartkash.finanzas.cuentas.dominio.ConflictoDeCuenta;
import com.smartkash.finanzas.cuentas.dominio.Cuenta;
import com.smartkash.finanzas.cuentas.dominio.CuentaNoEncontrada;
import com.smartkash.finanzas.cuentas.dominio.TipoDeCuenta;
import com.smartkash.finanzas.cuentas.puertos.RepositorioCuentas;
import org.junit.jupiter.api.Test;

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
 * Pruebas del caso de uso {@link ActualizarCuenta}.
 *
 * <p>Qué hacen: usan un repositorio en memoria que se comporta como la base de datos (busca
 * siempre por dueño, compara nombres sin distinguir mayúsculas y sube la versión al guardar) y
 * que anota cada consulta y cada guardado. Así se comprueba no solo el resultado, sino también
 * el orden de las decisiones: que una cuenta ajena se rechace antes de mirar nada más, o que
 * una versión vieja no llegue a guardarse. No arrancan Spring ni Docker.</p>
 *
 * <p>Por qué importa lo que se consulta: si solo se mirara el resultado, una versión que
 * guardara primero y comprobara después pasaría las pruebas, y dejaría cambios a medias.</p>
 */
class ActualizarCuentaTest {

    private static final LocalDate FECHA = LocalDate.of(2026, 1, 1);

    private final RepositorioEnMemoria repositorio = new RepositorioEnMemoria();
    private final ActualizarCuenta actualizar = new ActualizarCuenta(repositorio);
    private final UUID ana = UUID.randomUUID();
    private final UUID beto = UUID.randomUUID();

    // ---------- Cambios que se aplican ----------

    /**
     * Renombrar cambia solo el nombre, lo guarda y devuelve la cuenta tal como quedó, con la
     * versión ya subida por el repositorio.
     */
    @Test
    void renombra_la_cuenta_y_devuelve_la_version_nueva() {
        Cuenta ahorros = repositorio.sembrar(ana, cuenta("Ahorros", false, 3));

        Cuenta resultado = actualizar.actualizar(ana, ahorros.id(), cambios("Ahorros Banco X", null, 3));

        assertThat(resultado.nombre()).isEqualTo("Ahorros Banco X");
        assertThat(resultado.version()).isEqualTo(4);
        assertThat(resultado.archivada()).isFalse();
        assertThat(repositorio.guardada(ana, ahorros.id())).isEqualTo(resultado);
        assertThat(repositorio.actualizados).isEqualTo(1);
    }

    /** Archivar marca la cuenta como archivada y no toca el nombre. */
    @Test
    void archiva_la_cuenta() {
        Cuenta ahorros = repositorio.sembrar(ana, cuenta("Ahorros", false, 0));

        Cuenta resultado = actualizar.actualizar(ana, ahorros.id(), cambios(null, true, 0));

        assertThat(resultado.archivada()).isTrue();
        assertThat(resultado.nombre()).isEqualTo("Ahorros");
        assertThat(repositorio.nombresConsultados).isEmpty();
    }

    /** Reactivar quita la marca de archivada a una cuenta que la tenía. */
    @Test
    void reactiva_una_cuenta_archivada() {
        Cuenta vieja = repositorio.sembrar(ana, cuenta("Vieja", true, 2));

        Cuenta resultado = actualizar.actualizar(ana, vieja.id(), cambios(null, false, 2));

        assertThat(resultado.archivada()).isFalse();
        assertThat(resultado.version()).isEqualTo(3);
    }

    /** Los dos cambios pueden llegar juntos y se guardan en una sola operación. */
    @Test
    void renombra_y_archiva_a_la_vez_con_un_solo_guardado() {
        Cuenta ahorros = repositorio.sembrar(ana, cuenta("Ahorros", false, 0));

        Cuenta resultado = actualizar.actualizar(ana, ahorros.id(), cambios("Ahorros viejos", true, 0));

        assertThat(resultado.nombre()).isEqualTo("Ahorros viejos");
        assertThat(resultado.archivada()).isTrue();
        assertThat(repositorio.actualizados).isEqualTo(1);
    }

    // ---------- Cuenta que no es de la persona ----------

    /**
     * Regla de seguridad: la cuenta de otra persona se trata exactamente igual que una que no
     * existe. Se busca con el dueño del token y, al no aparecer, se corta ahí: ni se comprueba
     * el nombre ni se guarda, y la cuenta ajena queda intacta.
     */
    @Test
    void la_cuenta_de_otra_persona_no_se_encuentra_y_no_se_toca() {
        Cuenta deBeto = repositorio.sembrar(beto, cuenta("Cartera", false, 0));

        assertThatThrownBy(() -> actualizar.actualizar(ana, deBeto.id(), cambios("Mía", true, 0)))
                .isInstanceOf(CuentaNoEncontrada.class);

        assertThat(repositorio.busquedas).containsExactly(ana);
        assertThat(repositorio.nombresConsultados).isEmpty();
        assertThat(repositorio.actualizados).isZero();
        assertThat(repositorio.guardada(beto, deBeto.id())).isEqualTo(deBeto);
    }

    /** Una cuenta que no existe da la misma excepción, sin consultar nombre ni guardar. */
    @Test
    void una_cuenta_inexistente_no_se_encuentra() {
        assertThatThrownBy(() -> actualizar.actualizar(ana, UUID.randomUUID(), cambios("Nueva", null, 0)))
                .isInstanceOf(CuentaNoEncontrada.class);

        assertThat(repositorio.nombresConsultados).isEmpty();
        assertThat(repositorio.actualizados).isZero();
    }

    // ---------- Conflictos ----------

    /**
     * Si la versión que envía la persona no es la que hay guardada, alguien cambió la cuenta
     * mientras tanto: se avisa con un conflicto en lugar de pisar ese cambio, y no se guarda
     * ni se consulta nada más.
     */
    @Test
    void una_version_distinta_es_un_conflicto_y_no_guarda() {
        Cuenta ahorros = repositorio.sembrar(ana, cuenta("Ahorros", false, 5));

        assertThatThrownBy(() -> actualizar.actualizar(ana, ahorros.id(), cambios("Otro", null, 4)))
                .isInstanceOfSatisfying(ConflictoDeCuenta.class, conflicto -> assertThat(conflicto.motivo())
                        .isEqualTo(ConflictoDeCuenta.Motivo.VERSION_DESACTUALIZADA));

        assertThat(repositorio.nombresConsultados).isEmpty();
        assertThat(repositorio.actualizados).isZero();
        assertThat(repositorio.guardada(ana, ahorros.id())).isEqualTo(ahorros);
    }

    /**
     * Renombrar con el nombre de otra cuenta suya, aunque cambien las mayúsculas, es un
     * conflicto y no se guarda.
     */
    @Test
    void un_nombre_de_otra_cuenta_propia_es_un_conflicto_y_no_guarda() {
        repositorio.sembrar(ana, cuenta("Cartera", false, 0));
        Cuenta ahorros = repositorio.sembrar(ana, cuenta("Ahorros", false, 0));

        assertThatThrownBy(() -> actualizar.actualizar(ana, ahorros.id(), cambios("CARTERA", null, 0)))
                .isInstanceOfSatisfying(ConflictoDeCuenta.class, conflicto -> assertThat(conflicto.motivo())
                        .isEqualTo(ConflictoDeCuenta.Motivo.NOMBRE_REPETIDO));

        assertThat(repositorio.actualizados).isZero();
    }

    /**
     * Cambiar solo las mayúsculas del propio nombre no choca consigo misma: la comprobación
     * deja fuera la cuenta que se edita, y el cambio se guarda.
     */
    @Test
    void cambiar_las_mayusculas_del_propio_nombre_no_es_conflicto() {
        Cuenta ahorros = repositorio.sembrar(ana, cuenta("ahorros", false, 0));

        Cuenta resultado = actualizar.actualizar(ana, ahorros.id(), cambios("Ahorros", null, 0));

        assertThat(resultado.nombre()).isEqualTo("Ahorros");
        assertThat(repositorio.cuentasExcluidas).containsExactly(ahorros.id());
        assertThat(repositorio.actualizados).isEqualTo(1);
    }

    /** El nombre de una cuenta de otra persona no cuenta: cada persona tiene sus nombres. */
    @Test
    void el_nombre_de_una_cuenta_ajena_no_es_conflicto() {
        repositorio.sembrar(beto, cuenta("Cartera", false, 0));
        Cuenta ahorros = repositorio.sembrar(ana, cuenta("Ahorros", false, 0));

        Cuenta resultado = actualizar.actualizar(ana, ahorros.id(), cambios("Cartera", null, 0));

        assertThat(resultado.nombre()).isEqualTo("Cartera");
    }

    // ---------- Nada que cambiar ----------

    /**
     * Sin nombre ni archivada no hay nada que hacer: devuelve la cuenta como está y no guarda,
     * así la versión no sube sin motivo.
     */
    @Test
    void sin_cambios_devuelve_la_cuenta_y_no_guarda() {
        Cuenta ahorros = repositorio.sembrar(ana, cuenta("Ahorros", false, 1));

        Cuenta resultado = actualizar.actualizar(ana, ahorros.id(), cambios(null, null, 1));

        assertThat(resultado).isEqualTo(ahorros);
        assertThat(repositorio.actualizados).isZero();
    }

    /**
     * Pedir lo que la cuenta ya tiene (el mismo nombre exacto, archivar una ya archivada) no es
     * un cambio: ni consulta el nombre ni guarda.
     */
    @Test
    void pedir_el_estado_actual_no_guarda() {
        Cuenta vieja = repositorio.sembrar(ana, cuenta("Vieja", true, 1));

        Cuenta resultado = actualizar.actualizar(ana, vieja.id(), cambios("Vieja", true, 1));

        assertThat(resultado).isEqualTo(vieja);
        assertThat(repositorio.nombresConsultados).isEmpty();
        assertThat(repositorio.actualizados).isZero();
    }

    // ---------- Datos que faltan o no valen ----------

    /** Un nombre nuevo en blanco lo rechaza la cuenta, sin consultar nombres ni guardar. */
    @Test
    void un_nombre_en_blanco_se_rechaza_sin_guardar() {
        Cuenta ahorros = repositorio.sembrar(ana, cuenta("Ahorros", false, 0));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> actualizar.actualizar(ana, ahorros.id(), cambios("   ", null, 0)));

        assertThat(repositorio.nombresConsultados).isEmpty();
        assertThat(repositorio.actualizados).isZero();
    }

    /** Sin usuario, sin cuenta o sin cambios no se hace nada: ni consultas ni guardado. */
    @Test
    void rechaza_datos_nulos_sin_consultar() {
        UUID id = UUID.randomUUID();
        CambiosDeCuenta cambios = cambios("Ahorros", null, 0);

        assertThatNullPointerException().isThrownBy(() -> actualizar.actualizar(null, id, cambios))
                .withMessageContaining("usuario");
        assertThatNullPointerException().isThrownBy(() -> actualizar.actualizar(ana, null, cambios))
                .withMessageContaining("cuenta");
        assertThatNullPointerException().isThrownBy(() -> actualizar.actualizar(ana, id, null))
                .withMessageContaining("cambios");

        assertThat(repositorio.llamadas()).isZero();
    }

    /** El caso de uso no puede construirse sin repositorio. */
    @Test
    void rechaza_un_repositorio_nulo_en_el_constructor() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ActualizarCuenta(null))
                .withMessageContaining("repositorio");
    }

    // ---------- Ayudas ----------

    private static CambiosDeCuenta cambios(String nombre, Boolean archivada, long version) {
        return new CambiosDeCuenta(nombre, archivada, version);
    }

    private static Cuenta cuenta(String nombre, boolean archivada, long version) {
        return new Cuenta(UUID.randomUUID(), TipoDeCuenta.AHORROS, nombre, BigDecimal.ZERO, FECHA,
                false, archivada, version);
    }

    /**
     * Repositorio en memoria: guarda las cuentas por dueño, responde como la base de datos
     * (todo por dueño, nombres sin distinguir mayúsculas, versión que sube en cada guardado) y
     * anota cada llamada.
     */
    private static final class RepositorioEnMemoria implements RepositorioCuentas {

        private final Map<UUID, Map<UUID, Cuenta>> porDueno = new HashMap<>();
        private final List<UUID> busquedas = new ArrayList<>();
        private final List<String> nombresConsultados = new ArrayList<>();
        private final List<UUID> cuentasExcluidas = new ArrayList<>();
        private int actualizados;

        Cuenta sembrar(UUID dueno, Cuenta cuenta) {
            porDueno.computeIfAbsent(dueno, clave -> new HashMap<>()).put(cuenta.id(), cuenta);
            return cuenta;
        }

        Cuenta guardada(UUID dueno, UUID id) {
            return porDueno.getOrDefault(dueno, Map.of()).get(id);
        }

        int llamadas() {
            return busquedas.size() + nombresConsultados.size() + actualizados;
        }

        @Override
        public List<Cuenta> buscarCuentasUsuario(UUID usuarioId, boolean incluirArchivadas) {
            throw new UnsupportedOperationException("Actualizar no lista cuentas");
        }

        @Override
        public Optional<Cuenta> buscar(UUID usuarioId, UUID cuentaId) {
            busquedas.add(usuarioId);
            return Optional.ofNullable(guardada(usuarioId, cuentaId));
        }

        @Override
        public boolean existeNombre(UUID usuarioId, String nombre) {
            throw new UnsupportedOperationException("Actualizar debe excluir la propia cuenta");
        }

        @Override
        public boolean existeNombreEnOtraCuenta(UUID usuarioId, String nombre, UUID cuentaPropia) {
            nombresConsultados.add(nombre);
            cuentasExcluidas.add(cuentaPropia);
            return porDueno.getOrDefault(usuarioId, Map.of()).values().stream()
                    .filter(c -> !c.id().equals(cuentaPropia))
                    .anyMatch(c -> c.nombre().equalsIgnoreCase(nombre));
        }

        @Override
        public boolean existePredeterminada(UUID usuarioId) {
            throw new UnsupportedOperationException("Actualizar no cambia la predeterminada");
        }

        @Override
        public Cuenta guardar(UUID usuarioId, Cuenta cuenta) {
            throw new UnsupportedOperationException("Actualizar no crea cuentas");
        }

        /** Como la base de datos: solo acepta la versión guardada y la sube en uno. */
        @Override
        public Cuenta actualizar(UUID usuarioId, Cuenta cuenta) {
            actualizados++;
            Cuenta anterior = guardada(usuarioId, cuenta.id());
            if (anterior == null) {
                throw new CuentaNoEncontrada();
            }
            if (anterior.version() != cuenta.version()) {
                throw ConflictoDeCuenta.versionDesactualizada();
            }
            return sembrar(usuarioId, new Cuenta(cuenta.id(), cuenta.tipo(), cuenta.nombre(),
                    cuenta.saldoInicial(), cuenta.fechaInicio(), cuenta.predeterminada(),
                    cuenta.archivada(), cuenta.version() + 1));
        }
    }
}
