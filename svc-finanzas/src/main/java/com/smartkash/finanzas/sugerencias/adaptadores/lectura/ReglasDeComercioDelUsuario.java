package com.smartkash.finanzas.sugerencias.adaptadores.lectura;

import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.puertos.LecturaDeComercios;
import com.smartkash.finanzas.sugerencias.puertos.ReglasDeComercio;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Obtiene la regla del usuario, la categoría por defecto de su comercio, a partir del puerto de
 * lectura de comercios.
 */
@Component
class ReglasDeComercioDelUsuario implements ReglasDeComercio {

    private final LecturaDeComercios comercios;

    ReglasDeComercioDelUsuario(LecturaDeComercios comercios) {
        this.comercios = comercios;
    }

    @Override
    public Optional<UUID> categoriaPorDefecto(UUID usuarioId, String nombreDeComercio) {
        return comercios.buscarPorNombre(usuarioId, nombreDeComercio).map(Comercio::categoriaId);
    }
}
