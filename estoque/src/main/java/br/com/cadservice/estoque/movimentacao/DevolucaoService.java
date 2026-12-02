package br.com.cadservice.estoque.movimentacao;

import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Devolucao sempre se liga a uma retirada (SAIDA) feita antes. Copia
 * peca/lote/posicao/condicao da retirada original -- o banco garante
 * que a quantidade devolvida nao passa do que ainda esta pendente.
 */
@Service
public class DevolucaoService {

    private final MovimentacaoRepository movimentacaoRepository;

    public DevolucaoService(MovimentacaoRepository movimentacaoRepository) {
        this.movimentacaoRepository = movimentacaoRepository;
    }

    @Transactional
    public Movimentacao registrar(Long saidaOrigemId, BigDecimal quantidade, Long usuarioId) {
        Movimentacao origem = movimentacaoRepository.findById(saidaOrigemId)
                .filter(m -> "SAIDA".equals(m.getTipo()))
                .orElseThrow(() -> new IllegalArgumentException("Retirada de origem não encontrada."));

        Movimentacao devolucao = Movimentacao.devolucao(origem, quantidade, usuarioId);
        return movimentacaoRepository.save(devolucao);
    }
}
