package sound.pezao.backend.mensageria.imagem;

import java.util.List;

public interface FilaDeImagens {

    void enfileirar(String id, byte[] conteudo, List<String> chavesAnteriores);
}
