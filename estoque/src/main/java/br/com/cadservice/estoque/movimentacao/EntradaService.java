package br.com.cadservice.estoque.movimentacao;

import br.com.cadservice.estoque.lote.Lote;
import br.com.cadservice.estoque.lote.LoteRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Uma entrada mexe em duas tabelas: primeiro garante que o LOTE (peca +
 * numero + validade) existe -- reaproveitando se ja existir -- e so
 * depois grava a MOVIMENTACAO. As regras de negocio mais importantes
 * (ex.: peca que controla validade exige validade) o proprio banco
 * garante via trigger; aqui so evitamos duplicar lote a toa.
 */
@Service
public class EntradaService {

    private final LoteRepository loteRepository;
    private final MovimentacaoRepository movimentacaoRepository;

    public EntradaService(LoteRepository loteRepository, MovimentacaoRepository movimentacaoRepository) {
        this.loteRepository = loteRepository;
        this.movimentacaoRepository = movimentacaoRepository;
    }

    @Transactional
    public Movimentacao registrar(Long pecaId, Long posicaoId, String condicao, BigDecimal quantidade,
            String numeroLote, LocalDate validade, String notaFiscal, Long usuarioId) {

        Lote lote = loteRepository.buscarExistente(pecaId, numeroLote, validade)
                .orElseGet(() -> loteRepository.save(new Lote(pecaId, numeroLote, validade, notaFiscal)));

        Movimentacao movimentacao = Movimentacao.entrada(pecaId, lote.getId(), posicaoId, condicao, quantidade,
                usuarioId);
        return movimentacaoRepository.save(movimentacao);
    }
}
