package com.smartkash.asistente.clasificacion.dominio;

import com.smartkash.asistente.ia.DepuradorDeTexto;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * Carga mínima que se envía al proveedor de IA. Nunca viajan el usuario, su correo, su teléfono ni
 * números identificadores largos.
 *
 * @param descripcion       descripción depurada
 * @param comercio          comercio depurado, o {@code null}
 * @param tipo              tipo del movimiento
 * @param importeAproximado importe redondeado a dos cifras significativas
 * @param candidatas        categorías candidatas con el nombre depurado; al menos una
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
     * Construye la carga mínima a partir de la consulta: depura los textos y aproxima el importe.
     *
     * @param consulta datos recibidos para clasificar; con al menos una categoría candidata
     * @return la solicitud lista para el proveedor
     */
    public static SolicitudAlProveedor minimizar(ConsultaDeClasificacion consulta) {
        List<CategoriaCandidata> depuradas = consulta.categorias().stream()
                .map(c -> new CategoriaCandidata(c.id(), DepuradorDeTexto.depurar(c.nombre())))
                .toList();
        return new SolicitudAlProveedor(
                DepuradorDeTexto.depurar(consulta.descripcion()),
                DepuradorDeTexto.depurar(consulta.comercio()),
                consulta.tipo(),
                aproximar(consulta.importe()),
                depuradas);
    }

    /** Redondea el importe a dos cifras significativas para conservar solo el orden de magnitud. */
    public static BigDecimal aproximar(BigDecimal importe) {
        BigDecimal redondeado = importe.round(DOS_CIFRAS);
        return redondeado.scale() < 0 ? redondeado.setScale(0, RoundingMode.UNNECESSARY) : redondeado;
    }
}
