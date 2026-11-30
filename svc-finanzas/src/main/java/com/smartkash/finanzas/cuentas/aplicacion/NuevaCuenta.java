package com.smartkash.finanzas.cuentas.aplicacion;

import com.smartkash.finanzas.cuentas.dominio.TipoDeCuenta;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Datos necesarios para crear una cuenta, tal como los entiende el caso de uso.
 *
 * <p>No incluye el identificador (lo asigna el caso de uso), ni el estado de archivada (una
 * cuenta nueva nunca nace archivada), ni el dueño (llega por separado, tomado del token). No
 * valida nada: las reglas viven en {@code Cuenta}, que se construye a partir de estos datos.</p>
 *
 * <p>Por qué existe aparte de la solicitud web: este es el idioma del caso de uso y aquella el
 * del JSON. Si mañana cambia el JSON, este record y el caso de uso no se enteran.</p>
 *
 * @param tipo           clase de cuenta
 * @param nombre         nombre visible
 * @param saldoInicial   saldo en la fecha de inicio
 * @param fechaInicio    fecha desde la que se calcula el saldo
 * @param predeterminada si debe ser la cuenta sugerida por defecto
 */
public record NuevaCuenta(
        TipoDeCuenta tipo,
        String nombre,
        BigDecimal saldoInicial,
        LocalDate fechaInicio,
        boolean predeterminada) {
}
