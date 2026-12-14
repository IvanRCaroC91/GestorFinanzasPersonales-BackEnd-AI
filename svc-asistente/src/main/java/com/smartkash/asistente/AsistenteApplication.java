package com.smartkash.asistente;

import com.smartkash.nucleo.web.errores.ManejadorErroresComun;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * Servicio de asistente de SmartKash.
 *
 * <p>Redacta el resumen del mes con las cifras que lee del servicio de finanzas y clasifica
 * movimientos con IA. Valida los tokens de acceso que emite el servicio de identidad y guarda
 * únicamente la cuota diaria de uso de IA.</p>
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
