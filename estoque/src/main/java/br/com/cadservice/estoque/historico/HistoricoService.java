package br.com.cadservice.estoque.historico;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Historico de movimentacoes com filtros opcionais e paginacao. Monta o
 * SQL aos poucos (cada filtro so entra se foi preenchido) e todo valor
 * digitado vai por "?" -- nunca concatenado no texto do SQL.
 */
@Service
public class HistoricoService {

    public static final int TAMANHO_PAGINA = 50;

    private final JdbcTemplate jdbcTemplate;

    public HistoricoService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public PaginaHistorico buscar(LocalDate de, LocalDate ate, String peca, String tipo, String condicao,
            Long usuarioId, Long maquinaId, int pagina) {

        int paginaSegura = Math.max(pagina, 0);

        StringBuilder sql = new StringBuilder("""
                SELECT m.data_hora, m.tipo, m.condicao, m.quantidade, p.unidade, p.nome AS peca_nome,
                       p.codigo_interno, po.codigo AS posicao, l.numero_lote, l.validade,
                       mq.nome AS maquina_nome, m.motivo, m.observacao,
                       u.nome AS usuario_nome, au.nome AS autorizado_nome
                FROM movimentacao m
                JOIN peca p     ON p.id = m.peca_id
                JOIN lote l     ON l.id = m.lote_id
                JOIN posicao po ON po.id = m.posicao_id
                JOIN usuario u  ON u.id = m.usuario_id
                LEFT JOIN usuario au ON au.id = m.autorizado_por
                LEFT JOIN maquina mq ON mq.id = m.maquina_id
                WHERE 1 = 1
                """);
        List<Object> params = new ArrayList<>();

        if (de != null) {
            sql.append("AND m.data_hora >= CAST(? AS date) ");
            params.add(de);
        }
        if (ate != null) {
            // "ate" inclui o dia inteiro: vai ate o comeco do dia seguinte.
            sql.append("AND m.data_hora < CAST(? AS date) + 1 ");
            params.add(ate);
        }
        if (peca != null && !peca.isBlank()) {
            sql.append("AND (p.nome ILIKE ? OR p.codigo_interno ILIKE ? OR p.codigo_barras ILIKE ? "
                    + "OR p.part_number ILIKE ?) ");
            String curinga = "%" + peca.trim() + "%";
            for (int i = 0; i < 4; i++) {
                params.add(curinga);
            }
        }
        if (tipo != null && !tipo.isBlank()) {
            sql.append("AND m.tipo = ? ");
            params.add(tipo);
        }
        if (condicao != null && !condicao.isBlank()) {
            sql.append("AND m.condicao = ? ");
            params.add(condicao);
        }
        if (usuarioId != null) {
            sql.append("AND m.usuario_id = ? ");
            params.add(usuarioId);
        }
        if (maquinaId != null) {
            sql.append("AND m.maquina_id = ? ");
            params.add(maquinaId);
        }

        // Pede 1 linha a mais que o tamanho da pagina: se ela vier, sabemos
        // que existe proxima pagina, sem precisar de um COUNT(*) caro.
        sql.append("ORDER BY m.data_hora DESC, m.id DESC LIMIT ? OFFSET ?");
        params.add(TAMANHO_PAGINA + 1);
        params.add((long) paginaSegura * TAMANHO_PAGINA);

        List<HistoricoItem> itens = jdbcTemplate.query(sql.toString(),
                (rs, rowNum) -> new HistoricoItem(rs.getTimestamp("data_hora").toLocalDateTime(),
                        rs.getString("tipo"), rs.getString("condicao"), rs.getBigDecimal("quantidade"),
                        rs.getString("unidade"), rs.getString("peca_nome"), rs.getString("codigo_interno"),
                        rs.getString("posicao"), rs.getString("numero_lote"),
                        rs.getObject("validade", LocalDate.class), rs.getString("maquina_nome"),
                        rs.getString("motivo"), rs.getString("observacao"), rs.getString("usuario_nome"),
                        rs.getString("autorizado_nome")),
                params.toArray());

        boolean temProxima = itens.size() > TAMANHO_PAGINA;
        if (temProxima) {
            itens = new ArrayList<>(itens.subList(0, TAMANHO_PAGINA));
        }
        return new PaginaHistorico(itens, paginaSegura, temProxima);
    }
}
