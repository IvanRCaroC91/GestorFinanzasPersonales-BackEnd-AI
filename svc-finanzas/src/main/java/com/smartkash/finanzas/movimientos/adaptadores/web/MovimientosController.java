package com.smartkash.finanzas.movimientos.adaptadores.web;

import com.smartkash.finanzas.movimientos.aplicacion.AnularMovimiento;
import com.smartkash.finanzas.movimientos.aplicacion.BuscarMovimientos;
import com.smartkash.finanzas.movimientos.aplicacion.ConsultarMovimiento;
import com.smartkash.finanzas.movimientos.aplicacion.EditarMovimiento;
import com.smartkash.finanzas.movimientos.aplicacion.EliminarMovimiento;
import com.smartkash.finanzas.movimientos.aplicacion.RegistrarMovimiento;
import com.smartkash.finanzas.movimientos.dominio.Movimiento;
import com.smartkash.finanzas.movimientos.dominio.TipoDeMovimiento;
import com.smartkash.finanzas.movimientos.puertos.FiltroDeMovimientos;
import com.smartkash.nucleo.web.errores.ErrorCampo;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Expone los ingresos y gastos del usuario autenticado en {@code /api/v1/movimientos}.
 * El propietario se obtiene siempre del token, nunca del cuerpo ni de la ruta.
 */
@RestController
@RequestMapping(MovimientosController.RUTA)
class MovimientosController {

    static final String RUTA = "/api/v1/movimientos";

    /** Tamaño de página cuando el cliente no lo indica. */
    private static final String TAMANO_POR_DEFECTO = "20";

    private final RegistrarMovimiento registrarMovimiento;
    private final ConsultarMovimiento consultarMovimiento;
    private final BuscarMovimientos buscarMovimientos;
    private final EditarMovimiento editarMovimiento;
    private final AnularMovimiento anularMovimiento;
    private final EliminarMovimiento eliminarMovimiento;

    MovimientosController(RegistrarMovimiento registrarMovimiento, ConsultarMovimiento consultarMovimiento,
                          BuscarMovimientos buscarMovimientos, EditarMovimiento editarMovimiento,
                          AnularMovimiento anularMovimiento, EliminarMovimiento eliminarMovimiento) {
        this.registrarMovimiento = registrarMovimiento;
        this.consultarMovimiento = consultarMovimiento;
        this.buscarMovimientos = buscarMovimientos;
        this.editarMovimiento = editarMovimiento;
        this.anularMovimiento = anularMovimiento;
        this.eliminarMovimiento = eliminarMovimiento;
    }

    /**
     * Busca en el historial del usuario, del más reciente al más antiguo. Todos los filtros son
     * opcionales; las fechas van en formato {@code AAAA-MM-DD} y ambas se incluyen.
     */
    @GetMapping
    PaginaDeMovimientosRespuesta buscar(
            @AuthenticationPrincipal Jwt token,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) TipoDeMovimiento tipo,
            @RequestParam(required = false) UUID categoriaId,
            @RequestParam(required = false) UUID comercioId,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = TAMANO_POR_DEFECTO) int tamano) {
        SolicitudInvalida.siHay(erroresDePaginacion(pagina, tamano));
        FiltroDeMovimientos filtro = new FiltroDeMovimientos(desde, hasta, tipo, categoriaId, comercioId);
        return PaginaDeMovimientosRespuesta.de(buscarMovimientos.buscar(duenoDe(token), filtro, pagina, tamano));
    }

    /** Registra un ingreso o un gasto y responde 201 con su ubicación. */
    @PostMapping
    ResponseEntity<MovimientoRespuesta> registrar(@AuthenticationPrincipal Jwt token,
                                                  @Valid @RequestBody RegistrarMovimientoSolicitud solicitud) {
        SolicitudInvalida.siHay(solicitud.erroresSegunElTipo());
        UUID dueno = duenoDe(token);
        Movimiento registrado = solicitud.tipo() == TipoDeMovimiento.INGRESO
                ? registrarMovimiento.registrarIngreso(dueno, solicitud.comoIngreso())
                : registrarMovimiento.registrarGasto(dueno, solicitud.comoGasto());
        return ResponseEntity.created(URI.create(RUTA + "/" + registrado.id()))
                .body(MovimientoRespuesta.de(registrado));
    }

    /** Devuelve un movimiento con sus líneas. */
    @GetMapping("/{id}")
    MovimientoRespuesta consultar(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        return MovimientoRespuesta.de(consultarMovimiento.consultar(duenoDe(token), id));
    }

    /**
     * Edita los campos enviados del movimiento si la versión coincide con la guardada, y
     * responde 200 con el movimiento y su versión nueva.
     */
    @PatchMapping("/{id}")
    MovimientoRespuesta editar(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
                               @Valid @RequestBody EditarMovimientoSolicitud solicitud) {
        SolicitudInvalida.siHay(solicitud.erroresDeContenido());
        return MovimientoRespuesta.de(editarMovimiento.editar(duenoDe(token), id, solicitud.comoCambios()));
    }

    /** Anula el movimiento con su motivo y responde 200 con el movimiento anulado. */
    @PostMapping("/{id}/anulacion")
    MovimientoRespuesta anular(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
                               @Valid @RequestBody AnularMovimientoSolicitud solicitud) {
        return MovimientoRespuesta.de(anularMovimiento.anular(duenoDe(token), id, solicitud.motivo()));
    }

    /** Elimina el movimiento con sus líneas y responde 204. */
    @DeleteMapping("/{id}")
    ResponseEntity<Void> eliminar(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        eliminarMovimiento.eliminar(duenoDe(token), id);
        return ResponseEntity.noContent().build();
    }

    private static List<ErrorCampo> erroresDePaginacion(int pagina, int tamano) {
        List<ErrorCampo> errores = new ArrayList<>();
        if (pagina < 0) {
            errores.add(new ErrorCampo("pagina", "La página empieza en 0"));
        }
        if (tamano < 1 || tamano > BuscarMovimientos.TAMANO_MAXIMO) {
            errores.add(new ErrorCampo("tamano",
                    "El tamaño debe estar entre 1 y " + BuscarMovimientos.TAMANO_MAXIMO));
        }
        return errores;
    }

    private static UUID duenoDe(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
