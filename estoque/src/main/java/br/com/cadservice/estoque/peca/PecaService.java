package br.com.cadservice.estoque.peca;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cadastrar uma peca envolve mais de uma tabela (peca, peca_fornecedor,
 * peca_maquina), entao isso fica num Service, nao direto no Controller:
 * assim conseguimos colocar tudo dentro de uma unica transacao com
 * @Transactional -- ou grava tudo, ou (se der erro no meio) desfaz tudo.
 */
@Service
public class PecaService {

    private final PecaRepository pecaRepository;
    private final JdbcTemplate jdbcTemplate;

    public PecaService(PecaRepository pecaRepository, JdbcTemplate jdbcTemplate) {
        this.pecaRepository = pecaRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public Peca cadastrar(String nome, String codigoBarras, String partNumber, String descricao, String unidade,
            Long fabricanteId, boolean controlaValidade, BigDecimal pontoPedido, BigDecimal qtdSugerida,
            List<Long> fornecedorIds, List<Long> maquinaIds, Long criadoPor) {

        String unidadeFinal = (unidade == null || unidade.isBlank()) ? "UN" : unidade;

        // codigo_interno e NOT NULL UNIQUE (VARCHAR(30)), mas o valor
        // definitivo so sabemos depois que o banco gerar o id. Por isso
        // salvamos uma vez com um codigo temporario (unico, e curto o
        // bastante para a coluna) e, logo em seguida, atualizamos para
        // o codigo de verdade baseado no id.
        // O formulario envia campo vazio como "" (texto vazio), nao como null.
        // codigo_barras e UNIQUE: "" so poderia existir em UMA peca. Gravando
        // NULL, o banco aceita varias pecas sem codigo de barras.
        Peca peca = new Peca("TMP-" + System.nanoTime(), nuloSeVazio(codigoBarras), nuloSeVazio(partNumber), nome,
                nuloSeVazio(descricao), unidadeFinal, fabricanteId, controlaValidade, pontoPedido, qtdSugerida,
                criadoPor);
        peca = pecaRepository.save(peca);

        peca.setCodigoInterno("P-" + String.format("%05d", peca.getId()));
        peca = pecaRepository.save(peca);

        if (fornecedorIds != null) {
            for (Long fornecedorId : fornecedorIds) {
                jdbcTemplate.update(
                        "INSERT INTO peca_fornecedor (peca_id, fornecedor_id) VALUES (?, ?)",
                        peca.getId(), fornecedorId);
            }
        }
        if (maquinaIds != null) {
            for (Long maquinaId : maquinaIds) {
                jdbcTemplate.update(
                        "INSERT INTO peca_maquina (peca_id, maquina_id) VALUES (?, ?)",
                        peca.getId(), maquinaId);
            }
        }
        return peca;
    }

    private static String nuloSeVazio(String texto) {
        return (texto == null || texto.isBlank()) ? null : texto.trim();
    }
}
