package sound.pezao.backend.mensageria.imagem;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;
import sound.pezao.backend.service.ImagemItemProcessor;

import java.util.List;

@Component
@ConditionalOnProperty(name = "app.mensageria", havingValue = "local")
public class LocalFilaDeImagens implements FilaDeImagens {

    private static final Logger log = LoggerFactory.getLogger(LocalFilaDeImagens.class);

    private final ImagemItemProcessor processor;
    private final TaskExecutor executor;

    public LocalFilaDeImagens(ImagemItemProcessor processor, TaskExecutor executor) {
        this.processor = processor;
        this.executor = executor;
    }

    @Override
    public void enfileirar(String id, byte[] conteudo, List<String> chavesAnteriores) {
        List<String> anteriores = List.copyOf(chavesAnteriores);
        executor.execute(() -> {
            try {
                processor.processar(id, conteudo, anteriores);
            } catch (RuntimeException e) {
                log.error("Falha ao processar a imagem {}.", id, e);
            }
        });
    }
}
