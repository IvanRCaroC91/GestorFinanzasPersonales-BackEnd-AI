package com.smartkash.finanzas;

import com.smartkash.nucleo.web.errores.Problemas;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Comprueba el error de recurso no encontrado de la fábrica compartida {@link Problemas}.
 *
 * <p>Por qué está aquí y no en {@code nucleo-web}: por la misma razón que la prueba del
 * conflicto, ese módulo todavía no tiene dependencias de pruebas. Este servicio es el primero
 * que lo usa, así que lo prueba desde fuera, como lo usará.</p>
 */
class ProblemaNoEncontradoTest {

    /**
     * El error es un 404 con su tipo y título fijos y la explicación recibida. No lleva
     * código: "no está" no tiene variantes que la pantalla deba distinguir.
     */
    @Test
    void crea_un_404_con_tipo_titulo_y_detalle() {
        ProblemDetail problema = Problemas.noEncontrado("No encontramos esa cuenta.");

        assertThat(problema.getStatus()).isEqualTo(404);
        assertThat(problema.getType()).isEqualTo(URI.create("/problemas/no-encontrado"));
        assertThat(problema.getTitle()).isEqualTo("Recurso no encontrado");
        assertThat(problema.getDetail()).isEqualTo("No encontramos esa cuenta.");
        assertThat(problema.getProperties()).isNullOrEmpty();
    }
}
