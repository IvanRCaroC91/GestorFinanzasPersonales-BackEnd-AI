package com.smartkash.asistente.ia;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registra las propiedades comunes de IA compartidas entre resúmenes y clasificación. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PropiedadesDeIa.class)
class ConfiguracionDeIa {
}
