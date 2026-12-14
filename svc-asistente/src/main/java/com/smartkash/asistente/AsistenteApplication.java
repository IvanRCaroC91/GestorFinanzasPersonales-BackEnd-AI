package com.smartkash.asistente;

import com.smartkash.nucleo.web.errores.ManejadorErroresComun;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * Servicio de asistente de SmartKash.
 *
 * <p>Valida los tokens de acceso que emite el servicio de identidad y se registra en Eureka. No
 * tiene base de datos ni rutas de negocio.</p>
 *
 * <p>Importa el manejador de errores común de {@code nucleo-web}, que queda fuera del paquete que
 * Spring escanea.</p>
 */
@SpringBootApplication
@Import(ManejadorErroresComun.class)
public class AsistenteApplication {

    /**
     * Arranca el servicio.
     *
     * @param args argumentos de la línea de comandos
     */
    public static void main(String[] args) {
        SpringApplication.run(AsistenteApplication.class, args);
    }
}
