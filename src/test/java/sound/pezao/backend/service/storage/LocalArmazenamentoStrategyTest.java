package sound.pezao.backend.service.storage;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import sound.pezao.backend.exception.ArquivoInvalidoException;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Testes para LocalArmazenamentoStrategy")
class LocalArmazenamentoStrategyTest {

    @TempDir
    Path raiz;

    @Test
    @DisplayName("Deve salvar, carregar e apagar bytes pela chave")
    void deveSalvarCarregarEApagar() throws Exception {
        LocalArmazenamentoStrategy strategy = new LocalArmazenamentoStrategy(raiz.toString());
        byte[] conteudo = {7, 8, 9};

        strategy.salvar(conteudo, "images/icon/abc.webp", "image/webp");
        Resource lido = strategy.carregar("images/icon/abc.webp");

        assertArrayEquals(conteudo, lido.getInputStream().readAllBytes());

        strategy.deletar("images/icon/abc.webp");
        assertFalse(Files.exists(raiz.resolve("images/icon/abc.webp")));
    }

    @Test
    @DisplayName("Deve salvar upload com nome único, mantendo a extensão")
    void deveSalvarUpload() {
        LocalArmazenamentoStrategy strategy = new LocalArmazenamentoStrategy(raiz.toString());
        MockMultipartFile arquivo = new MockMultipartFile("arquivo", "Nota Fiscal.PDF", "application/pdf", new byte[]{1});

        String key = strategy.salvar(arquivo, "notas");

        assertTrue(key.startsWith("notas/") && key.endsWith(".pdf"));
        assertTrue(Files.exists(raiz.resolve(key)));
    }

    @Test
    @DisplayName("Deve recusar chave que sai do diretório base")
    void deveRecusarPathTraversal() {
        LocalArmazenamentoStrategy strategy = new LocalArmazenamentoStrategy(raiz.toString());

        assertThrows(ArquivoInvalidoException.class, () -> strategy.salvar(new byte[]{1}, "../fora.txt", "text/plain"));
        assertThrows(ArquivoInvalidoException.class, () -> strategy.carregar("../../etc/passwd"));
    }

    @Test
    @DisplayName("Deve falhar ao carregar arquivo inexistente e ignorar delete de chave vazia")
    void inexistenteEChaveVazia() {
        LocalArmazenamentoStrategy strategy = new LocalArmazenamentoStrategy(raiz.toString());

        assertThrows(ArquivoInvalidoException.class, () -> strategy.carregar("images/full/nao-existe.webp"));
        assertDoesNotThrow(() -> strategy.deletar(""));
        assertDoesNotThrow(() -> strategy.deletar("images/full/nao-existe.webp"));
    }
}
