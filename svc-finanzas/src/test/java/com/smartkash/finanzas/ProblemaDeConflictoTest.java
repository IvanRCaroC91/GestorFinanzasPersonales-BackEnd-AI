package com.smartkash.finanzas;

import com.smartkash.nucleo.web.errores.Problemas;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Comprueba el error de conflicto de la fábrica compartida {@link Problemas}.
 *
 * <p>Por qué está aquí y no en {@code nucleo-web}: ese módulo todavía no tiene dependencias de
 * pruebas, y añadirlas queda fuera de esta fase. Este servicio es el primero que usa el
 * conflicto, así que lo prueba desde fuera, como lo usará.</p>
 */
class ProblemaDeConflictoTest {

    /**
     * El conflicto es un 409 con su tipo y título fijos, la explicación recibida y el código
     * que permite a la pantalla reaccionar sin leer el texto.
     */
    @Test
    void crea_un_409_con_tipo_titulo_detalle_y_codigo() {
        ProblemDetail problema = Problemas.conflicto("Ya tienes una cuenta con ese nombre.", "NOMBRE_REPETIDO");

        assertThat(problema.getStatus()).isEqualTo(409);
        assertThat(problema.getType()).isEqualTo(URI.create("/problemas/conflicto"));
        assertThat(problema.getTitle()).isEqualTo("Conflicto con el estado actual");
        assertThat(problema.getDetail()).isEqualTo("Ya tienes una cuenta con ese nombre.");
        assertThat(problema.getProperties()).containsEntry(Problemas.CODIGO, "NOMBRE_REPETIDO");
    }
}
