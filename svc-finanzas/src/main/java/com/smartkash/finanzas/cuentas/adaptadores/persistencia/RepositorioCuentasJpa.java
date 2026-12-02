package com.smartkash.finanzas.cuentas.adaptadores.persistencia;

import com.smartkash.finanzas.cuentas.dominio.ConflictoDeCuenta;
import com.smartkash.finanzas.cuentas.dominio.Cuenta;
import com.smartkash.finanzas.cuentas.dominio.CuentaNoEncontrada;
import com.smartkash.finanzas.cuentas.dominio.TipoDeCuenta;
import com.smartkash.finanzas.cuentas.puertos.RepositorioCuentas;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Implementa el puerto de cuentas usando JPA.
 *
 * <p>Qué hace: pide y guarda filas a través de {@link CuentasSpringData} y las convierte en
 * objetos de negocio. Es el único sitio que conoce las dos formas de una cuenta: la de la
 * tabla y la del dominio.</p>
 *
 * <p>Regla: toda consulta lleva el dueño en la propia condición; nunca se filtra después en
 * memoria.</p>
 *
 * <p>Qué es {@code @Repository}: registra esta clase en Spring y le añade la traducción de los
 * errores de persistencia a las excepciones de Spring.</p>
 */
@Repository
class RepositorioCuentasJpa implements RepositorioCuentas {

    /** Nombre del índice único de nombres, definido en la migración. */
    private static final String INDICE_DE_NOMBRE = "ix_cuentas_nombre";

    /** Nombre del índice único de cuenta predeterminada, definido en la migración. */
    private static final String INDICE_DE_PREDETERMINADA = "ix_cuentas_predeterminada";

    private final CuentasSpringData cuentas;

    /**
     * Crea el adaptador con las consultas sobre la tabla.
     *
     * @param cuentas las consultas sobre la tabla; la entrega Spring
     */
    RepositorioCuentasJpa(CuentasSpringData cuentas) {
        this.cuentas = cuentas;
    }

    @Override
    public List<Cuenta> buscarCuentasUsuario(UUID usuarioId, boolean incluirArchivadas) {
        List<CuentaEntidad> filas = incluirArchivadas
                ? cuentas.findByUsuarioRefOrderByNombreAsc(usuarioId)
                : cuentas.findByUsuarioRefAndArchivadaFalseOrderByNombreAsc(usuarioId);
        return filas.stream()
                .map(RepositorioCuentasJpa::aDominio)
                .toList();
    }

    @Override
    public Optional<Cuenta> buscar(UUID usuarioId, UUID cuentaId) {
        return cuentas.findByIdAndUsuarioRef(cuentaId, usuarioId).map(RepositorioCuentasJpa::aDominio);
    }

    @Override
    public boolean existeNombre(UUID usuarioId, String nombre) {
        return cuentas.existsByUsuarioRefAndNombreIgnoreCase(usuarioId, nombre);
    }

    @Override
    public boolean existeNombreEnOtraCuenta(UUID usuarioId, String nombre, UUID cuentaPropia) {
        return cuentas.existsByUsuarioRefAndNombreIgnoreCaseAndIdNot(usuarioId, nombre, cuentaPropia);
    }

    @Override
    public boolean existePredeterminada(UUID usuarioId) {
        return cuentas.existsByUsuarioRefAndPredeterminadaTrue(usuarioId);
    }

    /**
     * Guarda la cuenta y, si un índice único de la base de datos la rechaza, lo convierte en el
     * conflicto de negocio que corresponde.
     *
     * <p>Por qué hace falta si el caso de uso ya comprobó antes: si dos peticiones simultáneas
     * pasan la comprobación a la vez, solo el índice único impide la segunda. Así esa carrera
     * recibe la misma respuesta que el caso normal.</p>
     *
     * <p>La fila sale con la versión a {@code null}, que es como Spring Data reconoce una fila
     * nueva; Hibernate la inserta con la versión 0.</p>
     */
    @Override
    public Cuenta guardar(UUID usuarioId, Cuenta cuenta) {
        try {
            return aDominio(cuentas.save(aEntidad(usuarioId, cuenta, null)));
        } catch (DataIntegrityViolationException error) {
            throw traducir(error);
        }
    }

    /**
     * Guarda los cambios de una cuenta existente con control de versión, y traduce los rechazos
     * de la base de datos a conflictos de negocio.
     *
     * <p>Cómo funciona, paso a paso:</p>
     * <ol>
     *   <li>Comprueba que la cuenta existe y es del dueño indicado. Sin este paso, una llamada
     *       con la cuenta de otra persona la reescribiría a nombre de quien llama.</li>
     *   <li>Construye la fila con los datos nuevos y la versión que se leyó, y se la entrega a
     *       JPA. JPA carga la fila actual y compara versiones: si no coinciden, lanza el error
     *       de bloqueo optimista sin escribir nada. Si coinciden, ejecuta {@code UPDATE ...
     *       WHERE id = ? AND version = ?} y sube la versión; si otro cambio se coló entre la
     *       lectura y la escritura, ese {@code UPDATE} no encuentra la fila y el error es el
     *       mismo.</li>
     *   <li>El error de bloqueo optimista se convierte en el conflicto de versión
     *       desactualizada; el del índice único de nombres, en el de nombre repetido. Los dos
     *       conservan el fallo original como causa, para el registro del servidor. Cualquier
     *       otra violación sale sin cambios: es un error real del programa.</li>
     * </ol>
     *
     * <p>Transacción: este método es la frontera de su propia transacción
     * ({@code @Transactional}), y la escritura se fuerza con flush dentro del {@code try},
     * así que los errores salen aquí y se traducen. Los casos de uso no abren transacciones,
     * de modo que la confirmación ocurre al salir de este método. No debe envolverse en una
     * transacción más amplia: si lo hiciera, la confirmación real ocurriría fuera de aquí, y
     * cualquier fallo que solo apareciera al confirmar llegaría sin traducir, como un error
     * 500, en lugar del 409 que corresponde.</p>
     */
    @Override
    @Transactional
    public Cuenta actualizar(UUID usuarioId, Cuenta cuenta) {
        if (!cuentas.existsByIdAndUsuarioRef(cuenta.id(), usuarioId)) {
            throw new CuentaNoEncontrada();
        }
        try {
            return aDominio(cuentas.saveAndFlush(aEntidad(usuarioId, cuenta, cuenta.version())));
        } catch (OptimisticLockingFailureException error) {
            throw ConflictoDeCuenta.versionDesactualizada(error);
        } catch (DataIntegrityViolationException error) {
            throw traducir(error);
        }
    }

    /**
     * Convierte un fallo de integridad de la base de datos en el conflicto de negocio que le
     * corresponde, según el índice único que se violó. Si es otra clase de violación (por
     * ejemplo, un tipo fuera de la lista permitida), devuelve el fallo sin cambios: es un error
     * real del programa y debe verse como tal.
     *
     * <p>Por qué se busca el nombre del índice en el texto: el mensaje de PostgreSQL siempre
     * incluye el nombre de la restricción, también cuando el servidor está en otro idioma.</p>
     */
    private static RuntimeException traducir(DataIntegrityViolationException error) {
        String causa = String.valueOf(error.getMostSpecificCause().getMessage());
        if (causa.contains(INDICE_DE_NOMBRE)) {
            return ConflictoDeCuenta.nombreRepetido(error);
        }
        if (causa.contains(INDICE_DE_PREDETERMINADA)) {
            return ConflictoDeCuenta.predeterminadaExistente(error);
        }
        return error;
    }

    /** Convierte una fila de la tabla en la cuenta del negocio. */
    private static Cuenta aDominio(CuentaEntidad fila) {
        return new Cuenta(
                fila.id(),
                TipoDeCuenta.valueOf(fila.tipo()),
                fila.nombre(),
                fila.saldoInicial(),
                fila.fechaInicio(),
                fila.predeterminada(),
                fila.archivada(),
                fila.version());
    }

    /**
     * Convierte la cuenta del negocio en la fila que se guardará, a nombre del dueño.
     *
     * @param version {@code null} para una fila nueva; la versión leída para guardar cambios
     */
    private static CuentaEntidad aEntidad(UUID usuarioId, Cuenta cuenta, Long version) {
        return new CuentaEntidad(
                cuenta.id(),
                usuarioId,
                cuenta.tipo().name(),
                cuenta.nombre(),
                cuenta.saldoInicial(),
                cuenta.fechaInicio(),
                cuenta.predeterminada(),
                cuenta.archivada(),
                version);
    }
}
