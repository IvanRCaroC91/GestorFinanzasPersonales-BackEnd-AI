package com.smartkash.finanzas.sugerencias.dominio;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * Carga mínima que se envía al proveedor de IA. Estos campos son todo lo que sale del servicio:
 * nunca viajan el usuario, su nombre, su correo, su documento, sus cuentas, sus notas ni el NIT.
 *
 * <p>Se construye con {@link #minimizar}. El constructor rechaza cualquier texto sin depurar, así
 * que no puede existir una solicitud con datos personales aunque alguien la arme a mano.</p>
 *
 * @param descripcion       descripción depurada
 * @param comercio          comercio depurado, o {@code null}
 * @param tipo              tipo del movimiento
 * @param importeAproximado importe redondeado a dos cifras significativas
 * @param candidatas        categorías del usuario del mismo tipo, con el nombre depurado; al menos una
 */
public record SolicitudAlProveedor(String descripcion, String comercio, TipoDeMovimiento tipo,
                                   BigDecimal importeAproximado, List<CategoriaCandidata> candidatas) {

    private static final MathContext DOS_CIFRAS = new MathContext(2, RoundingMode.HALF_UP);

    public SolicitudAlProveedor {
        Objects.requireNonNull(descripcion, "La descripción es obligatoria");
        Objects.requireNonNull(tipo, "El tipo es obligatorio");
        Objects.requireNonNull(importeAproximado, "El importe es obligatorio");
        candidatas = List.copyOf(candidatas);
        if (candidatas.isEmpty()) {
            throw new IllegalArgumentException("Debe haber al menos una categoría candidata");
        }
        boolean todoDepurado = DepuradorDeTexto.estaDepurado(descripcion)
                && DepuradorDeTexto.estaDepurado(comercio)
                && candidatas.stream().allMatch(c -> DepuradorDeTexto.estaDepurado(c.nombre()));
        if (!todoDepurado) {
            throw new IllegalArgumentException("La solicitud al proveedor solo admite texto depurado");
        }
    }

    /**
     * Construye la carga mínima a partir de la consulta: depura los textos, aproxima el importe y
     * deja fuera el NIT.
     *
     * @param consulta   lo que pidió el usuario
     * @param candidatas categorías del usuario del tipo de la consulta; al menos una
     * @return la solicitud lista para el proveedor
     */
    public static SolicitudAlProveedor minimizar(ConsultaDeSugerencia consulta, List<CategoriaCandidata> candidatas) {
        List<CategoriaCandidata> depuradas = candidatas.stream()
                .map(c -> new CategoriaCandidata(c.id(), DepuradorDeTexto.depurar(c.nombre())))
                .toList();
        return new SolicitudAlProveedor(
                DepuradorDeTexto.depurar(consulta.descripcion()),
                DepuradorDeTexto.depurar(consulta.comercio()),
                consulta.tipo(),
                aproximar(consulta.importe()),
                depuradas);
    }

    /**
     * Redondea el importe a dos cifras significativas: conserva el orden de magnitud, que es lo
     * que ayuda a clasificar, sin revelar el valor exacto. Por ejemplo, 45.321,50 pasa a 45.000.
     */
    public static BigDecimal aproximar(BigDecimal importe) {
        BigDecimal redondeado = importe.round(DOS_CIFRAS);
        return redondeado.scale() < 0 ? redondeado.setScale(0, RoundingMode.UNNECESSARY) : redondeado;
    }
}
