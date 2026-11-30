package com.smartkash.finanzas.cuentas.adaptadores.persistencia;

import com.smartkash.finanzas.cuentas.dominio.ConflictoDeCuenta;
import com.smartkash.finanzas.cuentas.dominio.Cuenta;
import com.smartkash.finanzas.cuentas.dominio.TipoDeCuenta;
import com.smartkash.finanzas.cuentas.puertos.RepositorioCuentas;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import java.util.List;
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
    public List<Cuenta> buscarCuentasUsuario(UUID usuarioId) {
        return cuentas.findByUsuarioRefOrderByNombreAsc(usuarioId).stream()
                .map(RepositorioCuentasJpa::aDominio)
                .toList();
    }

    @Override
    public boolean existeNombre(UUID usuarioId, String nombre) {
        return cuentas.existsByUsuarioRefAndNombreIgnoreCase(usuarioId, nombre);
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
     */
    @Override
    public Cuenta guardar(UUID usuarioId, Cuenta cuenta) {
        try {
            return aDominio(cuentas.save(aEntidad(usuarioId, cuenta)));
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
                fila.archivada());
    }

    /** Convierte la cuenta del negocio en la fila que se guardará, a nombre del dueño. */
    private static CuentaEntidad aEntidad(UUID usuarioId, Cuenta cuenta) {
        return new CuentaEntidad(
                cuenta.id(),
                usuarioId,
                cuenta.tipo().name(),
                cuenta.nombre(),
                cuenta.saldoInicial(),
                cuenta.fechaInicio(),
                cuenta.predeterminada(),
                cuenta.archivada());
    }
}
