package com.smartkash.asistente.clasificacion.adaptadores.configuracion;

import com.smartkash.asistente.clasificacion.adaptadores.ia.ProveedorOllama;
import com.smartkash.asistente.clasificacion.adaptadores.ia.ProveedorSimulado;
import com.smartkash.asistente.clasificacion.aplicacion.ClasificarMovimiento;
import com.smartkash.asistente.clasificacion.aplicacion.LimitesDeIa;
import com.smartkash.asistente.clasificacion.puertos.ConsultaDeConsentimiento;
import com.smartkash.asistente.clasificacion.puertos.CuotaDeIa;
import com.smartkash.asistente.clasificacion.puertos.ProveedorDeClasificacion;
import com.smartkash.asistente.ia.PropiedadesDeIa;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Configuración de Spring de la clasificación de movimientos con IA. */
@Configuration(proxyBeanMethods = false)
class ConfiguracionDeClasificacion {

    private static final Logger LOG = LoggerFactory.getLogger(ConfiguracionDeClasificacion.class);

    @Bean
    ProveedorDeClasificacion proveedorDeClasificacion(PropiedadesDeIa propiedades, ObjectProvider<ChatModel> modelo) {
        return switch (propiedades.proveedor()) {
            case SIMULADO -> new ProveedorSimulado();
            case OLLAMA -> new ProveedorOllama(modelo.getObject());
        };
    }

    @Bean
    ConsultaDeConsentimiento consultaDeConsentimiento(PropiedadesDeIa propiedades) {
        boolean concedido = propiedades.consentimiento() == PropiedadesDeIa.Consentimiento.CONCEDIDO;
        if (concedido) {
            LOG.warn("El consentimiento de IA está concedido a todos los usuarios por configuración; "
                    + "solo es válido en pruebas y demostraciones");
        }
        return usuarioId -> concedido;
    }

    @Bean
    ClasificarMovimiento clasificarMovimiento(ConsultaDeConsentimiento consentimiento, CuotaDeIa cuota,
                                              ProveedorDeClasificacion proveedor, PropiedadesDeIa propiedades) {
        LimitesDeIa limites = new LimitesDeIa(propiedades.sugerenciasDiarias(), propiedades.tiempoMaximo());
        return new ClasificarMovimiento(consentimiento, cuota, proveedor, limites, Clock.systemUTC());
    }
}
