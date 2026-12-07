package com.smartkash.finanzas.sugerencias.adaptadores.configuracion;

import com.smartkash.finanzas.sugerencias.adaptadores.consentimiento.ConsentimientoPorConfiguracion;
import com.smartkash.finanzas.sugerencias.adaptadores.ia.ProveedorSimulado;
import com.smartkash.finanzas.sugerencias.aplicacion.SugerirCategorias;
import com.smartkash.finanzas.sugerencias.puertos.CatalogoDeCategorias;
import com.smartkash.finanzas.sugerencias.puertos.ConsultaDeConsentimiento;
import com.smartkash.finanzas.sugerencias.puertos.CuotaDeIa;
import com.smartkash.finanzas.sugerencias.puertos.ProveedorDeSugerencias;
import com.smartkash.finanzas.sugerencias.puertos.ReglasDeComercio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Configuración de Spring de la sugerencia de categoría. Elige el proveedor de IA y el
 * consentimiento según {@link PropiedadesDeIa} e instancia el caso de uso, que no depende del
 * framework, con los límites configurados y el reloj del sistema.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PropiedadesDeIa.class)
class ConfiguracionDeSugerencias {

    private static final Logger LOG = LoggerFactory.getLogger(ConfiguracionDeSugerencias.class);

    @Bean
    ProveedorDeSugerencias proveedorDeSugerencias(PropiedadesDeIa propiedades) {
        return switch (propiedades.proveedor()) {
            case SIMULADO -> new ProveedorSimulado();
        };
    }

    @Bean
    ConsultaDeConsentimiento consultaDeConsentimiento(PropiedadesDeIa propiedades) {
        boolean concedido = propiedades.consentimiento() == PropiedadesDeIa.Consentimiento.CONCEDIDO;
        if (concedido) {
            LOG.warn("El consentimiento de IA está concedido a todos los usuarios por configuración; "
                    + "solo es válido en pruebas y demostraciones");
        }
        return new ConsentimientoPorConfiguracion(concedido);
    }

    @Bean
    SugerirCategorias sugerirCategorias(CatalogoDeCategorias catalogo, ReglasDeComercio reglas,
                                        ConsultaDeConsentimiento consentimiento, CuotaDeIa cuota,
                                        ProveedorDeSugerencias proveedor, PropiedadesDeIa propiedades) {
        return new SugerirCategorias(catalogo, reglas, consentimiento, cuota, proveedor, propiedades.limites(),
                Clock.systemUTC());
    }
}
