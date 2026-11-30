package com.smartkash.finanzas.cuentas.adaptadores.web;

import com.smartkash.finanzas.cuentas.aplicacion.NuevaCuenta;
import com.smartkash.finanzas.cuentas.dominio.Cuenta;
import com.smartkash.finanzas.cuentas.dominio.TipoDeCuenta;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Cuerpo de la solicitud para crear una cuenta: lo que envía quien consume la API.
 *
 * <p>Qué hace: describe la forma del JSON que se acepta y marca con anotaciones lo que Spring
 * debe comprobar antes de llamar al caso de uso. Cada mensaje de error está pensado para
 * mostrarse junto al campo que falló y nunca repite el valor recibido.</p>
 *
 * <p>Qué no admite: cualquier campo que no figure aquí se rechaza con un 400 antes de llegar a
 * esta clase, porque el servicio tiene activado el rechazo de campos desconocidos. En
 * particular, el dueño de la cuenta no se puede enviar: se toma siempre del token.</p>
 *
 * <p>Por qué repite reglas que ya existen en {@link Cuenta}: estas comprobaciones dan un
 * mensaje por campo y los reúnen todos en una sola respuesta; las de {@code Cuenta} garantizan
 * que ninguna cuenta inválida exista, venga de donde venga. Los números salen de las
 * constantes de {@code Cuenta} para que las dos capas no se contradigan nunca.</p>
 *
 * <p>Por qué {@code predeterminada} es {@code Boolean} y no {@code boolean}: el objeto admite
 * "no enviado" ({@code null}), el primitivo no. El campo es opcional, y si falta se entiende
 * que la cuenta no es la predeterminada.</p>
 *
 * @param tipo           clase de cuenta
 * @param nombre         nombre visible
 * @param saldoInicial   saldo en la fecha de inicio; puede ser negativo o cero
 * @param fechaInicio    fecha desde la que se calcula el saldo, en formato {@code AAAA-MM-DD}
 * @param predeterminada si debe ser la cuenta por defecto; si no se envía, se entiende que no
 */
record CrearCuentaSolicitud(
        @NotNull(message = "El tipo de cuenta es obligatorio")
        TipoDeCuenta tipo,

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = Cuenta.LARGO_MAXIMO_DEL_NOMBRE,
                message = "El nombre admite como máximo " + Cuenta.LARGO_MAXIMO_DEL_NOMBRE + " caracteres")
        String nombre,

        @NotNull(message = "El saldo inicial es obligatorio")
        @Digits(integer = Cuenta.DIGITOS_ENTEROS_DEL_SALDO, fraction = Cuenta.DECIMALES_DEL_SALDO,
                message = "El saldo inicial admite como máximo " + Cuenta.DIGITOS_ENTEROS_DEL_SALDO
                        + " dígitos enteros y " + Cuenta.DECIMALES_DEL_SALDO + " decimales")
        BigDecimal saldoInicial,

        @NotNull(message = "La fecha de inicio es obligatoria")
        LocalDate fechaInicio,

        Boolean predeterminada) {

    /**
     * Convierte la solicitud en los datos que entiende el caso de uso.
     *
     * @return los datos de la cuenta nueva; si no se indicó la predeterminada, es {@code false}
     */
    NuevaCuenta aNuevaCuenta() {
        return new NuevaCuenta(tipo, nombre, saldoInicial, fechaInicio, Boolean.TRUE.equals(predeterminada));
    }
}
