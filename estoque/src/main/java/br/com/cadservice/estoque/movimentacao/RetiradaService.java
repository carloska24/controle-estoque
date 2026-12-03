package br.com.cadservice.estoque.movimentacao;

import br.com.cadservice.estoque.web.FormatoQuantidade;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Retirar peca segue o criterio PEPS (primeiro que vence, primeiro
 * que sai): a view "v_peps" do banco ja devolve os lotes da peca na
 * ordem certa. Se um unico lote nao tiver quantidade suficiente, a
 * retirada e dividida entre lotes (uma linha de movimentacao por
 * lote/posicao), sempre comecando pelo que vence primeiro.
 *
 * Lotes vencidos ficam de fora da retirada normal; so saem com o
 * motivo VENCIMENTO (descarte), que por sua vez so pega lote vencido.
 */
@Service
public class RetiradaService {

    static final String MOTIVO_VENCIMENTO = "VENCIMENTO";
    // Pedacos fixos de SQL (nao vem do usuario, entao nao ha risco de SQL injection).
    private static final String SO_VENCIDOS = "AND validade < CURRENT_DATE";
    private static final String SO_DENTRO_DA_VALIDADE = "AND (validade IS NULL OR validade >= CURRENT_DATE)";

    private final MovimentacaoRepository movimentacaoRepository;
    private final JdbcTemplate jdbcTemplate;

    public RetiradaService(MovimentacaoRepository movimentacaoRepository, JdbcTemplate jdbcTemplate) {
        this.movimentacaoRepository = movimentacaoRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public List<Movimentacao> registrar(Long pecaId, String condicao, BigDecimal quantidade, Long maquinaId,
            String motivo, Long usuarioId, Long autorizadoPor) {

        // Sem essas checagens, quantidade 0 (ou negativa) nao gravaria
        // nenhuma linha e mesmo assim pareceria "retirada com sucesso".
        if (quantidade == null || quantidade.signum() <= 0) {
            throw new IllegalArgumentException("A quantidade deve ser maior que zero.");
        }
        // Peca RUIM nao vai para maquina: sai do estoque por ajuste
        // (descarte/devolucao ao fornecedor). A view v_peps nem lista RUIM.
        if (!"NOVA".equals(condicao) && !"USADA".equals(condicao)) {
            throw new IllegalArgumentException("Só é possível retirar peça NOVA ou USADA.");
        }

        // Lote vencido nao vai para maquina. Ele so sai com o motivo
        // VENCIMENTO (descarte) -- e esse motivo, ao contrario, so pega
        // lote vencido. "Vencido" = validade antes de hoje, igual a
        // faixa VENCIDO da view v_vencimentos. Sem validade nunca vence.
        boolean descarteDeVencido = MOTIVO_VENCIMENTO.equals(motivo);
        String filtroValidade = descarteDeVencido ? SO_VENCIDOS : SO_DENTRO_DA_VALIDADE;

        List<LinhaPeps> linhas = jdbcTemplate.query(
                "SELECT lote_id, posicao_id, saldo FROM v_peps WHERE peca_id = ? AND condicao = ? "
                        + filtroValidade + " ORDER BY ordem",
                (rs, rowNum) -> new LinhaPeps(rs.getLong("lote_id"), rs.getLong("posicao_id"),
                        rs.getBigDecimal("saldo")),
                pecaId, condicao);

        List<Movimentacao> criadas = new ArrayList<>();
        BigDecimal restante = quantidade;

        for (LinhaPeps linha : linhas) {
            if (restante.signum() <= 0) {
                break;
            }
            BigDecimal retirarDesteLote = restante.min(linha.saldo());
            Movimentacao movimentacao = Movimentacao.saida(pecaId, linha.loteId(), linha.posicaoId(), condicao,
                    retirarDesteLote, maquinaId, motivo, usuarioId, autorizadoPor);
            criadas.add(movimentacaoRepository.save(movimentacao));
            restante = restante.subtract(retirarDesteLote);
        }

        // Lancar a excecao desfaz (rollback) as linhas ja gravadas acima,
        // porque o metodo e @Transactional: ou sai tudo, ou nada.
        if (restante.signum() > 0) {
            String disponivel = FormatoQuantidade.de(quantidade.subtract(restante));
            String faltam = FormatoQuantidade.de(restante);
            if (descarteDeVencido) {
                throw new SaldoInsuficienteException("Saldo vencido insuficiente: faltam " + faltam
                        + " (vencido disponível: " + disponivel
                        + "). Com o motivo VENCIMENTO só saem lotes vencidos.");
            }
            String mensagem = "Saldo insuficiente: faltam " + faltam + " (disponível dentro da validade: "
                    + disponivel + ").";
            if (temSaldoVencido(pecaId, condicao)) {
                mensagem += " Há lote vencido desta peça: ele só sai com o motivo VENCIMENTO.";
            }
            throw new SaldoInsuficienteException(mensagem);
        }

        return criadas;
    }

    private boolean temSaldoVencido(Long pecaId, String condicao) {
        Boolean existe = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM v_peps WHERE peca_id = ? AND condicao = ? " + SO_VENCIDOS + ")",
                Boolean.class, pecaId, condicao);
        return Boolean.TRUE.equals(existe);
    }

    private record LinhaPeps(Long loteId, Long posicaoId, BigDecimal saldo) {
    }
}
