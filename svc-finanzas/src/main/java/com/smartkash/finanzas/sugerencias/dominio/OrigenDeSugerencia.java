package com.smartkash.finanzas.sugerencias.dominio;

/**
 * De dónde sale una sugerencia de categoría. Viaja al cliente para que muestre, por ejemplo,
 * «Tu regla» o «Sugerida por IA».
 */
public enum OrigenDeSugerencia {

    /** Regla del propio usuario: la categoría por defecto del comercio. */
    REGLA_USUARIO,
    /** Regla aprendida para el NIT del emisor. Reservado: todavía no se produce. */
    REGLA_NIT,
    /** Respuesta del proveedor de IA, validada contra las categorías del usuario. */
    IA,
    /** Sin sugerencia: el usuario elige la categoría a mano. */
    NINGUNA
}
