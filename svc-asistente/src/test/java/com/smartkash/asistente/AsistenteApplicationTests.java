package com.smartkash.asistente;

import com.netflix.discovery.EurekaClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Comprueba que el servicio arranca por sí solo, sin base de datos ni servidor de Eureka. */
@SpringBootTest
class AsistenteApplicationTests extends PruebaConContenedores {

    @Autowired
    private ApplicationContext contexto;

    /** El servicio conecta a su base de datos y aplica las migraciones al arrancar. */
    @Test
    void el_servicio_arranca_con_base_de_datos() {
        assertThat(contexto.getBeanNamesForType(DataSource.class)).hasSize(1);
    }

    /** Las pruebas no intentan registrarse en ningún servidor de descubrimiento. */
    @Test
    void el_cliente_de_eureka_no_existe_en_las_pruebas() {
        assertThat(contexto.getBeanNamesForType(EurekaClient.class)).isEmpty();
    }
}
