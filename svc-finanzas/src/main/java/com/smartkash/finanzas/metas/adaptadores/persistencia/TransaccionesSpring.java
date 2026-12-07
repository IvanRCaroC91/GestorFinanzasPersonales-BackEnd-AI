package com.smartkash.finanzas.metas.adaptadores.persistencia;

import com.smartkash.finanzas.metas.puertos.Transacciones;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Supplier;

/**
 * Implementa las transacciones con {@link TransactionTemplate} de Spring: abre una transacción,
 * ejecuta el trabajo y la confirma, o la deshace si el trabajo lanza una excepción.
 */
@Component
class TransaccionesSpring implements Transacciones {

    private final TransactionTemplate plantilla;

    TransaccionesSpring(PlatformTransactionManager gestor) {
        this.plantilla = new TransactionTemplate(gestor);
    }

    @Override
    public <T> T ejecutar(Supplier<T> trabajo) {
        return plantilla.execute(estado -> trabajo.get());
    }
}
