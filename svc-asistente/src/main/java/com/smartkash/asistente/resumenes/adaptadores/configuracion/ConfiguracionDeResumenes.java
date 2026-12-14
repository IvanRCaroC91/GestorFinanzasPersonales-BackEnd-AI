package com.smartkash.asistente.resumenes.adaptadores.configuracion;

import com.smartkash.asistente.resumenes.adaptadores.ia.RedactorOllama;
import com.smartkash.asistente.resumenes.adaptadores.ia.RedactorSimulado;
import com.smartkash.asistente.resumenes.aplicacion.GenerarResumenDelMes;
import com.smartkash.asistente.resumenes.puertos.ConsentimientoDeIa;
import com.smartkash.asistente.resumenes.puertos.LecturaDeFinanzas;
import com.smartkash.asistente.resumenes.puertos.RedactorDeResumen;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Configuración de Spring del resumen del mes, a partir de las propiedades {@code smartkash.ia}. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PropiedadesDeIa.class)
class ConfiguracionDeResumenes {

    /** Con {@code ollama} usa el cliente que crea la configuración de Ollama; si no, el simulado. */
    @Bean
    RedactorDeResumen redactorDeResumen(PropiedadesDeIa propiedades, ObjectProvider<ChatModel> modelo) {
        return propiedades.proveedor() == PropiedadesDeIa.Proveedor.OLLAMA
                ? new RedactorOllama(modelo.getObject()) : new RedactorSimulado();
    }

    /** Consentimiento fijo por configuración, igual para todos, hasta que lo publique identidad. */
    @Bean
    ConsentimientoDeIa consentimientoDeIa(PropiedadesDeIa propiedades) {
        boolean concedido = propiedades.consentimiento() == PropiedadesDeIa.Consentimiento.CONCEDIDO;
        return usuarioId -> concedido;
    }

    @Bean
    GenerarResumenDelMes generarResumenDelMes(LecturaDeFinanzas lectura, ConsentimientoDeIa consentimiento,
                                              RedactorDeResumen redactor, PropiedadesDeIa propiedades) {
        return new GenerarResumenDelMes(lectura, consentimiento, redactor, propiedades.tiempoMaximo(),
                Clock.systemUTC());
    }
}
