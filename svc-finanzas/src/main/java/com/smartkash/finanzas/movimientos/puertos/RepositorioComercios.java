package com.smartkash.finanzas.movimientos.puertos;

import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.dominio.ComercioNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeComercio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de salida para guardar y consultar comercios. Todas las operaciones se limitan al
 * propietario indicado.
 */
public interface RepositorioComercios {

    /**
     * Lista los comercios del usuario.
     *
     * @param texto si no es {@code null}, solo los que lo contienen en el nombre, sin distinguir mayúsculas
     */
    List<Comercio> listar(UUID usuarioId, String texto);

    /** Busca un comercio del usuario; vacío si no existe o es de otro. */
    Optional<Comercio> buscar(UUID usuarioId, UUID comercioId);

    /** Busca un comercio del usuario por su nombre, sin distinguir mayúsculas. */
    Optional<Comercio> buscarPorNombre(UUID usuarioId, String nombre);

    /**
     * Guarda un comercio nuevo.
     *
     * @throws ConflictoDeComercio si el usuario ya tiene un comercio con ese nombre
     */
    Comercio guardar(UUID usuarioId, Comercio comercio);

    /**
     * Guarda el cambio de categoría con control de versión.
     *
     * @throws ComercioNoEncontrado si no existe o no es del usuario
     * @throws ConflictoDeComercio  si la versión está desactualizada
     */
    Comercio actualizar(UUID usuarioId, Comercio comercio);
}
