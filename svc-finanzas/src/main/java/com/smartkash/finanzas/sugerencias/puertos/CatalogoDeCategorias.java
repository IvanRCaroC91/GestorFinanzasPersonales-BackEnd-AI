package com.smartkash.finanzas.sugerencias.puertos;

import com.smartkash.finanzas.sugerencias.dominio.CategoriaCandidata;
import com.smartkash.finanzas.sugerencias.dominio.TipoDeMovimiento;

import java.util.List;
import java.util.UUID;

/**
 * Puerto de lectura de las categorías entre las que se puede sugerir. Solo consulta: nunca crea
 * ni siembra categorías, porque pedir una sugerencia no debe modificar ningún dato.
 */
public interface CatalogoDeCategorias {

    /**
     * Devuelve las categorías del usuario de ese tipo.
     *
     * @param usuarioId propietario, tomado del token
     * @param tipo      tipo del movimiento a clasificar
     * @return las categorías candidatas; vacía si el usuario no tiene ninguna de ese tipo
     */
    List<CategoriaCandidata> candidatas(UUID usuarioId, TipoDeMovimiento tipo);
}
