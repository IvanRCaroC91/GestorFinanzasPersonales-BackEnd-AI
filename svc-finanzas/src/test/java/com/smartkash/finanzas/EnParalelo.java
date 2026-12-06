package com.smartkash.finanzas;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Ejecuta la misma tarea en varios hilos que arrancan a la vez, para reproducir peticiones
 * simultáneas en las pruebas de concurrencia.
 */
public final class EnParalelo {

    private static final long ESPERA_MAXIMA_SEGUNDOS = 60;

    private EnParalelo() {
    }

    /**
     * Resultado de una ejecución en paralelo.
     *
     * @param exitos  cantidad de hilos que terminaron sin excepción
     * @param errores excepciones lanzadas por el resto de hilos
     */
    public record Resultado(int exitos, List<Throwable> errores) {
    }

    /**
     * Lanza la tarea en {@code hilos} hilos liberados a la vez y espera a que todos terminen.
     *
     * @throws IllegalStateException si algún hilo no termina dentro del tiempo máximo
     */
    public static Resultado ejecutar(int hilos, Runnable tarea) {
        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService ejecutor = Executors.newFixedThreadPool(hilos);
        try {
            List<Future<?>> futuros = new ArrayList<>();
            for (int i = 0; i < hilos; i++) {
                futuros.add(ejecutor.submit(() -> {
                    salida.await();
                    tarea.run();
                    return null;
                }));
            }
            salida.countDown();

            int exitos = 0;
            List<Throwable> errores = new ArrayList<>();
            for (Future<?> futuro : futuros) {
                try {
                    futuro.get(ESPERA_MAXIMA_SEGUNDOS, TimeUnit.SECONDS);
                    exitos++;
                } catch (ExecutionException error) {
                    errores.add(error.getCause());
                }
            }
            return new Resultado(exitos, errores);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(error);
        } catch (TimeoutException error) {
            throw new IllegalStateException("Un hilo no terminó a tiempo", error);
        } finally {
            ejecutor.shutdownNow();
        }
    }
}
