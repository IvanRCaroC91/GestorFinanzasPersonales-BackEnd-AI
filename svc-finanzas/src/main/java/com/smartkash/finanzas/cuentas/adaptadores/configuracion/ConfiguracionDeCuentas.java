package com.smartkash.finanzas.cuentas.adaptadores.configuracion;

import com.smartkash.finanzas.cuentas.aplicacion.ActualizarCuenta;
import com.smartkash.finanzas.cuentas.aplicacion.ConsultarCuentas;
import com.smartkash.finanzas.cuentas.aplicacion.CrearCuenta;
import com.smartkash.finanzas.cuentas.puertos.RepositorioCuentas;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Crea los casos de uso de cuentas y los entrega a Spring.
 *
 * <p>Por qué existe: los casos de uso no llevan anotaciones de Spring, para seguir siendo Java puro.
 * Esta clase, que sí es de Spring, los construye con las piezas que necesitan.</p>
 */
@Configuration(proxyBeanMethods = false)
class ConfiguracionDeCuentas {

    @Bean
    ConsultarCuentas consultarCuentas(RepositorioCuentas cuentas) {
        return new ConsultarCuentas(cuentas);
    }

    /**
     * Crea el caso de uso de alta de cuentas con el mismo puerto; Spring le entrega el
     * adaptador JPA.
     *
     * @param cuentas el puerto de acceso a las cuentas
     * @return el caso de uso listo para el controlador
     */
    @Bean
    CrearCuenta crearCuenta(RepositorioCuentas cuentas) {
        return new CrearCuenta(cuentas);
    }

    /**
     * Crea el caso de uso de cambios en una cuenta (renombrar, archivar, reactivar) con el mismo
     * puerto; Spring le entrega el adaptador JPA, que es quien controla la versión al guardar.
     *
     * @param cuentas el puerto de acceso a las cuentas
     * @return el caso de uso listo para el controlador
     */
    @Bean
    ActualizarCuenta actualizarCuenta(RepositorioCuentas cuentas) {
        return new ActualizarCuenta(cuentas);
    }
}