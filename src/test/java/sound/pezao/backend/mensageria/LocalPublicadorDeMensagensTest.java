package sound.pezao.backend.mensageria;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import sound.pezao.backend.config.RabbitMQConfig;
import sound.pezao.backend.mensageria.email.EmailMensagem;
import sound.pezao.backend.service.EnvioEmailService;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@DisplayName("Testes para LocalPublicadorDeMensagens")
class LocalPublicadorDeMensagensTest {

    private final EnvioEmailService envioEmailService = mock(EnvioEmailService.class);
    private final LocalPublicadorDeMensagens publicador =
            new LocalPublicadorDeMensagens(envioEmailService, new SyncTaskExecutor());
    private final EmailMensagem mensagem = new EmailMensagem("ana@email.com", "Assunto", "Corpo");

    @AfterEach
    void encerrarTransacaoSimulada() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("Fora de transação, deve enviar o e-mail direto, sem fila")
    void deveEnviarDireto() {
        publicador.publicar(RabbitMQConfig.FILA_EMAIL, mensagem);

        verify(envioEmailService).enviar(mensagem);
    }

    @Test
    @DisplayName("Dentro de transação, deve enviar só depois do commit")
    void deveEnviarDepoisDoCommit() {
        TransactionSynchronizationManager.initSynchronization();

        publicador.publicar(RabbitMQConfig.FILA_EMAIL, mensagem);
        verifyNoInteractions(envioEmailService);

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(envioEmailService).enviar(mensagem);
    }

    @Test
    @DisplayName("Falha no envio não deve propagar para quem publicou")
    void naoDevePropagarFalhaDeEnvio() {
        doThrow(new RuntimeException("SMTP fora do ar")).when(envioEmailService).enviar(mensagem);

        assertDoesNotThrow(() -> publicador.publicar(RabbitMQConfig.FILA_EMAIL, mensagem));
    }

    @Test
    @DisplayName("Deve recusar fila sem destino local")
    void deveRecusarFilaDesconhecida() {
        assertThrows(IllegalArgumentException.class, () -> publicador.publicar("outra.fila", mensagem));
        verifyNoInteractions(envioEmailService);
    }
}
