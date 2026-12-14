package com.smartkash.asistente.resumenes.aplicacion;

import com.smartkash.asistente.resumenes.dominio.ConsentimientoIaRequerido;
import com.smartkash.asistente.resumenes.dominio.GastoDeCategoria;
import com.smartkash.asistente.resumenes.dominio.HechosDelMes;
import com.smartkash.asistente.resumenes.dominio.MesDeEvolucion;
import com.smartkash.asistente.resumenes.dominio.OrigenDeResumen;
import com.smartkash.asistente.resumenes.dominio.PlantillaDeResumen;
import com.smartkash.asistente.resumenes.dominio.Resumen;
import com.smartkash.asistente.resumenes.dominio.VerificadorDeCifras;
import com.smartkash.asistente.resumenes.puertos.ConsentimientoDeIa;
import com.smartkash.asistente.resumenes.puertos.FinanzasNoDisponible;
import com.smartkash.asistente.resumenes.puertos.LecturaDeFinanzas;
import com.smartkash.asistente.resumenes.puertos.RedactorDeResumen;

import java.time.Clock;
import java.time.Duration;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;

/**
 * Caso de uso: generar el resumen del mes en lenguaje sencillo. Solo lee datos y no guarda nada.
 *
 * <p>Orden: exige el consentimiento de IA, calcula los hechos con los agregados de finanzas y
 * pide el texto al redactor con un tiempo máximo. Si el redactor falla, tarda o menciona una cifra que
 * no está en los hechos, el texto se descarta y se usa la plantilla.</p>
 */
public final class GenerarResumenDelMes {

    private final LecturaDeFinanzas lectura;
    private final ConsentimientoDeIa consentimiento;
    private final RedactorDeResumen redactor;
    private final Duration tiempoMaximo;
    private final Clock reloj;

    /**
     * Crea el caso de uso con sus puertos.
     *
     * @param lectura        agregados del usuario que guarda finanzas
     * @param consentimiento autorización de uso de IA
     * @param redactor       proveedor de IA que redacta
     * @param tiempoMaximo   espera máxima por el texto del redactor
     * @param reloj          reloj con el que se fecha el resumen
     */
    public GenerarResumenDelMes(LecturaDeFinanzas lectura, ConsentimientoDeIa consentimiento,
                                RedactorDeResumen redactor, Duration tiempoMaximo, Clock reloj) {
        this.lectura = Objects.requireNonNull(lectura);
        this.consentimiento = Objects.requireNonNull(consentimiento);
        this.redactor = Objects.requireNonNull(redactor);
        this.tiempoMaximo = Objects.requireNonNull(tiempoMaximo);
        this.reloj = Objects.requireNonNull(reloj);
    }

    /**
     * Genera el resumen de un mes del usuario.
     *
     * @param usuarioId propietario, tomado del token
     * @param mes       mes a resumir
     * @return el resumen, redactado por la IA o por la plantilla
     * @throws ConsentimientoIaRequerido si el usuario no autorizó el uso de IA
     * @throws FinanzasNoDisponible      si no se pueden obtener sus cifras
     */
    public Resumen generar(UUID usuarioId, YearMonth mes) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(mes, "El mes es obligatorio");
        if (!consentimiento.usoDeIaAutorizado(usuarioId)) {
            throw new ConsentimientoIaRequerido();
        }
        HechosDelMes hechos = calcularHechos(mes);
        Optional<String> deLaIa = redactarConTiempoMaximo(hechos)
                .filter(texto -> !texto.isBlank() && texto.length() <= Resumen.LARGO_MAXIMO_DEL_TEXTO)
                .filter(texto -> VerificadorDeCifras.soloCifrasDe(texto, hechos));
        return new Resumen(UUID.randomUUID(), mes,
                deLaIa.orElseGet(() -> PlantillaDeResumen.redactar(hechos)),
                deLaIa.isPresent() ? OrigenDeResumen.IA : OrigenDeResumen.PLANTILLA,
                hechos, Resumen.DESCARGO, reloj.instant());
    }

    private HechosDelMes calcularHechos(YearMonth mes) {
        int previos = HechosDelMes.MESES_DEL_PROMEDIO;
        List<MesDeEvolucion> evolucion = lectura.ultimosMeses(mes, previos + 1);
        List<GastoDeCategoria> delMes = lectura.gastoPorCategoria(mes);
        List<List<GastoDeCategoria>> anteriores = IntStream.rangeClosed(1, previos)
                .mapToObj(i -> lectura.gastoPorCategoria(mes.minusMonths(i)))
                .toList();
        return HechosDelMes.calcular(evolucion, delMes, anteriores);
    }

    /** Pide el texto en un hilo virtual y deja de esperar al llegar al tiempo máximo. */
    private Optional<String> redactarConTiempoMaximo(HechosDelMes hechos) {
        ExecutorService hilo = Executors.newVirtualThreadPerTaskExecutor();
        Future<String> texto = hilo.submit(() -> redactor.redactar(hechos));
        try {
            return Optional.ofNullable(texto.get(tiempoMaximo.toMillis(), TimeUnit.MILLISECONDS));
        } catch (ExecutionException | TimeoutException error) {
            texto.cancel(true);
            return Optional.empty();
        } catch (InterruptedException error) {
            texto.cancel(true);
            Thread.currentThread().interrupt();
            return Optional.empty();
        } finally {
            hilo.shutdownNow();
        }
    }
}
