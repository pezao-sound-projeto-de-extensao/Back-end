package sound.pezao.backend.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import sound.pezao.backend.exception.ArquivoInvalidoException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@DisplayName("Testes para ImagemItemProcessor")
class ImagemItemProcessorTest {

    @Test
    @DisplayName("Deve gerar icon (120px) e full (900px), ambos WebP, e apagar a antiga")
    void deveGerarVersoesWebp() throws Exception {
        ArmazenamentoArquivoService armazenamento = mock(ArmazenamentoArquivoService.class);
        ImagemItemProcessor processor = new ImagemItemProcessor(armazenamento);

        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1000, 500, BufferedImage.TYPE_INT_RGB), "png", png);

        processor.processar("abc", png.toByteArray(), List.of("imagens/velha.jpg"));

        ArgumentCaptor<byte[]> icon = ArgumentCaptor.forClass(byte[].class);
        ArgumentCaptor<byte[]> full = ArgumentCaptor.forClass(byte[].class);
        verify(armazenamento).salvar(icon.capture(), eq("images/icon/abc.webp"), eq("image/webp"));
        verify(armazenamento).salvar(full.capture(), eq("images/full/abc.webp"), eq("image/webp"));
        verify(armazenamento).deletar("imagens/velha.jpg");

        BufferedImage iconLido = ImageIO.read(new ByteArrayInputStream(icon.getValue()));
        BufferedImage fullLido = ImageIO.read(new ByteArrayInputStream(full.getValue()));
        assertEquals(120, iconLido.getWidth());
        assertEquals(60, iconLido.getHeight());
        assertEquals(900, fullLido.getWidth());
        assertEquals(450, fullLido.getHeight());
    }

    @Test
    @DisplayName("Deve ler foto grande já reduzida, sem abrir os 32 MP na memória, e gerar o mesmo full")
    void deveLerFotoGrandeReduzida() throws Exception {
        // 1 bit por pixel só para montar o PNG de entrada sem gastar 128 MB no próprio teste
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8000, 4000, BufferedImage.TYPE_BYTE_BINARY), "png", png);
        byte[] foto = png.toByteArray();

        BufferedImage lida = ImagemItemProcessor.ler(foto);
        assertEquals(2000, lida.getWidth());
        assertEquals(1000, lida.getHeight());

        ArmazenamentoArquivoService armazenamento = mock(ArmazenamentoArquivoService.class);
        new ImagemItemProcessor(armazenamento).processar("grande", foto, List.of());
        ArgumentCaptor<byte[]> full = ArgumentCaptor.forClass(byte[].class);
        verify(armazenamento).salvar(full.capture(), eq("images/full/grande.webp"), eq("image/webp"));
        BufferedImage fullLido = ImageIO.read(new ByteArrayInputStream(full.getValue()));
        assertEquals(900, fullLido.getWidth());
        assertEquals(450, fullLido.getHeight());
    }

    @Test
    @DisplayName("Deve ler imagem pequena inteira")
    void deveLerImagemPequenaInteira() throws Exception {
        BufferedImage lida = ImagemItemProcessor.ler(pngDe(1800, 1200));
        assertEquals(1800, lida.getWidth());
        assertEquals(1200, lida.getHeight());
    }

    @Test
    @DisplayName("Deve recusar conteúdo que não é imagem na leitura")
    void deveRecusarConteudoQueNaoEImagem() {
        assertThrows(IllegalArgumentException.class, () -> ImagemItemProcessor.ler("não sou imagem".getBytes()));
    }

    @Test
    @DisplayName("Deve recusar imagem acima de 50 megapixels sem decodificá-la")
    void deveRecusarImagemGigante() throws Exception {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8000, 8000, BufferedImage.TYPE_BYTE_BINARY), "png", png);

        assertThrows(ArquivoInvalidoException.class, () -> ImagemItemProcessor.isImagem(png.toByteArray()));
        assertTrue(ImagemItemProcessor.isImagem(pngDe(10, 10)));
        assertFalse(ImagemItemProcessor.isImagem("não sou imagem".getBytes()));
    }

    private static byte[] pngDe(int largura, int altura) throws Exception {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB), "png", png);
        return png.toByteArray();
    }
}
