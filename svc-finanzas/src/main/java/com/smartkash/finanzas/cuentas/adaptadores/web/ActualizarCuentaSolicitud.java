package com.smartkash.finanzas.cuentas.adaptadores.web;

import com.smartkash.finanzas.cuentas.aplicacion.CambiosDeCuenta;
import com.smartkash.finanzas.cuentas.dominio.Cuenta;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de la solicitud para cambiar una cuenta: lo que envía quien consume la API.
 *
 * <p>Qué hace: describe la forma del JSON que se acepta y marca con anotaciones lo que Spring
 * debe comprobar antes de llamar al caso de uso. Los mensajes nunca repiten el valor recibido.</p>
 *
 * <p>Campos: {@code nombre} y {@code archivada} son opcionales, pero hay que enviar al menos uno;
 * {@code version} es obligatoria y es la que la persona recibió al leer la cuenta. Sirve para
 * detectar que alguien la cambió mientras tanto.</p>
 *
 * <p>Qué no admite: cualquier campo que no figure aquí se rechaza con un 400 antes de llegar a
 * esta clase, porque el servicio tiene activado el rechazo de campos desconocidos. En
 * particular, ni el dueño (se toma siempre del token) ni {@code predeterminada} (cambiar la
 * cuenta predeterminada no forma parte de esta ruta) ni el tipo o el saldo inicial, que no se
 * pueden cambiar.</p>
 *
 * <p>Por qué el nombre usa {@code @Pattern} y no {@code @NotBlank}: {@code @NotBlank} rechaza
 * también la ausencia del campo, y aquí no enviarlo es válido (significa "no cambiar el
 * nombre"). {@code @Pattern}, como casi todas las anotaciones, da por bueno un {@code null}, y
 * cuando el nombre sí llega exige al menos un carácter que no sea espacio.</p>
 *
 * <p>Por qué {@code Boolean} y {@code Long} y no sus primitivos: el objeto admite "no enviado"
 * ({@code null}) y el primitivo no. Con {@code long}, una versión ausente llegaría como 0 y
 * pasaría por buena.</p>
 *
 * @param nombre    nombre nuevo; si no se envía, no se cambia
 * @param archivada {@code true} para archivar, {@code false} para reactivar; si no se envía, no
 *                  se cambia
 * @param version   versión de la cuenta que la persona leyó; obligatoria y no negativa
 */
record ActualizarCuentaSolicitud(
        @Pattern(regexp = "(?s).*\\S.*", message = "El nombre no puede estar vacío")
        @Size(max = Cuenta.LARGO_MAXIMO_DEL_NOMBRE,
                message = "El nombre admite como máximo " + Cuenta.LARGO_MAXIMO_DEL_NOMBRE + " caracteres")
        String nombre,

        Boolean archivada,

        @NotNull(message = "La versión es obligatoria")
        @PositiveOrZero(message = "La versión no puede ser negativa")
        Long version) {

    /**
     * Comprueba que la solicitud pide al menos un cambio. Un cuerpo con solo la versión no
     * tiene nada que hacer y se rechaza con 400, en lugar de responder como si se hubiera
     * guardado algo.
     *
     * <p>Por qué es un método {@code is...}: la validación de Spring revisa también los métodos
     * que empiezan por {@code is} o {@code get}, y usa el resto del nombre ({@code conCambios})
     * como nombre del campo en el error.</p>
     *
     * @return {@code true} si llega el nombre, la marca de archivada o ambos
     */
    @AssertTrue(message = "Indica al menos un cambio: nombre o archivada")
    boolean isConCambios() {
        return nombre != null || archivada != null;
    }

    /**
     * Convierte la solicitud en el comando que entiende el caso de uso.
     *
     * @return los cambios pedidos y la versión leída
     */
    CambiosDeCuenta aCambios() {
        return new CambiosDeCuenta(nombre, archivada, version);
    }
}
