-- Mesma view do init.sql, em SQL do SQLite. Roda depois do Hibernate criar as tabelas
-- (spring.jpa.defer-datasource-initialization), que pula a view pelo IgnorarViews.
-- Recriada a cada início para mudanças na definição chegarem a bancos já instalados.
DROP VIEW IF EXISTS vw_alertas_estoque;

-- Toda coluna precisa de tipo declarado: no início seguinte o Hibernate lê os metadados da view
-- e quebra (NoSuchElementException) numa coluna sem tipo, como um CASE puro.
CREATE VIEW vw_alertas_estoque AS
SELECT
    i.id AS item_id,
    i.atualizado_em AS data_ocorrencia,
    i.nome AS item_nome,
    c.nome AS categoria_nome,
    u.abreviacao AS unidade_medida,
    i.quantidade_atual AS quantidade_atual,
    i.quantidade_minima AS quantidade_minima,
    CAST(CASE WHEN i.quantidade_atual = 0 THEN 'zerado' ELSE 'estoque_baixo' END AS VARCHAR(20)) AS tipo_alerta
FROM itens i
    INNER JOIN categorias c ON i.categoria_id = c.id
    INNER JOIN unidades u ON i.unidade_id = u.id
WHERE i.ativo = 1
  AND i.quantidade_atual <= i.quantidade_minima;
