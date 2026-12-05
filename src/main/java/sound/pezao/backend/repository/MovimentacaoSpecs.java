package sound.pezao.backend.repository;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.query.QueryUtils;
import sound.pezao.backend.entities.Movimentacao;
import sound.pezao.backend.entities.TipoMovimentacao;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class MovimentacaoSpecs {

    private static final String MAIS_MOVIMENTADOS = "maisMovimentados";

    private static final Sort ORDEM_PADRAO = Sort.by(Sort.Direction.DESC, "data", "criadoEm", "id");

    private MovimentacaoSpecs() {
    }

    public static Specification<Movimentacao> filtros(
            Integer itemId,
            TipoMovimentacao tipo,
            Integer usuarioId,
            String search,
            LocalDate dataInicio,
            LocalDate dataFim,
            Sort sort
    ) {
        return (root, query, cb) -> {
            if (!Long.class.equals(query.getResultType())) {
                Sort efetiva = sort.isSorted() ? sort.and(ORDEM_PADRAO) : ORDEM_PADRAO;
                List<Order> ordem = new ArrayList<>();
                for (Sort.Order o : efetiva) {
                    if (!MAIS_MOVIMENTADOS.equals(o.getProperty())) {
                        ordem.addAll(QueryUtils.toOrders(Sort.by(o), root, cb));
                        continue;
                    }
                    Subquery<Long> total = query.subquery(Long.class);
                    Root<Movimentacao> outra = total.from(Movimentacao.class);
                    total.select(cb.count(outra)).where(
                            cb.equal(outra.get("item").get("id"), root.get("item").get("id")),
                            predicado(outra, cb, itemId, tipo, usuarioId, search, dataInicio, dataFim));
                    ordem.add(o.isAscending() ? cb.asc(total) : cb.desc(total));
                    ordem.add(cb.asc(root.get("item").get("id")));
                }
                query.orderBy(ordem);
            }
            return predicado(root, cb, itemId, tipo, usuarioId, search, dataInicio, dataFim);
        };
    }

    private static Predicate predicado(
            Root<Movimentacao> root,
            CriteriaBuilder cb,
            Integer itemId,
            TipoMovimentacao tipo,
            Integer usuarioId,
            String search,
            LocalDate dataInicio,
            LocalDate dataFim
    ) {
        List<Predicate> p = new ArrayList<>();
        if (itemId != null) {
            p.add(cb.equal(root.get("item").get("id"), itemId));
        }
        if (tipo != null) {
            p.add(cb.equal(root.get("tipo"), tipo));
        }
        if (usuarioId != null) {
            p.add(cb.equal(root.get("usuario").get("id"), usuarioId));
        }
        if (search != null && !search.isBlank()) {
            String termo = search.strip().toLowerCase()
                    .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            p.add(cb.like(cb.lower(root.get("item").get("nome")), "%" + termo + "%", '\\'));
        }
        if (dataInicio != null) {
            p.add(cb.greaterThanOrEqualTo(root.get("data"), dataInicio));
        }
        if (dataFim != null) {
            p.add(cb.lessThanOrEqualTo(root.get("data"), dataFim));
        }
        return cb.and(p.toArray(Predicate[]::new));
    }
}
