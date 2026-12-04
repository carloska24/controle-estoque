package br.com.cadservice.estoque.pesquisa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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

    private static final String SELECT_BASE = """
            SELECT p.id, p.codigo_interno, p.nome, f.nome AS fabricante_nome,
                   vsp.saldo_disponivel, vsp.ponto_pedido, p.foto_caminho
            FROM peca p
            LEFT JOIN fabricante f ON f.id = p.fabricante_id
            LEFT JOIN v_saldo_peca vsp ON vsp.peca_id = p.id
            WHERE p.ativo
            """;

    private final JdbcTemplate jdbcTemplate;

    public PesquisaService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<PecaResultado> buscar(String termo, String condicao, boolean abaixoPontoPedido,
            boolean validadeProxima) {

        StringBuilder sql = new StringBuilder(SELECT_BASE);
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

        return executar(sql.toString(), params);
    }

    /**
     * Usada na tela de retirada. Primeiro tenta bater EXATAMENTE com
     * codigo de barras, codigo interno ou part number (e o que o leitor
     * USB envia); so se nada bater, procura pelo nome. Limita a 10 para
     * caber na tela do celular.
     */
    public List<PecaResultado> localizarParaRetirada(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return List.of();
        }
        String digitado = codigo.trim();

        List<PecaResultado> exatas = executar(SELECT_BASE + """
                AND (lower(p.codigo_barras) = lower(?) OR lower(p.codigo_interno) = lower(?)
                     OR lower(p.part_number) = lower(?))
                ORDER BY p.nome LIMIT 10
                """, List.of(digitado, digitado, digitado));
        if (!exatas.isEmpty()) {
            return exatas;
        }
        return executar(SELECT_BASE + "AND p.nome ILIKE ? ORDER BY p.nome LIMIT 10", List.of("%" + digitado + "%"));
    }

    /**
     * O texto lido/digitado parece um codigo de barras (e nao o nome de uma peca)? Sem espacos, de 4 a 60
     * caracteres (o limite da coluna) e com pelo menos um numero. Usado so para oferecer o botao
     * "Cadastrar peca com este codigo" quando nada foi encontrado.
     */
    public static boolean pareceCodigoDeBarras(String texto) {
        if (texto == null) {
            return false;
        }
        String t = texto.trim();
        return t.length() >= 4 && t.length() <= 60 && t.matches("\\S+") && t.matches(".*\\d.*");
    }

    public Optional<PecaResultado> buscarPorId(Long pecaId) {
        return executar(SELECT_BASE + "AND p.id = ?", List.of(pecaId)).stream().findFirst();
    }

    /**
     * Proximos lotes a sair, na ordem PEPS (a view v_peps ja entrega
     * ordenado). Lote vencido fica de fora: ele nao vai para maquina,
     * so sai com o motivo VENCIMENTO (ver lotesVencidos).
     */
    public List<SugestaoPeps> sugestoesPeps(Long pecaId) {
        return lotesPeps(pecaId, "AND (validade IS NULL OR validade >= CURRENT_DATE)");
    }

    /** Lotes vencidos com saldo: aparecem em vermelho na tela de retirada. */
    public List<SugestaoPeps> lotesVencidos(Long pecaId) {
        return lotesPeps(pecaId, "AND validade < CURRENT_DATE");
    }

    private List<SugestaoPeps> lotesPeps(Long pecaId, String filtroValidade) {
        return jdbcTemplate.query(
                "SELECT condicao, posicao_codigo, validade, saldo FROM v_peps WHERE peca_id = ? "
                        + filtroValidade + " ORDER BY ordem LIMIT 3",
                (rs, rowNum) -> new SugestaoPeps(rs.getString("condicao"), rs.getString("posicao_codigo"),
                        rs.getObject("validade", LocalDate.class), rs.getBigDecimal("saldo")),
                pecaId);
    }

    private List<PecaResultado> executar(String sql, List<Object> params) {
        List<PecaResultado> resultados = jdbcTemplate.query(sql,
                (rs, rowNum) -> new PecaResultado(rs.getLong("id"), rs.getString("codigo_interno"),
                        rs.getString("nome"), rs.getString("fabricante_nome"), rs.getBigDecimal("saldo_disponivel"),
                        rs.getBigDecimal("ponto_pedido"), new ArrayList<>(), rs.getString("foto_caminho")),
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
