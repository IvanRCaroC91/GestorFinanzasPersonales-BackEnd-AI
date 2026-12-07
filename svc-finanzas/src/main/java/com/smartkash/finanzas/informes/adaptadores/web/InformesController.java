package com.smartkash.finanzas.informes.adaptadores.web;

import com.smartkash.finanzas.informes.aplicacion.ConsultarDetalleDeCategoria;
import com.smartkash.finanzas.informes.aplicacion.ConsultarDistribucion;
import com.smartkash.finanzas.informes.aplicacion.ConsultarEjecucionDelMes;
import com.smartkash.finanzas.informes.aplicacion.ConsultarEvolucion;
import com.smartkash.finanzas.informes.aplicacion.ConsultarResumenDelMes;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/**
 * Expone las consultas del mes del usuario autenticado: el resumen, la ejecución de sus
 * presupuestos, la distribución de su gasto por categoría, los productos de una categoría y la
 * evolución de doce meses. El mes es obligatorio y va como {@code AAAA-MM}. El propietario se
 * obtiene siempre del token.
 */
@RestController
class InformesController {

    private final ConsultarEjecucionDelMes consultarEjecucion;
    private final ConsultarDistribucion consultarDistribucion;
    private final ConsultarDetalleDeCategoria consultarDetalle;
    private final ConsultarResumenDelMes consultarResumen;
    private final ConsultarEvolucion consultarEvolucion;

    InformesController(ConsultarEjecucionDelMes consultarEjecucion, ConsultarDistribucion consultarDistribucion,
                       ConsultarDetalleDeCategoria consultarDetalle, ConsultarResumenDelMes consultarResumen,
                       ConsultarEvolucion consultarEvolucion) {
        this.consultarEjecucion = consultarEjecucion;
        this.consultarDistribucion = consultarDistribucion;
        this.consultarDetalle = consultarDetalle;
        this.consultarResumen = consultarResumen;
        this.consultarEvolucion = consultarEvolucion;
    }

    /** Ingresos, gastos y balance del mes, saldo de las cuentas y disponible tras compromisos. */
    @GetMapping("/api/v1/dashboard/resumen")
    ResumenDelMesRespuesta resumen(@AuthenticationPrincipal Jwt token, @RequestParam YearMonth mes) {
        return ResumenDelMesRespuesta.de(consultarResumen.consultar(duenoDe(token), mes));
    }

    /** Ingresos y gastos de los doce meses que terminan en el indicado, con sus variaciones. */
    @GetMapping("/api/v1/dashboard/evolucion")
    EvolucionRespuesta evolucion(@AuthenticationPrincipal Jwt token, @RequestParam YearMonth mes) {
        return EvolucionRespuesta.de(consultarEvolucion.consultar(duenoDe(token), mes));
    }

    /** Ejecución de cada presupuesto del mes y gasto fuera de ellos. */
    @GetMapping("/api/v1/presupuestos/ejecucion")
    EjecucionDelMesRespuesta ejecucion(@AuthenticationPrincipal Jwt token, @RequestParam YearMonth mes) {
        return EjecucionDelMesRespuesta.de(consultarEjecucion.consultar(duenoDe(token), mes));
    }

    /** Gasto del mes por categoría, de mayor a menor, con su participación. */
    @GetMapping("/api/v1/dashboard/distribucion")
    List<ParteDeDistribucionRespuesta> distribucion(@AuthenticationPrincipal Jwt token,
                                                    @RequestParam YearMonth mes,
                                                    @RequestParam(defaultValue = "false") boolean incluirVacias) {
        return consultarDistribucion.consultar(duenoDe(token), mes, incluirVacias).partes().stream()
                .map(ParteDeDistribucionRespuesta::de)
                .toList();
    }

    /** Productos del mes de una categoría propia, con su comercio. */
    @GetMapping("/api/v1/dashboard/categorias/{id}/detalle")
    DetalleDeCategoriaRespuesta detalle(@AuthenticationPrincipal Jwt token, @PathVariable UUID id,
                                        @RequestParam YearMonth mes) {
        return DetalleDeCategoriaRespuesta.de(consultarDetalle.consultar(duenoDe(token), id, mes));
    }

    private static UUID duenoDe(Jwt token) {
        return UUID.fromString(token.getSubject());
    }
}
