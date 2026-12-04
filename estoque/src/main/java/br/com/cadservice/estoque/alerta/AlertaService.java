package br.com.cadservice.estoque.alerta;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Le os alertas direto das views do banco (v_reposicao e
 * v_vencimentos). O calculo do saldo e das faixas de validade ja esta
 * no banco desde a Etapa 1.1; aqui so buscamos o resultado. Assim a
 * regra fica num lugar so e o painel nunca "discorda" do banco.
 */
@Service
public class AlertaService {

    private final JdbcTemplate jdbcTemplate;

    public AlertaService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Pecas com saldo disponivel (NOVA + USADA) menor ou igual ao ponto de pedido. */
    public List<ItemReposicao> reposicao() {
        return jdbcTemplate.query("""
                SELECT r.peca_id, r.codigo_interno, p.part_number, r.nome, r.unidade, r.saldo_disponivel,
                       r.ponto_pedido, r.qtd_sugerida
                FROM v_reposicao r
                JOIN peca p ON p.id = r.peca_id
                ORDER BY r.nome
                """,
                (rs, rowNum) -> new ItemReposicao(rs.getLong("peca_id"), rs.getString("codigo_interno"),
                        rs.getString("part_number"), rs.getString("nome"), rs.getString("unidade"), rs.getBigDecimal("saldo_disponivel"),
                        rs.getBigDecimal("ponto_pedido"), rs.getBigDecimal("qtd_sugerida")));
    }

    /**
     * Lotes vencidos ou que vencem em ate 30 dias, do que vence primeiro
     * para o ultimo. Pecas sem validade nunca aparecem (a view ignora
     * lote com validade NULL).
     */
    public List<ItemVencimento> vencimentos() {
        return jdbcTemplate.query("""
                SELECT peca_id, nome, numero_lote, validade, dias_restantes, faixa, saldo
                FROM v_vencimentos
                WHERE peca_id IN (SELECT id FROM peca WHERE ativo)
                ORDER BY validade, nome
                """,
                (rs, rowNum) -> new ItemVencimento(rs.getLong("peca_id"), rs.getString("nome"),
                        rs.getString("numero_lote"), rs.getObject("validade", LocalDate.class),
                        rs.getInt("dias_restantes"), rs.getString("faixa"), rs.getBigDecimal("saldo")));
    }

    /** Numero que aparece no selo vermelho da barra de topo. */
    public int totalAlertas() {
        Integer total = jdbcTemplate.queryForObject(
                "SELECT (SELECT count(*) FROM v_reposicao) "
                        + "+ (SELECT count(*) FROM v_vencimentos WHERE peca_id IN (SELECT id FROM peca WHERE ativo))", Integer.class);
        return total == null ? 0 : total;
    }

    /**
     * As ultimas movimentacoes, mais recentes primeiro. O indice
     * idx_mov_data (data_hora DESC) deixa essa consulta rapida mesmo
     * com muitas movimentacoes.
     */
    public List<UltimaMovimentacao> ultimasMovimentacoes(int limite) {
        return jdbcTemplate.query("""
                SELECT m.data_hora, m.tipo, m.condicao, m.quantidade, p.unidade, p.nome AS peca_nome,
                       u.nome AS usuario_nome, po.codigo AS posicao, mq.nome AS maquina_nome
                FROM movimentacao m
                JOIN peca p     ON p.id = m.peca_id
                JOIN usuario u  ON u.id = m.usuario_id
                JOIN posicao po ON po.id = m.posicao_id
                LEFT JOIN maquina mq ON mq.id = m.maquina_id
                ORDER BY m.data_hora DESC, m.id DESC
                LIMIT ?
                """,
                // getTimestamp(...).toLocalDateTime() converte para o fuso do
                // servidor (Brasilia), senao a hora apareceria em UTC na tela.
                (rs, rowNum) -> new UltimaMovimentacao(rs.getTimestamp("data_hora").toLocalDateTime(),
                        rs.getString("tipo"), rs.getString("condicao"), rs.getBigDecimal("quantidade"),
                        rs.getString("unidade"), rs.getString("peca_nome"), rs.getString("usuario_nome"),
                        rs.getString("posicao"), rs.getString("maquina_nome")),
                limite);
    }
}
