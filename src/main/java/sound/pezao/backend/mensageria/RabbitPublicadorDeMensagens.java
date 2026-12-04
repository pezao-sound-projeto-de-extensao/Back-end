package sound.pezao.backend.mensageria;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.mensageria", havingValue = "rabbitmq", matchIfMissing = true)
public class RabbitPublicadorDeMensagens extends PublicadorDeMensagens {

    private final RabbitTemplate rabbitTemplate;

    public RabbitPublicadorDeMensagens(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    protected void enviar(String fila, Object mensagem) {
        rabbitTemplate.convertAndSend(fila, mensagem);
    }
}
