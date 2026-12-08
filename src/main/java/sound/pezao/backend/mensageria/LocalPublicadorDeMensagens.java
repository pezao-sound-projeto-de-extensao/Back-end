package sound.pezao.backend.mensageria;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;
import sound.pezao.backend.config.RabbitMQConfig;
import sound.pezao.backend.mensageria.email.EmailMensagem;
import sound.pezao.backend.service.EnvioEmailService;

@Component
@ConditionalOnProperty(name = "app.mensageria", havingValue = "local")
public class LocalPublicadorDeMensagens extends PublicadorDeMensagens {

    private static final Logger log = LoggerFactory.getLogger(LocalPublicadorDeMensagens.class);

    private final EnvioEmailService envioEmailService;
    private final TaskExecutor executor;

    public LocalPublicadorDeMensagens(EnvioEmailService envioEmailService, TaskExecutor executor) {
        this.envioEmailService = envioEmailService;
        this.executor = executor;
    }

    @Override
    protected void enviar(String fila, Object mensagem) {
        if (!RabbitMQConfig.FILA_EMAIL.equals(fila) || !(mensagem instanceof EmailMensagem email)) {
            throw new IllegalArgumentException("Mensagem sem destino local: fila " + fila);
        }
        executor.execute(() -> entregar(email));
    }

    private void entregar(EmailMensagem email) {
        try {
            envioEmailService.enviar(email);
            log.info("E-mail \"{}\" enviado.", email.assunto());
        } catch (RuntimeException e) {
            log.error("Falha ao enviar o e-mail \"{}\".", email.assunto(), e);
        }
    }
}
