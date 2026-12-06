package com.smartkash.finanzas.presupuestos.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/**
 * Presupuesto mensual de una categoría de gasto.
 * El límite es positivo y se normaliza a dos decimales.
 *
 * @param version contador de cambios usado para el control de concurrencia optimista
 */

public record Presupuesto(UUID id, UUID categoriaId, YearMonth mes, BigDecimal limite, long version) {

    public static final int DECIMALES_DEL_LIMITE = 2;
    public static final int DIGITOS_ENTEROS_DEL_LIMITE = 12;

    public Presupuesto{

        Objects.requireNonNull(id, "El identificador es obligatorio");
        Objects.requireNonNull(categoriaId, "La categoría es obligatoria");
        Objects.requireNonNull(mes, "El mes es obligatorio");

        limite = normalizar(limite);
        if(version < 0){
            throw new IllegalArgumentException("La versión no puede ser negativa");
        }
    }

    /** Devuelve una copia con el nuevo límite; el resto de campos no cambia. */
    public Presupuesto conLimite(BigDecimal nuevoLimite){
        return new Presupuesto(id, categoriaId, mes, nuevoLimite, version);
    }


    private static BigDecimal normalizar(BigDecimal valor) {
        Objects.requireNonNull(valor, "El límite es obligatorio");
        BigDecimal conDecimales;
        try {
            conDecimales = valor.setScale(DECIMALES_DEL_LIMITE, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException error) {
            throw new IllegalArgumentException(
                    "El límite admite como máximo " + DECIMALES_DEL_LIMITE + " decimales");
        }
        if (conDecimales.signum() <= 0) {
            throw new IllegalArgumentException("El límite debe ser mayor que cero");
        }
        if (conDecimales.precision() - conDecimales.scale() > DIGITOS_ENTEROS_DEL_LIMITE) {
            throw new IllegalArgumentException(
                    "El límite admite como máximo " + DIGITOS_ENTEROS_DEL_LIMITE + " dígitos enteros");
        }
        return conDecimales;
    }
}
