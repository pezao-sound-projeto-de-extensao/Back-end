package sound.pezao.backend.mensageria;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public abstract class PublicadorDeMensagens {

    public void publicar(String fila, Object mensagem) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    enviar(fila, mensagem);
                }
            });
            return;
        }

        enviar(fila, mensagem);
    }

    protected abstract void enviar(String fila, Object mensagem);
}
