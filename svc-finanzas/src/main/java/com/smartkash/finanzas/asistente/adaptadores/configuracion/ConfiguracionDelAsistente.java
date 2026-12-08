package com.smartkash.finanzas.asistente.adaptadores.configuracion;

import com.smartkash.finanzas.asistente.adaptadores.ia.RedactorOllama;
import com.smartkash.finanzas.asistente.adaptadores.ia.RedactorSimulado;
import com.smartkash.finanzas.asistente.aplicacion.GenerarResumenDelMes;
import com.smartkash.finanzas.asistente.puertos.ConsentimientoDeIa;
import com.smartkash.finanzas.asistente.puertos.RedactorDeResumen;
import com.smartkash.finanzas.informes.puertos.LecturaDeInformes;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;

/**
 * Configuración de Spring del resumen del mes. Usa las mismas propiedades que la sugerencia de
 * categoría: {@code smartkash.ia.proveedor}, {@code smartkash.ia.consentimiento} y
 * {@code smartkash.ia.tiempo-maximo}.
 */
@Configuration(proxyBeanMethods = false)
class ConfiguracionDelAsistente {

    /** Con {@code ollama} usa el cliente que crea la configuración de Ollama; si no, el simulado. */
    @Bean
    RedactorDeResumen redactorDeResumen(@Value("${smartkash.ia.proveedor}") String proveedor,
                                        ObjectProvider<ChatModel> modelo) {
        return "ollama".equalsIgnoreCase(proveedor) ? new RedactorOllama(modelo.getObject()) : new RedactorSimulado();
    }

    /** Consentimiento fijo por configuración, igual para todos, hasta que lo publique identidad. */
    @Bean
    ConsentimientoDeIa consentimientoDeIa(@Value("${smartkash.ia.consentimiento}") String consentimiento) {
        boolean concedido = "concedido".equalsIgnoreCase(consentimiento);
        return usuarioId -> concedido;
    }

    @Bean
    GenerarResumenDelMes generarResumenDelMes(LecturaDeInformes lectura, ConsentimientoDeIa consentimiento,
                                              RedactorDeResumen redactor,
                                              @Value("${smartkash.ia.tiempo-maximo}") Duration tiempoMaximo) {
        return new GenerarResumenDelMes(lectura, consentimiento, redactor, tiempoMaximo, Clock.systemUTC());
    }
}
