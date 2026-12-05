package sound.pezao.backend.dto.movimentacaoDTO;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;
import sound.pezao.backend.entities.Arquivo;
import sound.pezao.backend.entities.Item;
import sound.pezao.backend.entities.Movimentacao;
import sound.pezao.backend.entities.TipoMovimentacao;
import sound.pezao.backend.repository.ArquivoRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class MovimentacaoMapper {

    private final ArquivoRepository arquivoRepository;

    public MovimentacaoMapper(ArquivoRepository arquivoRepository) {
        this.arquivoRepository = arquivoRepository;
    }

    public MovimentacaoResponse toResponse(Movimentacao movimentacao) {
        return toResponse(
                movimentacao,
                arquivoRepository.findByMovimentacao_IdAndTipoArquivo(movimentacao.getId(), "nota_entrada")
                        .orElse(null),
                arquivoRepository.findByItem_IdAndTipoArquivo(movimentacao.getItem().getId(), "imagem")
                        .isPresent()
        );
    }

    private MovimentacaoResponse toResponse(Movimentacao movimentacao, Arquivo nota, boolean itemTemImagem) {
        return new MovimentacaoResponse(
                movimentacao.getId(),
                montarItem(movimentacao.getItem(), itemTemImagem),
                movimentacao.getTipo().getValor(),
                movimentacao.getQuantidade(),
                movimentacao.getEstoqueAntes(),
                movimentacao.getEstoqueDepois(),
                movimentacao.getData(),
                movimentacao.getObservacao(),
                movimentacao.getCriadoEm(),
                montarNota(movimentacao, nota)
        );
    }

    public List<MovimentacaoResponse> toResponseList(
            List<Movimentacao> movimentacoes
    ) {
        return movimentacoes.stream()
                .map(this::toResponse)
                .toList();
    }

    public Page<MovimentacaoResponse> toResponsePage(
            Page<Movimentacao> movimentacoes
    ) {
        if (movimentacoes.isEmpty()) {
            return movimentacoes.map(this::toResponse);
        }

        Map<Integer, Arquivo> notas = arquivoRepository
                .findByMovimentacao_IdInAndTipoArquivo(
                        movimentacoes.map(Movimentacao::getId).toSet(),
                        "nota_entrada"
                )
                .stream()
                .collect(Collectors.toMap(a -> a.getMovimentacao().getId(), a -> a, (a, b) -> a));

        Set<Integer> itensComImagem = arquivoRepository
                .findByItem_IdInAndTipoArquivo(
                        movimentacoes.map(m -> m.getItem().getId()).toSet(),
                        "imagem"
                )
                .stream()
                .map(a -> a.getItem().getId())
                .collect(Collectors.toSet());

        return movimentacoes.map(m -> toResponse(
                m,
                notas.get(m.getId()),
                itensComImagem.contains(m.getItem().getId())
        ));
    }

    public Movimentacao toEntity(MovimentacaoRequest request, Item item) {
        Movimentacao movimentacao = new Movimentacao();

        movimentacao.setItem(item);
        movimentacao.setTipo(
                TipoMovimentacao.fromValor(request.tipo())
        );
        movimentacao.setQuantidade(request.quantidade());
        movimentacao.setData(
                request.data() != null ? request.data() : LocalDate.now()
        );
        movimentacao.setObservacao(request.observacao());
        movimentacao.setCriadoEm(LocalDateTime.now());

        return movimentacao;
    }

    private ItemResumoResponse montarItem(Item item, boolean temImagem) {
        String urlImagem = temImagem
                ? "/itens/" + item.getId() + "/imagem/download"
                : null;

        return new ItemResumoResponse(
                item.getId(),
                item.getNome(),
                item.getCategoria().getId(),
                item.getCategoria().getNome(),
                item.getUnidade().getId(),
                item.getUnidade().getNome(),
                item.getUnidade().getAbreviacao(),
                urlImagem
        );
    }

    private NotaInfo montarNota(Movimentacao movimentacao, Arquivo arq) {
        if (arq == null) {
            return null;
        }

        return new NotaInfo(
                "/movimentacoes/" + movimentacao.getId() + "/nota/download",
                arq.getNome(),
                arq.getMimeType(),
                arq.getTamanho()
        );
    }
}
