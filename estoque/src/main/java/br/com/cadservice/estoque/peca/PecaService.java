package br.com.cadservice.estoque.peca;

import br.com.cadservice.estoque.foto.FotoService;
import java.math.BigDecimal;
import java.util.ArrayList;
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

    private final FotoService fotoService;

    public PecaService(PecaRepository pecaRepository, JdbcTemplate jdbcTemplate, FotoService fotoService) {
        this.pecaRepository = pecaRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.fotoService = fotoService;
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

    /** O que aconteceu com uma peca ao ser "excluida": apagada de verdade ou so desativada. */
    public enum ResultadoExclusao { EXCLUIDA, DESATIVADA }

    /**
     * Edita a ficha de uma peca ja cadastrada. O codigo interno, a foto e quem cadastrou nao mudam.
     * Se a peca ja tem movimentacao, a unidade nao pode ser trocada (senao 10 "UN" viraria 10 "metros"
     * no historico). Tudo que mudou fica registrado em peca_log, com o usuario e a data.
     */
    @Transactional
    public Peca atualizar(Long id, String nome, String codigoBarras, String partNumber, String unidade,
            Long fabricanteId, boolean controlaValidade, BigDecimal pontoPedido, BigDecimal qtdSugerida,
            List<Long> fornecedorIds, List<Long> maquinaIds, Long usuarioId) {
        Peca peca = buscarOuFalhar(id);
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("Informe o nome da peça.");
        }
        String unidadeFinal = (unidade == null || unidade.isBlank()) ? peca.getUnidade() : unidade;
        if (!unidadeFinal.equals(peca.getUnidade()) && temHistorico(id)) {
            throw new IllegalArgumentException(
                    "Esta peça já tem movimentações: a unidade não pode mais ser trocada.");
        }

        List<Long> fornecedoresAntes = idsLigados("peca_fornecedor", "fornecedor_id", id);
        List<Long> maquinasAntes = idsLigados("peca_maquina", "maquina_id", id);
        List<Long> fornecedoresNovos = fornecedorIds == null ? List.of() : fornecedorIds.stream().distinct().toList();
        List<Long> maquinasNovas = maquinaIds == null ? List.of() : maquinaIds.stream().distinct().toList();

        List<String> mudancas = new ArrayList<>();
        comparar(mudancas, "Nome", peca.getNome(), nome.trim());
        comparar(mudancas, "Código de barras", peca.getCodigoBarras(), nuloSeVazio(codigoBarras));
        comparar(mudancas, "Part number", peca.getPartNumber(), nuloSeVazio(partNumber));
        comparar(mudancas, "Unidade", peca.getUnidade(), unidadeFinal);
        comparar(mudancas, "Fabricante", nomeDe("fabricante", peca.getFabricanteId()), nomeDe("fabricante", fabricanteId));
        comparar(mudancas, "Controla validade", sim(peca.isControlaValidade()), sim(controlaValidade));
        comparar(mudancas, "Ponto de pedido", numero(peca.getPontoPedido()), numero(pontoPedido));
        comparar(mudancas, "Quantidade sugerida", numero(peca.getQtdSugerida()), numero(qtdSugerida));
        comparar(mudancas, "Fornecedores", nomes("fornecedor", fornecedoresAntes), nomes("fornecedor", fornecedoresNovos));
        comparar(mudancas, "Máquinas", nomes("maquina", maquinasAntes), nomes("maquina", maquinasNovas));

        peca.atualizarDados(nuloSeVazio(codigoBarras), nuloSeVazio(partNumber), nome.trim(), unidadeFinal,
                fabricanteId, controlaValidade, pontoPedido, qtdSugerida);
        peca = pecaRepository.save(peca);

        jdbcTemplate.update("DELETE FROM peca_fornecedor WHERE peca_id = ?", id);
        for (Long fornecedorId : fornecedoresNovos) {
            jdbcTemplate.update("INSERT INTO peca_fornecedor (peca_id, fornecedor_id) VALUES (?, ?)", id, fornecedorId);
        }
        jdbcTemplate.update("DELETE FROM peca_maquina WHERE peca_id = ?", id);
        for (Long maquinaId : maquinasNovas) {
            jdbcTemplate.update("INSERT INTO peca_maquina (peca_id, maquina_id) VALUES (?, ?)", id, maquinaId);
        }

        if (!mudancas.isEmpty()) {
            registrar(peca, "EDITADA", String.join("; ", mudancas), usuarioId);
        }
        return peca;
    }

    /**
     * "Exclui" uma peca. Peca que nunca teve movimentacao nem lote e apagada de verdade; peca com
     * historico apenas e DESATIVADA (some das listas e das telas de entrada/retirada, mas o historico
     * continua inteiro: "nada e apagado"). Se ainda ha saldo em estoque, nao deixa: o saldo some da
     * vista de todo mundo e ninguem perceberia.
     */
    @Transactional
    public ResultadoExclusao excluir(Long id, Long usuarioId) {
        Peca peca = buscarOuFalhar(id);
        if (temSaldo(id)) {
            throw new IllegalStateException("Esta peça ainda tem saldo em estoque. "
                    + "Retire ou ajuste o saldo até zerar antes de excluir.");
        }
        if (temHistorico(id)) {
            peca.setAtivo(false);
            pecaRepository.save(peca);
            registrar(peca, "DESATIVADA", "A peça tem histórico e foi apenas desativada.", usuarioId);
            return ResultadoExclusao.DESATIVADA;
        }
        // A foto sai primeiro: depois que a linha da peca some, nao dariamos mais com o nome do arquivo.
        fotoService.remover(id);
        // peca_fornecedor e peca_maquina saem junto (ON DELETE CASCADE).
        pecaRepository.delete(peca);
        registrar(peca, "EXCLUIDA", "Nome: " + peca.getNome(), usuarioId);
        return ResultadoExclusao.EXCLUIDA;
    }

    @Transactional
    public Peca reativar(Long id, Long usuarioId) {
        Peca peca = buscarOuFalhar(id);
        if (peca.isAtivo()) {
            return peca;
        }
        peca.setAtivo(true);
        peca = pecaRepository.save(peca);
        registrar(peca, "REATIVADA", null, usuarioId);
        return peca;
    }

    /** Ja houve entrada, retirada, devolucao ou ajuste (ou ao menos um lote) desta peca? */
    public boolean temHistorico(Long pecaId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM movimentacao WHERE peca_id = ?)
                    OR EXISTS (SELECT 1 FROM lote WHERE peca_id = ?)
                """, Boolean.class, pecaId, pecaId));
    }

    /** Sobrou alguma quantidade (de qualquer condicao, ate RUIM) em alguma posicao? */
    public boolean temSaldo(Long pecaId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM v_saldo WHERE peca_id = ? AND saldo <> 0)", Boolean.class, pecaId));
    }

    /** Fornecedores/maquinas ligados a uma peca (para marcar as caixinhas na tela de edicao). */
    public List<Long> idsLigados(String tabela, String coluna, Long pecaId) {
        // tabela e coluna vem sempre de constantes do codigo (nunca do usuario).
        return jdbcTemplate.queryForList("SELECT " + coluna + " FROM " + tabela + " WHERE peca_id = ?",
                Long.class, pecaId);
    }

    private Peca buscarOuFalhar(Long id) {
        return pecaRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Peça não encontrada."));
    }

    private void registrar(Peca peca, String acao, String detalhe, Long usuarioId) {
        String usuarioNome = jdbcTemplate.query("SELECT nome FROM usuario WHERE id = ?",
                rs -> rs.next() ? rs.getString(1) : "(desconhecido)", usuarioId);
        jdbcTemplate.update("""
                INSERT INTO peca_log (peca_id, codigo_interno, acao, detalhe, usuario_id, usuario_nome)
                VALUES (?, ?, ?, ?, ?, ?)
                """, peca.getId(), peca.getCodigoInterno(), acao, detalhe, usuarioId, usuarioNome);
    }

    private static void comparar(List<String> mudancas, String campo, String antes, String depois) {
        String a = antes == null ? "" : antes;
        String d = depois == null ? "" : depois;
        if (!a.equals(d)) {
            mudancas.add(campo + ": \"" + a + "\" → \"" + d + "\"");
        }
    }

    private String nomeDe(String tabela, Long id) {
        if (id == null) {
            return null;
        }
        // tabela vem de constante do codigo.
        return jdbcTemplate.query("SELECT nome FROM " + tabela + " WHERE id = ?",
                rs -> rs.next() ? rs.getString(1) : null, id);
    }

    private String nomes(String tabela, List<Long> ids) {
        return ids.stream().map(i -> nomeDe(tabela, i)).filter(java.util.Objects::nonNull).sorted()
                .collect(java.util.stream.Collectors.joining(", "));
    }

    private static String sim(boolean valor) {
        return valor ? "sim" : "não";
    }

    private static String numero(BigDecimal valor) {
        return valor == null ? null : valor.stripTrailingZeros().toPlainString();
    }

    private static String nuloSeVazio(String texto) {
        return (texto == null || texto.isBlank()) ? null : texto.trim();
    }
}
