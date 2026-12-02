package com.smartkash.finanzas.cuentas.aplicacion;

import com.smartkash.finanzas.cuentas.dominio.ConflictoDeCuenta;
import com.smartkash.finanzas.cuentas.dominio.Cuenta;
import com.smartkash.finanzas.cuentas.dominio.CuentaNoEncontrada;
import com.smartkash.finanzas.cuentas.puertos.RepositorioCuentas;

import java.util.Objects;
import java.util.UUID;

/**
 * Caso de uso: renombrar, archivar o reactivar una cuenta de la persona.
 *
 * <p>Qué hace, en este orden:</p>
 * <ol>
 *   <li>Busca la cuenta con el dueño del token. Si no aparece, sea porque no existe o porque es
 *       de otra persona, corta aquí con {@link CuentaNoEncontrada}, sin mirar nada más.</li>
 *   <li>Compara la versión que envía la persona con la guardada. Si no coinciden, alguien
 *       cambió la cuenta mientras tanto, y se avisa con un conflicto en lugar de pisar ese
 *       cambio.</li>
 *   <li>Aplica los cambios pedidos con los métodos de la cuenta, que validan el nombre con las
 *       mismas reglas que al crearla.</li>
 *   <li>Si el nombre cambió, comprueba que no lo use otra de sus cuentas. La propia no cuenta:
 *       cambiar solo las mayúsculas no es un conflicto.</li>
 *   <li>Si algo cambió de verdad, lo guarda; si no, devuelve la cuenta tal cual, para que la
 *       versión no suba sin motivo.</li>
 * </ol>
 *
 * <p>Por qué se comprueba la versión aquí si la base de datos ya la controla: la comprobación
 * previa da una respuesta clara en el caso normal y evita trabajo inútil. Si dos peticiones la
 * pasan a la vez, quien lo impide es el bloqueo optimista del adaptador, que lanza el mismo
 * conflicto. Lo mismo vale para el nombre y el índice único.</p>
 *
 * <p>Es Java puro: no usa Spring. Las clases de configuración lo crean desde fuera.</p>
 */
public class ActualizarCuenta {

    private final RepositorioCuentas cuentas;

    /**
     * Crea el caso de uso con el repositorio por el que se leen y guardan las cuentas.
     *
     * @param cuentas el puerto por el que se accede a las cuentas
     * @throws NullPointerException si falta el repositorio
     */
    public ActualizarCuenta(RepositorioCuentas cuentas) {
        this.cuentas = Objects.requireNonNull(cuentas, "El repositorio de cuentas es obligatorio");
    }

    /**
     * Aplica los cambios pedidos a una cuenta de la persona.
     *
     * @param usuarioId identificador del dueño, tomado del token de acceso
     * @param cuentaId  identificador de la cuenta, tomado de la dirección
     * @param cambios   lo que se quiere cambiar y la versión que la persona leyó
     * @return la cuenta tal como quedó; si no había nada que cambiar, la misma que estaba
     * @throws NullPointerException     si falta el usuario, la cuenta o los cambios
     * @throws CuentaNoEncontrada       si la cuenta no existe o es de otra persona
     * @throws ConflictoDeCuenta        si la versión no es la guardada, o si otra de sus cuentas
     *                                  ya usa el nombre nuevo
     * @throws IllegalArgumentException si el nombre nuevo incumple las reglas de la cuenta
     */
    public Cuenta actualizar(UUID usuarioId, UUID cuentaId, CambiosDeCuenta cambios) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(cuentaId, "La cuenta es obligatoria");
        Objects.requireNonNull(cambios, "Los cambios son obligatorios");

        Cuenta actual = cuentas.buscar(usuarioId, cuentaId).orElseThrow(CuentaNoEncontrada::new);
        if (actual.version() != cambios.version()) {
            throw ConflictoDeCuenta.versionDesactualizada();
        }

        Cuenta cambiada = aplicar(actual, cambios);
        if (cambiada.equals(actual)) {
            return actual;
        }

        boolean nombreCambiado = !cambiada.nombre().equals(actual.nombre());
        if (nombreCambiado && cuentas.existeNombreEnOtraCuenta(usuarioId, cambiada.nombre(), actual.id())) {
            throw ConflictoDeCuenta.nombreRepetido();
        }

        return cuentas.actualizar(usuarioId, cambiada);
    }

    /** Aplica sobre la cuenta solo los cambios que se pidieron; los nulos se dejan como están. */
    private static Cuenta aplicar(Cuenta cuenta, CambiosDeCuenta cambios) {
        Cuenta resultado = cuenta;
        if (cambios.nombre() != null) {
            resultado = resultado.renombrar(cambios.nombre());
        }
        if (cambios.archivada() != null) {
            resultado = cambios.archivada() ? resultado.archivar() : resultado.reactivar();
        }
        return resultado;
    }
}
