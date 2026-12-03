package sound.pezao.backend.mensageria.imagem;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import sound.pezao.backend.service.ImagemItemProcessor;

import java.util.Arrays;
import java.util.List;

@Component
@ConditionalOnProperty(name = "app.mensageria", havingValue = "rabbitmq", matchIfMissing = true)
public class RabbitFilaDeImagens implements FilaDeImagens {

    static final String FILA = "imagens.processar";
    static final String FILA_DLQ = FILA + ".dlq";

    private final RabbitTemplate rabbitTemplate;
    private final ImagemItemProcessor processor;

    public RabbitFilaDeImagens(RabbitTemplate rabbitTemplate, ImagemItemProcessor processor) {
        this.rabbitTemplate = rabbitTemplate;
        this.processor = processor;
    }

    @Bean
    static Queue filaImagens() {
        return QueueBuilder.durable(FILA)
                .deadLetterExchange("")
                .deadLetterRoutingKey(FILA_DLQ)
                .build();
    }

    @Bean
    static Queue filaImagensDlq() {
        return new Queue(FILA_DLQ);
    }

    @Override
    public void enfileirar(String id, byte[] conteudo, List<String> chavesAnteriores) {
        Message mensagem = MessageBuilder.withBody(conteudo)
                .setHeader("id", id)
                .setHeader("chavesAnteriores", String.join(",", chavesAnteriores))
                .build();
        rabbitTemplate.send(FILA, mensagem);
    }

    @RabbitListener(queues = FILA)
    void consumir(Message mensagem) {
        String id = mensagem.getMessageProperties().getHeader("id");
        String chavesAnteriores = mensagem.getMessageProperties().getHeader("chavesAnteriores");

        processor.processar(id, mensagem.getBody(), chaves(chavesAnteriores));
    }

    static List<String> chaves(String chavesAnteriores) {
        if (chavesAnteriores == null || chavesAnteriores.isBlank()) {
            return List.of();
        }
        return Arrays.stream(chavesAnteriores.split(","))
                .filter(chave -> !chave.isBlank())
                .toList();
    }
}
