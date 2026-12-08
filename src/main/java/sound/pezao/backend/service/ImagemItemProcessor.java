package sound.pezao.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import sound.pezao.backend.exception.ArquivoInvalidoException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Iterator;
import java.util.List;

@Component
public class ImagemItemProcessor {

    private static final Logger log = LoggerFactory.getLogger("eventos");

    static final List<String> TIPOS = List.of("icon", "full");
    static final int LADO_MAXIMO_ICON = 120;
    static final int LADO_MAXIMO_FULL = 900;
    static final long PIXELS_MAXIMO = 50_000_000L;

    private final ArmazenamentoArquivoService armazenamento;

    public ImagemItemProcessor(ArmazenamentoArquivoService armazenamento) {
        this.armazenamento = armazenamento;
    }

    public static String chave(String id, String tipo) {
        if (!TIPOS.contains(tipo)) {
            throw new IllegalArgumentException("Tipo de imagem inválido: " + tipo + ". Use icon ou full.");
        }
        return "images/" + tipo + "/" + id + ".webp";
    }

    public void processar(String id, byte[] conteudo, List<String> chavesAnteriores) {
        BufferedImage original = ler(conteudo);
        armazenamento.salvar(webp(redimensionar(original, LADO_MAXIMO_ICON)), chave(id, "icon"), "image/webp");
        armazenamento.salvar(webp(redimensionar(original, LADO_MAXIMO_FULL)), chave(id, "full"), "image/webp");

        for (String chave : chavesAnteriores) {
            armazenamento.deletar(chave);
        }
        log.info("imagem_processada id={} bytes_original={}", id, conteudo.length);
    }

    public static boolean isImagem(byte[] conteudo) {
        try (var entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(conteudo))) {
            if (entrada == null) {
                return false;
            }
            Iterator<ImageReader> leitores = ImageIO.getImageReaders(entrada);
            if (!leitores.hasNext()) {
                return false;
            }
            ImageReader leitor = leitores.next();
            try {
                leitor.setInput(entrada);
                if ((long) leitor.getWidth(0) * leitor.getHeight(0) > PIXELS_MAXIMO) {
                    throw new ArquivoInvalidoException("A imagem excede o limite de 50 megapixels.");
                }
            } finally {
                leitor.dispose();
            }
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Lê pulando pixels (subsampling), com no mínimo o dobro do lado da versão full: uma foto de 48 MP
     * já sai da leitura com ~2000 px (~9 MB na memória em vez de ~150 MB). Até 1800 px lê inteira.
     */
    static BufferedImage ler(byte[] conteudo) {
        try (ImageInputStream entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(conteudo))) {
            Iterator<ImageReader> leitores = ImageIO.getImageReaders(entrada);
            if (!leitores.hasNext()) {
                throw new IllegalArgumentException("Formato de imagem não suportado.");
            }
            ImageReader leitor = leitores.next();
            try {
                leitor.setInput(entrada, true, true);
                int maiorLado = Math.max(leitor.getWidth(0), leitor.getHeight(0));
                int passo = Math.max(1, maiorLado / (2 * LADO_MAXIMO_FULL));
                ImageReadParam parametros = leitor.getDefaultReadParam();
                parametros.setSourceSubsampling(passo, passo, 0, 0);
                return leitor.read(0, parametros);
            } finally {
                leitor.dispose();
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Imagem inválida.", e);
        }
    }

    static BufferedImage redimensionar(BufferedImage original, int ladoMaximo) {
        double escala = (double) ladoMaximo
                / Math.max(original.getWidth(), original.getHeight());
        if (escala >= 1) {
            return original;
        }

        int largura = Math.max(1, (int) Math.round(original.getWidth() * escala));
        int altura = Math.max(1, (int) Math.round(original.getHeight() * escala));

        BufferedImage reduzida = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = reduzida.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(original, 0, 0, largura, altura, null);
        g.dispose();
        return reduzida;
    }

    static byte[] webp(BufferedImage imagem) {
        try {
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            if (!ImageIO.write(imagem, "webp", saida)) {
                throw new IllegalStateException("Nenhum escritor WebP disponível.");
            }
            return saida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
