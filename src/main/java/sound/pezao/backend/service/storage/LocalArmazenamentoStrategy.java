package sound.pezao.backend.service.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import sound.pezao.backend.exception.ArquivoInvalidoException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.storage.tipo", havingValue = "local")
public class LocalArmazenamentoStrategy implements ArmazenamentoArquivoStrategy {

    private final Path raiz;

    public LocalArmazenamentoStrategy(@Value("${app.storage.local.diretorio}") String diretorio) {
        this.raiz = Path.of(diretorio).toAbsolutePath().normalize();
    }

    @Override
    public String salvar(MultipartFile arquivo, String pasta) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new ArquivoInvalidoException("Arquivo vazio ou não enviado.");
        }

        String key = pasta + "/" + gerarNomeUnico(arquivo.getOriginalFilename());
        Path destino = resolver(key);
        try (InputStream entrada = arquivo.getInputStream()) {
            Files.createDirectories(destino.getParent());
            Files.copy(entrada, destino, StandardCopyOption.REPLACE_EXISTING);
            return key;
        } catch (IOException e) {
            throw new ArquivoInvalidoException("Falha ao salvar o arquivo no disco.");
        }
    }

    @Override
    public void salvar(byte[] conteudo, String key, String contentType) {
        Path destino = resolver(key);
        try {
            Files.createDirectories(destino.getParent());
            Files.write(destino, conteudo);
        } catch (IOException e) {
            throw new ArquivoInvalidoException("Falha ao salvar o arquivo no disco.");
        }
    }

    @Override
    public Resource carregar(String key) {
        Path arquivo = resolver(key);
        if (!Files.isRegularFile(arquivo)) {
            throw new ArquivoInvalidoException("Arquivo não encontrado: " + key);
        }
        return new FileSystemResource(arquivo);
    }

    @Override
    public void deletar(String key) {
        if (key == null || key.isBlank()) {
            return;
        }

        try {
            Files.deleteIfExists(resolver(key));
        } catch (IOException e) {
            throw new ArquivoInvalidoException("Falha ao remover o arquivo do disco.");
        }
    }

    private Path resolver(String key) {
        Path caminho = raiz.resolve(key).normalize();
        if (!caminho.startsWith(raiz) || caminho.equals(raiz)) {
            throw new ArquivoInvalidoException("Caminho de arquivo inválido: " + key);
        }
        return caminho;
    }

    private String gerarNomeUnico(String nomeOriginal) {
        String extensao = "";

        if (nomeOriginal != null) {
            int ponto = nomeOriginal.lastIndexOf('.');

            if (ponto >= 0 && ponto < nomeOriginal.length() - 1) {
                String candidata = nomeOriginal.substring(ponto + 1);

                if (candidata.matches("[A-Za-z0-9]{1,10}")) {
                    extensao = "." + candidata.toLowerCase();
                }
            }
        }

        return UUID.randomUUID() + extensao;
    }
}
