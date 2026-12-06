package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeComercio;
import com.smartkash.finanzas.movimientos.dominio.LineaDeGasto;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida.Motivo;
import com.smartkash.finanzas.movimientos.puertos.RepositorioComercios;
import com.smartkash.finanzas.movimientos.puertos.RepositorioMovimientos;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Caso de uso: registrar un ingreso o un gasto manual.
 *
 * <p>El gasto se registra contra un comercio. Si el comercio no existe se crea con la categoría
 * por defecto indicada; si existe, esa categoría se propone a las líneas que no traen la suya.
 * Cambiar la categoría de una línea no cambia la del comercio.</p>
 */
public class RegistrarMovimiento {

    private static final int ANIOS_HACIA_ATRAS = 10;

    private final RepositorioMovimientos movimientos;
    private final RepositorioComercios comercios;
    private final RepositorioCategorias categorias;
    private final Clock reloj;

    public RegistrarMovimiento(RepositorioMovimientos movimientos, RepositorioComercios comercios,
                               RepositorioCategorias categorias, Clock reloj) {
        this.movimientos = Objects.requireNonNull(movimientos, "El repositorio de movimientos es obligatorio");
        this.comercios = Objects.requireNonNull(comercios, "El repositorio de comercios es obligatorio");
        this.categorias = Objects.requireNonNull(categorias, "El repositorio de categorías es obligatorio");
        this.reloj = Objects.requireNonNull(reloj, "El reloj es obligatorio");
    }

    /**
     * @throws CategoriaNoEncontrada        si la categoría no existe o es de otro usuario
     * @throws ReglaDeMovimientoIncumplida si la categoría no es de ingreso o la fecha no es válida
     */
    public Movimiento registrarIngreso(UUID usuarioId, NuevoIngreso ingreso) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(ingreso, "El ingreso es obligatorio");
        validarFecha(ingreso.fecha());
        Movimiento nuevo = Movimiento.ingreso(UUID.randomUUID(), ingreso.importe(), ingreso.fecha(),
                ingreso.categoriaId(), ingreso.descripcion(), ingreso.notas(), ahora());
        ReglasDeCategorias.exigir(categorias, usuarioId, ingreso.categoriaId(), TipoDeCategoria.INGRESO);
        return movimientos.guardar(usuarioId, nuevo);
    }

    /**
     * Todas las categorías y las líneas se validan antes de crear un comercio nuevo, para no
     * dejarlo creado si el gasto se rechaza.
     *
     * @throws CategoriaNoEncontrada        si alguna categoría no existe o es de otro usuario
     * @throws ReglaDeMovimientoIncumplida si una categoría no es de gasto, el comercio nuevo no trae
     *                                      categoría o la fecha no es válida
     * @throws IllegalArgumentException     si una línea o el gasto tienen datos fuera de las reglas
     */
    public Movimiento registrarGasto(UUID usuarioId, NuevoGasto gasto) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(gasto, "El gasto es obligatorio");
        Objects.requireNonNull(gasto.comercio(), "El comercio es obligatorio");
        Objects.requireNonNull(gasto.lineas(), "Las líneas son obligatorias");
        validarFecha(gasto.fecha());

        Optional<Comercio> existente = comercios.buscarPorNombre(usuarioId, gasto.comercio());
        Comercio comercio = existente.orElseGet(() -> comercioNuevo(gasto));
        Set<UUID> categoriasValidadas = new HashSet<>();
        if (existente.isEmpty()) {
            exigirDeGasto(usuarioId, comercio.categoriaId(), categoriasValidadas);
        }
        for (NuevaLinea linea : gasto.lineas()) {
            if (linea.categoriaId() != null) {
                exigirDeGasto(usuarioId, linea.categoriaId(), categoriasValidadas);
            }
        }
        Movimiento nuevo = Movimiento.gasto(UUID.randomUUID(), gasto.fecha(), comercio, gasto.descripcion(),
                gasto.notas(), lineas(gasto, comercio.categoriaId()), ahora());

        if (existente.isEmpty()) {
            Comercio creado = crearComercio(usuarioId, comercio);
            if (!creado.equals(comercio)) {
                nuevo = Movimiento.gasto(nuevo.id(), gasto.fecha(), creado, gasto.descripcion(),
                        gasto.notas(), lineas(gasto, creado.categoriaId()), nuevo.creadoEn());
            }
        }
        return movimientos.guardar(usuarioId, nuevo);
    }

    private static Comercio comercioNuevo(NuevoGasto gasto) {
        if (gasto.categoriaComercioId() == null) {
            throw new ReglaDeMovimientoIncumplida(Motivo.CATEGORIA_DEL_COMERCIO_OBLIGATORIA);
        }
        return new Comercio(UUID.randomUUID(), gasto.comercio(), gasto.categoriaComercioId(), 0L);
    }

    /*
     * Si dos peticiones crean a la vez el mismo comercio, la base de datos deja pasar solo una;
     * la otra recibe el conflicto de nombre y usa el comercio que acaba de crearse, con su
     * categoría por defecto.
     */
    private Comercio crearComercio(UUID usuarioId, Comercio nuevo) {
        try {
            return comercios.guardar(usuarioId, nuevo);
        } catch (ConflictoDeComercio conflicto) {
            return comercios.buscarPorNombre(usuarioId, nuevo.nombre()).orElseThrow(() -> conflicto);
        }
    }

    /** Construye las líneas numeradas; la que no trae categoría recibe la del comercio. */
    private static List<LineaDeGasto> lineas(NuevoGasto gasto, UUID categoriaDelComercio) {
        List<LineaDeGasto> lineas = new ArrayList<>();
        for (NuevaLinea linea : gasto.lineas()) {
            UUID categoria = linea.categoriaId() != null ? linea.categoriaId() : categoriaDelComercio;
            BigDecimal cantidad = linea.cantidad() != null ? linea.cantidad() : BigDecimal.ONE;
            lineas.add(new LineaDeGasto(UUID.randomUUID(), lineas.size() + 1, linea.descripcion(),
                    cantidad, linea.valorTotal(), categoria));
        }
        return lineas;
    }

    private void exigirDeGasto(UUID usuarioId, UUID categoriaId, Set<UUID> validadas) {
        if (validadas.add(categoriaId)) {
            ReglasDeCategorias.exigir(categorias, usuarioId, categoriaId, TipoDeCategoria.GASTO);
        }
    }

    private void validarFecha(LocalDate fecha) {
        Objects.requireNonNull(fecha, "La fecha es obligatoria");
        LocalDate hoy = LocalDate.now(reloj.withZone(Movimiento.ZONA_CONTABLE));
        if (fecha.isAfter(hoy)) {
            throw new ReglaDeMovimientoIncumplida(Motivo.FECHA_FUTURA);
        }
        if (fecha.isBefore(hoy.minusYears(ANIOS_HACIA_ATRAS))) {
            throw new ReglaDeMovimientoIncumplida(Motivo.FECHA_DEMASIADO_ANTIGUA);
        }
    }

    private Instant ahora() {
        return reloj.instant();
    }
}
