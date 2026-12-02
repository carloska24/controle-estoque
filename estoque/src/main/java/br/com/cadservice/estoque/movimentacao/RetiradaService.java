package br.com.cadservice.estoque.movimentacao;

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
 */
@Service
public class RetiradaService {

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

        List<LinhaPeps> linhas = jdbcTemplate.query(
                "SELECT lote_id, posicao_id, saldo FROM v_peps WHERE peca_id = ? AND condicao = ? ORDER BY ordem",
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

        if (restante.signum() > 0) {
            throw new SaldoInsuficienteException(
                    "Saldo insuficiente: faltam " + restante + " (disponível somando todos os lotes: "
                            + quantidade.subtract(restante) + ").");
        }

        return criadas;
    }

    private record LinhaPeps(Long loteId, Long posicaoId, BigDecimal saldo) {
    }
}
