package sound.pezao.backend.dto.movimentacaoDTO;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import sound.pezao.backend.entities.Arquivo;
import sound.pezao.backend.entities.Categoria;
import sound.pezao.backend.entities.Item;
import sound.pezao.backend.entities.Movimentacao;
import sound.pezao.backend.entities.TipoMovimentacao;
import sound.pezao.backend.entities.Unidade;
import sound.pezao.backend.repository.ArquivoRepository;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes para MovimentacaoMapper")
class MovimentacaoMapperTest {

    @Mock
    private ArquivoRepository arquivoRepository;

    @InjectMocks
    private MovimentacaoMapper mapper;

    private Item item(int id) {
        Item item = new Item();
        item.setId(id);
        item.setNome("Item " + id);
        item.setCategoria(new Categoria(1, "Som", null));
        item.setUnidade(new Unidade(1, "Unidade", "UN"));
        return item;
    }

    private Movimentacao movimentacao(int id, Item item) {
        Movimentacao movimentacao = new Movimentacao();
        movimentacao.setId(id);
        movimentacao.setItem(item);
        movimentacao.setTipo(TipoMovimentacao.ENTRADA);
        return movimentacao;
    }

    @Test
    @DisplayName("Deve buscar notas e imagens da página inteira de uma vez")
    void deveBuscarArquivosEmLote() {
        Item comImagem = item(10);
        Item semImagem = item(20);
        Movimentacao comNota = movimentacao(1, comImagem);
        Movimentacao semNota = movimentacao(2, semImagem);

        Arquivo nota = new Arquivo();
        nota.setMovimentacao(comNota);
        nota.setNome("nota.pdf");
        Arquivo imagem = new Arquivo();
        imagem.setItem(comImagem);

        when(arquivoRepository.findByMovimentacao_IdInAndTipoArquivo(Set.of(1, 2), "nota_entrada"))
                .thenReturn(List.of(nota));
        when(arquivoRepository.findByItem_IdInAndTipoArquivo(Set.of(10, 20), "imagem"))
                .thenReturn(List.of(imagem));

        List<MovimentacaoResponse> resposta =
                mapper.toResponsePage(new PageImpl<>(List.of(comNota, semNota))).getContent();

        assertEquals("nota.pdf", resposta.get(0).nota().nomeArquivo());
        assertEquals("/itens/10/imagem/download", resposta.get(0).item().fotoUrl());
        assertNull(resposta.get(1).nota());
        assertNull(resposta.get(1).item().fotoUrl());
        verify(arquivoRepository, never()).findByMovimentacao_IdAndTipoArquivo(any(), anyString());
        verify(arquivoRepository, never()).findByItem_IdAndTipoArquivo(any(), anyString());
    }

    @Test
    @DisplayName("Página vazia não consulta arquivos")
    void paginaVaziaNaoConsulta() {
        Page<MovimentacaoResponse> resposta = mapper.toResponsePage(Page.empty());

        assertEquals(0, resposta.getTotalElements());
        verify(arquivoRepository, never()).findByMovimentacao_IdInAndTipoArquivo(any(), anyString());
    }
}
