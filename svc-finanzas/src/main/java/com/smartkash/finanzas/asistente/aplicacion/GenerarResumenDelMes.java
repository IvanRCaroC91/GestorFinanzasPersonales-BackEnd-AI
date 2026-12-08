package com.smartkash.finanzas.asistente.aplicacion;

import com.smartkash.finanzas.asistente.dominio.ConsentimientoIaRequerido;
import com.smartkash.finanzas.asistente.dominio.HechosDelMes;
import com.smartkash.finanzas.asistente.dominio.OrigenDeResumen;
import com.smartkash.finanzas.asistente.dominio.PlantillaDeResumen;
import com.smartkash.finanzas.asistente.dominio.Resumen;
import com.smartkash.finanzas.asistente.dominio.VerificadorDeCifras;
import com.smartkash.finanzas.asistente.puertos.ConsentimientoDeIa;
import com.smartkash.finanzas.asistente.puertos.RedactorDeResumen;
import com.smartkash.finanzas.informes.dominio.GastoDeCategoria;
import com.smartkash.finanzas.informes.puertos.LecturaDeInformes;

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
 * <p>Orden: exige el consentimiento de IA, calcula los hechos con las lecturas de informes y pide
 * el texto al redactor con un tiempo máximo. Si el redactor falla, tarda o menciona una cifra que
 * no está en los hechos, el texto se descarta y se usa la plantilla.</p>
 */
public final class GenerarResumenDelMes {

    private final LecturaDeInformes lectura;
    private final ConsentimientoDeIa consentimiento;
    private final RedactorDeResumen redactor;
    private final Duration tiempoMaximo;
    private final Clock reloj;

    /**
     * Crea el caso de uso con sus puertos.
     *
     * @param lectura        lecturas agregadas del área de informes
     * @param consentimiento autorización de uso de IA
     * @param redactor       proveedor de IA que redacta
     * @param tiempoMaximo   espera máxima por el texto del redactor
     * @param reloj          reloj con el que se fecha el resumen
     */
    public GenerarResumenDelMes(LecturaDeInformes lectura, ConsentimientoDeIa consentimiento,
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
     */
    public Resumen generar(UUID usuarioId, YearMonth mes) {
        Objects.requireNonNull(usuarioId, "El usuario es obligatorio");
        Objects.requireNonNull(mes, "El mes es obligatorio");
        if (!consentimiento.usoDeIaAutorizado(usuarioId)) {
            throw new ConsentimientoIaRequerido();
        }
        HechosDelMes hechos = calcularHechos(usuarioId, mes);
        Optional<String> deLaIa = redactarConTiempoMaximo(hechos)
                .filter(texto -> !texto.isBlank() && texto.length() <= Resumen.LARGO_MAXIMO_DEL_TEXTO)
                .filter(texto -> VerificadorDeCifras.soloCifrasDe(texto, hechos));
        return new Resumen(UUID.randomUUID(), mes,
                deLaIa.orElseGet(() -> PlantillaDeResumen.redactar(hechos)),
                deLaIa.isPresent() ? OrigenDeResumen.IA : OrigenDeResumen.PLANTILLA,
                hechos, Resumen.DESCARGO, reloj.instant());
    }

    private HechosDelMes calcularHechos(UUID usuarioId, YearMonth mes) {
        int previos = HechosDelMes.MESES_DEL_PROMEDIO;
        List<List<GastoDeCategoria>> anteriores = IntStream.rangeClosed(1, previos)
                .mapToObj(i -> lectura.gastoPorCategoria(usuarioId, mes.minusMonths(i), false))
                .toList();
        return HechosDelMes.calcular(lectura.evolucion(usuarioId, mes.minusMonths(previos), mes),
                lectura.gastoPorCategoria(usuarioId, mes, false), anteriores);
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
