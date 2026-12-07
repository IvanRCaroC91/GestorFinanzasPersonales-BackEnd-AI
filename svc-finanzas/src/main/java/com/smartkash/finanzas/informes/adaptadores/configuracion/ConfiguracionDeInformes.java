package com.smartkash.finanzas.informes.adaptadores.configuracion;

import com.smartkash.finanzas.categorias.puertos.RepositorioCategorias;
import com.smartkash.finanzas.informes.aplicacion.ConsultarDetalleDeCategoria;
import com.smartkash.finanzas.informes.aplicacion.ConsultarDistribucion;
import com.smartkash.finanzas.informes.aplicacion.ConsultarEjecucionDelMes;
import com.smartkash.finanzas.informes.aplicacion.ConsultarEvolucion;
import com.smartkash.finanzas.informes.aplicacion.ConsultarResumenDelMes;
import com.smartkash.finanzas.informes.puertos.LecturaDeInformes;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuración de Spring del área de informes: instancia los casos de uso de consulta con la
 * implementación del puerto de lectura.
 */
@Configuration(proxyBeanMethods = false)
class ConfiguracionDeInformes {

    @Bean
    ConsultarEjecucionDelMes consultarEjecucionDelMes(LecturaDeInformes lectura) {
        return new ConsultarEjecucionDelMes(lectura);
    }

    @Bean
    ConsultarDistribucion consultarDistribucion(LecturaDeInformes lectura) {
        return new ConsultarDistribucion(lectura);
    }

    @Bean
    ConsultarDetalleDeCategoria consultarDetalleDeCategoria(LecturaDeInformes lectura,
                                                            RepositorioCategorias categorias) {
        return new ConsultarDetalleDeCategoria(lectura, categorias);
    }

    @Bean
    ConsultarResumenDelMes consultarResumenDelMes(LecturaDeInformes lectura) {
        return new ConsultarResumenDelMes(lectura);
    }

    @Bean
    ConsultarEvolucion consultarEvolucion(LecturaDeInformes lectura) {
        return new ConsultarEvolucion(lectura);
    }
}
