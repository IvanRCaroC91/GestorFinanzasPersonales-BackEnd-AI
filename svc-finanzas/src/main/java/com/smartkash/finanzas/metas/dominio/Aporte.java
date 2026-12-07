package com.smartkash.finanzas.metas.dominio;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Aporte o retiro que se quiere registrar en una meta.
 *
 * @param importe siempre positivo, con dos decimales; el sentido lo da {@code tipo}
 * @param fecha   día en que se apartó o se retiró el dinero
 */
public record Aporte(TipoDeAporte tipo, BigDecimal importe, LocalDate fecha) {

    public Aporte {
        Objects.requireNonNull(tipo, "El tipo es obligatorio");
        importe = Dinero.positivo(importe, "El importe");
        Objects.requireNonNull(fecha, "La fecha es obligatoria");
    }

    /** Importe con el signo de su efecto sobre lo aportado: negativo si es un retiro. */
    BigDecimal efecto() {
        return tipo == TipoDeAporte.APORTE ? importe : importe.negate();
    }

    /**
     * Resumen SHA-256 en hexadecimal del contenido del aporte. Sirve para saber si un reintento
     * con la misma clave de idempotencia trae el mismo contenido. Como el importe ya tiene dos
     * decimales, {@code 1000} y {@code 1000.00} dan la misma huella.
     */
    public String huella() {
        String contenido = tipo + "|" + importe.toPlainString() + "|" + fecha;
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256").digest(contenido.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumen);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("Toda máquina Java incluye SHA-256", error);
        }
    }
}
