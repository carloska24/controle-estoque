package br.com.cadservice.estoque.pesquisa;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Busca unica que olha varios campos ao mesmo tempo: nome, codigo de
 * barras, codigo interno, part number, fabricante, fornecedor,
 * maquina e posicao. Monta o SQL aos poucos, so adicionando cada
 * filtro quando ele realmente foi pedido (senao a busca em branco
 * nao mostraria peca nenhuma).
 */
@Service
public class PesquisaService {

    private final JdbcTemplate jdbcTemplate;

    public PesquisaService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<PecaResultado> buscar(String termo, String condicao, boolean abaixoPontoPedido,
            boolean validadeProxima) {

        StringBuilder sql = new StringBuilder("""
                SELECT p.id, p.codigo_interno, p.nome, f.nome AS fabricante_nome,
                       vsp.saldo_disponivel, vsp.ponto_pedido
                FROM peca p
                LEFT JOIN fabricante f ON f.id = p.fabricante_id
                LEFT JOIN v_saldo_peca vsp ON vsp.peca_id = p.id
                WHERE p.ativo
                """);
        List<Object> params = new ArrayList<>();

        if (termo != null && !termo.isBlank()) {
            sql.append("""
                    AND (
                        p.nome ILIKE ?
                        OR p.codigo_barras ILIKE ?
                        OR p.codigo_interno ILIKE ?
                        OR p.part_number ILIKE ?
                        OR f.nome ILIKE ?
                        OR EXISTS (SELECT 1 FROM peca_fornecedor pf JOIN fornecedor forn ON forn.id = pf.fornecedor_id
                                   WHERE pf.peca_id = p.id AND forn.nome ILIKE ?)
                        OR EXISTS (SELECT 1 FROM peca_maquina pm JOIN maquina m ON m.id = pm.maquina_id
                                   WHERE pm.peca_id = p.id AND m.nome ILIKE ?)
                        OR EXISTS (SELECT 1 FROM v_localizacao vl WHERE vl.peca_id = p.id AND vl.posicao ILIKE ?)
                    )
                    """);
            String curinga = "%" + termo.trim() + "%";
            for (int i = 0; i < 8; i++) {
                params.add(curinga);
            }
        }

        if (condicao != null && !condicao.isBlank()) {
            sql.append("AND EXISTS (SELECT 1 FROM v_saldo s WHERE s.peca_id = p.id AND s.condicao = ? AND s.saldo > 0) ");
            params.add(condicao);
        }

        if (abaixoPontoPedido) {
            sql.append("AND vsp.ponto_pedido IS NOT NULL AND vsp.saldo_disponivel <= vsp.ponto_pedido ");
        }

        if (validadeProxima) {
            sql.append("AND EXISTS (SELECT 1 FROM v_vencimentos v WHERE v.peca_id = p.id) ");
        }

        sql.append("ORDER BY p.nome");

        List<PecaResultado> resultados = jdbcTemplate.query(sql.toString(),
                (rs, rowNum) -> new PecaResultado(rs.getLong("id"), rs.getString("codigo_interno"),
                        rs.getString("nome"), rs.getString("fabricante_nome"), rs.getBigDecimal("saldo_disponivel"),
                        rs.getBigDecimal("ponto_pedido"), new ArrayList<>()),
                params.toArray());

        carregarPosicoesEmDestaque(resultados);
        return resultados;
    }

    private void carregarPosicoesEmDestaque(List<PecaResultado> resultados) {
        if (resultados.isEmpty()) {
            return;
        }
        Map<Long, PecaResultado> porId = resultados.stream()
                .collect(Collectors.toMap(PecaResultado::pecaId, r -> r));
        String marcadores = resultados.stream().map(r -> "?").collect(Collectors.joining(","));
        Object[] ids = resultados.stream().map(PecaResultado::pecaId).toArray();

        jdbcTemplate.query(
                "SELECT peca_id, posicao, SUM(saldo) AS saldo FROM v_localizacao "
                        + "WHERE peca_id IN (" + marcadores + ") GROUP BY peca_id, posicao ORDER BY posicao",
                rs -> {
                    PecaResultado resultado = porId.get(rs.getLong("peca_id"));
                    if (resultado != null) {
                        BigDecimal saldo = rs.getBigDecimal("saldo");
                        resultado.posicoes().add(rs.getString("posicao") + " (" + saldo + ")");
                    }
                },
                ids);
    }
}
