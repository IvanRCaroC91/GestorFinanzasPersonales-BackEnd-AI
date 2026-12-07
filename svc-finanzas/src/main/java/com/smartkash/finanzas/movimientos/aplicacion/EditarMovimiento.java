package com.smartkash.finanzas.movimientos.aplicacion;

import com.smartkash.finanzas.categorias.dominio.CategoriaNoEncontrada;
import com.smartkash.finanzas.categorias.dominio.TipoDeCategoria;
import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import com.smartkash.finanzas.movimientos.dominio.Comercio;
import com.smartkash.finanzas.movimientos.dominio.ComercioNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeComercio;
import com.smartkash.finanzas.movimientos.dominio.ConflictoDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.EstadoDeMovimiento;
import com.smartkash.finanzas.movimientos.dominio.LineaDeGasto;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.MovimientoNoEncontrado;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida;
import com.smartkash.finanzas.movimientos.dominio.ReglaDeMovimientoIncumplida.Motivo;
import com.smartkash.finanzas.movimientos.dominio.TipoDeMovimiento;
import com.smartkash.finanzas.movimientos.puertos.RepositorioComercios;
import com.smartkash.finanzas.movimientos.puertos.RepositorioMovimientos;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Caso de uso: editar un ingreso o un gasto con control de versión.
 *
 * <p>Solo cambian los campos enviados. En un ingreso se pueden cambiar importe, fecha,
 * categoría, descripción y notas; en un gasto, comercio, fecha, descripción, notas y líneas, y su
 * importe se recalcula. Un movimiento anulado no se edita.</p>
 *
 * <p>Si el gasto pasa a un comercio que no existe, se crea con la categoría de la primera línea
 * que la indique. Si la descripción del gasto era el nombre del comercio anterior, pasa a ser el
 * del nuevo.</p>
 */
public class EditarMovimiento {

    private final RepositorioMovimientos movimientos;
    private final RepositorioComercios comercios;
    private final RepositorioCategorias categorias;
    private final Clock reloj;

    public EditarMovimiento(RepositorioMovimientos movimientos, RepositorioComercios comercios,
                            RepositorioCategorias categorias, Clock reloj) {
        this.movimientos = Objects.requireNonNull(movimientos, "El repositorio de movimientos es obligatorio");
        this.comercios = Objects.requireNonNull(comercios, "El repositorio de comercios es obligatorio");
        this.categorias = Objects.requireNonNull(categorias, "El repositorio de categorías es obligatorio");
        this.reloj = Objects.requireNonNull(reloj, "El reloj es obligatorio");
    }

    /**
     * @return el movimiento guardado, con la versión nueva; el actual si nada cambió
     * @throws MovimientoNoEncontrado       si no existe o es de otro usuario
     * @throws ConflictoDeMovimiento        si está anulado o la versión está desactualizada
     * @throws ReglaDeMovimientoIncumplida si se envían campos del otro tipo, la fecha no es válida
     *                                      o una categoría no es del tipo correcto
     * @throws CategoriaNoEncontrada        si una categoría no existe o es de otro usuario
     * @throws IllegalArgumentException     si un dato incumple las reglas del movimiento
     */
    public Movimiento editar(UUID usuarioId, UUID movimientoId, CambiosDeMovimiento cambios) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(movimientoId, "El movimiento es obligatorio");
        Objects.requireNonNull(cambios, "Los cambios son obligatorios");

        Movimiento actual = movimientos.buscar(usuarioId, movimientoId).orElseThrow(MovimientoNoEncontrado::new);
        if (actual.estado() == EstadoDeMovimiento.ANULADO) {
            throw ConflictoDeMovimiento.anulado();
        }
        if (actual.version() != cambios.version()) {
            throw ConflictoDeMovimiento.versionDesactualizada();
        }
        if (cambios.fecha() != null && !cambios.fecha().equals(actual.fecha())) {
            ReglasDeMovimientos.validarFecha(reloj, cambios.fecha());
        }

        Movimiento editado = actual.tipo() == TipoDeMovimiento.INGRESO
                ? editarIngreso(usuarioId, actual, cambios)
                : editarGasto(usuarioId, actual, cambios);
        if (editado.equals(actual)) {
            return actual;
        }
        return movimientos.actualizar(usuarioId, editado);
    }

    private Movimiento editarIngreso(UUID usuarioId, Movimiento actual, CambiosDeMovimiento cambios) {
        if (cambios.comercio() != null || cambios.lineas() != null) {
            throw new ReglaDeMovimientoIncumplida(Motivo.CAMPOS_DE_GASTO_EN_UN_INGRESO);
        }
        Movimiento editado = actual.conDatosDeIngreso(
                valorO(cambios.importe(), actual.importe()),
                valorO(cambios.fecha(), actual.fecha()),
                valorO(cambios.categoriaId(), actual.categoriaId()),
                valorO(cambios.descripcion(), actual.descripcion()),
                valorO(cambios.notas(), actual.notas()));
        if (!editado.categoriaId().equals(actual.categoriaId())) {
            ReglasDeCategorias.exigir(categorias, usuarioId, editado.categoriaId(), TipoDeCategoria.INGRESO);
        }
        return editado;
    }

    /*
     * Igual que en el registro, todo se valida antes de crear un comercio nuevo, para no dejarlo
     * creado si la edición se rechaza.
     */
    private Movimiento editarGasto(UUID usuarioId, Movimiento actual, CambiosDeMovimiento cambios) {
        if (cambios.importe() != null || cambios.categoriaId() != null) {
            throw new ReglaDeMovimientoIncumplida(Motivo.CAMPOS_DE_INGRESO_EN_UN_GASTO);
        }
        Set<UUID> validadas = new HashSet<>();
        if (cambios.lineas() != null) {
            cambios.lineas().stream().map(NuevaLinea::categoriaId).filter(Objects::nonNull)
                    .forEach(categoria -> exigirDeGasto(usuarioId, categoria, validadas));
        }

        Optional<Comercio> existente = cambios.comercio() == null
                ? Optional.of(comercios.buscar(usuarioId, actual.comercioId()).orElseThrow(ComercioNoEncontrado::new))
                : comercios.buscarPorNombre(usuarioId, cambios.comercio());
        Comercio comercio = existente.orElseGet(() -> comercioNuevo(cambios, actual));
        if (existente.isEmpty()) {
            exigirDeGasto(usuarioId, comercio.categoriaId(), validadas);
        }
        Movimiento editado = gastoEditado(actual, cambios, comercio);

        if (existente.isEmpty()) {
            Comercio creado = crearComercio(usuarioId, comercio);
            if (!creado.equals(comercio)) {
                editado = gastoEditado(actual, cambios, creado);
            }
        }
        return editado;
    }

    private static Movimiento gastoEditado(Movimiento actual, CambiosDeMovimiento cambios, Comercio comercio) {
        List<LineaDeGasto> lineas = cambios.lineas() == null ? actual.lineas()
                : ReglasDeMovimientos.lineas(cambios.lineas(), comercio.categoriaId());
        boolean descripcionEraElComercio = actual.descripcion().equals(actual.comercio());
        String descripcion = cambios.descripcion() != null ? cambios.descripcion()
                : descripcionEraElComercio ? comercio.nombre() : actual.descripcion();
        return actual.conDatosDeGasto(valorO(cambios.fecha(), actual.fecha()), comercio, descripcion,
                valorO(cambios.notas(), actual.notas()), lineas);
    }

    /** Comercio nuevo con la categoría de la primera línea que la indique. */
    private static Comercio comercioNuevo(CambiosDeMovimiento cambios, Movimiento actual) {
        UUID categoria = cambios.lineas() == null
                ? actual.lineas().getFirst().categoriaId()
                : cambios.lineas().stream().map(NuevaLinea::categoriaId).filter(Objects::nonNull)
                        .findFirst().orElse(null);
        if (categoria == null) {
            throw new ReglaDeMovimientoIncumplida(Motivo.CATEGORIA_DEL_COMERCIO_OBLIGATORIA);
        }
        return new Comercio(UUID.randomUUID(), cambios.comercio(), categoria, 0L);
    }

    /* Si otra petición crea a la vez el mismo comercio, se usa el que quedó guardado. */
    private Comercio crearComercio(UUID usuarioId, Comercio nuevo) {
        try {
            return comercios.guardar(usuarioId, nuevo);
        } catch (ConflictoDeComercio conflicto) {
            return comercios.buscarPorNombre(usuarioId, nuevo.nombre()).orElseThrow(() -> conflicto);
        }
    }

    private void exigirDeGasto(UUID usuarioId, UUID categoriaId, Set<UUID> validadas) {
        if (validadas.add(categoriaId)) {
            ReglasDeCategorias.exigir(categorias, usuarioId, categoriaId, TipoDeCategoria.GASTO);
        }
    }

    private static <T> T valorO(T enviado, T actual) {
        return enviado != null ? enviado : actual;
    }
}
