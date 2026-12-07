package com.smartkash.finanzas.metas.adaptadores.configuracion;

import com.smartkash.finanzas.metas.aplicacion.ConsultarMetas;
import com.smartkash.finanzas.metas.aplicacion.CrearMeta;
import com.smartkash.finanzas.metas.aplicacion.RegistrarAporte;
import com.smartkash.finanzas.metas.puertos.RegistroDeIdempotencia;
import com.smartkash.finanzas.metas.puertos.RepositorioMetas;
import com.smartkash.finanzas.metas.puertos.Transacciones;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Configuración de Spring del área de metas de ahorro. Instancia los casos de uso, que no
 * dependen del framework, con las implementaciones de los puertos y el reloj del sistema.
 */
@Configuration(proxyBeanMethods = false)
class ConfiguracionDeMetas {

    @Bean
    ConsultarMetas consultarMetas(RepositorioMetas metas) {
        return new ConsultarMetas(metas, Clock.systemUTC());
    }

    @Bean
    CrearMeta crearMeta(RepositorioMetas metas) {
        return new CrearMeta(metas, Clock.systemUTC());
    }

    @Bean
    RegistrarAporte registrarAporte(RepositorioMetas metas, RegistroDeIdempotencia idempotencia,
                                    Transacciones transacciones) {
        return new RegistrarAporte(metas, idempotencia, transacciones, Clock.systemUTC());
    }
}
