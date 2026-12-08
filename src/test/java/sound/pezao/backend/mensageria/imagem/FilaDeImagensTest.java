package sound.pezao.backend.mensageria.imagem;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.core.task.SyncTaskExecutor;
import sound.pezao.backend.service.ImagemItemProcessor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@DisplayName("Testes para as filas de imagens")
class FilaDeImagensTest {

    private final ImagemItemProcessor processor = mock(ImagemItemProcessor.class);
    private final byte[] conteudo = {1, 2, 3};

    @Test
    @DisplayName("Local: deve processar a imagem no próprio backend, sem RabbitMQ")
    void localDeveProcessarDireto() {
        LocalFilaDeImagens fila = new LocalFilaDeImagens(processor, new SyncTaskExecutor());

        fila.enfileirar("abc", conteudo, List.of("images/icon/velha.webp"));

        verify(processor).processar("abc", conteudo, List.of("images/icon/velha.webp"));
    }

    @Test
    @DisplayName("Local: falha no processamento não deve propagar para o upload")
    void localNaoDevePropagarFalha() {
        doThrow(new IllegalArgumentException("Imagem inválida.")).when(processor).processar(any(), any(), any());
        LocalFilaDeImagens fila = new LocalFilaDeImagens(processor, new SyncTaskExecutor());

        assertDoesNotThrow(() -> fila.enfileirar("abc", conteudo, List.of()));
    }

    @Test
    @DisplayName("RabbitMQ: deve publicar o id e as chaves antigas nos headers")
    void rabbitDevePublicarComHeaders() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        RabbitFilaDeImagens fila = new RabbitFilaDeImagens(rabbitTemplate, processor);

        fila.enfileirar("abc", conteudo, List.of("a.webp", "b.webp"));

        ArgumentCaptor<Message> mensagem = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq(RabbitFilaDeImagens.FILA), mensagem.capture());
        assertEquals("abc", mensagem.getValue().getMessageProperties().getHeader("id"));
        assertEquals("a.webp,b.webp", mensagem.getValue().getMessageProperties().getHeader("chavesAnteriores"));
        assertArrayEquals(conteudo, mensagem.getValue().getBody());
    }

    @Test
    @DisplayName("RabbitMQ: deve consumir a mensagem e repassar ao processador")
    void rabbitDeveConsumir() {
        RabbitFilaDeImagens fila = new RabbitFilaDeImagens(mock(RabbitTemplate.class), processor);
        Message mensagem = MessageBuilder.withBody(conteudo)
                .setHeader("id", "abc")
                .setHeader("chavesAnteriores", "a.webp,b.webp")
                .build();

        fila.consumir(mensagem);

        verify(processor).processar("abc", conteudo, List.of("a.webp", "b.webp"));
    }

    @Test
    @DisplayName("RabbitMQ: sem chaves antigas, não deve repassar chave vazia")
    void rabbitSemChavesAntigas() {
        assertEquals(List.of(), RabbitFilaDeImagens.chaves(""));
        assertEquals(List.of(), RabbitFilaDeImagens.chaves(null));
    }
}
