package br.com.cadservice.estoque.peca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.cadservice.estoque.alerta.AlertaService;
import br.com.cadservice.estoque.fornecedor.Fornecedor;
import br.com.cadservice.estoque.fornecedor.FornecedorRepository;
import br.com.cadservice.estoque.maquina.Maquina;
import br.com.cadservice.estoque.maquina.MaquinaRepository;
import br.com.cadservice.estoque.movimentacao.EntradaService;
import br.com.cadservice.estoque.movimentacao.RetiradaService;
import br.com.cadservice.estoque.pesquisa.PesquisaService;
import br.com.cadservice.estoque.posicao.Posicao;
import br.com.cadservice.estoque.posicao.PosicaoRepository;
import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Editar, excluir (ou desativar) e reativar uma peca. Lembrete: "movimentacao" nunca e apagada,
 * entao as pecas que ganham entrada/retirada aqui ficam para sempre no banco de teste (igual aos
 * outros testes). Cada teste cria a sua peca com nome unico para nao esbarrar nos demais.
 */
@SpringBootTest
class PecaEdicaoServiceTest {

    @Autowired
    private PecaService pecaService;
    @Autowired
    private PecaRepository pecaRepository;
    @Autowired
    private EntradaService entradaService;
    @Autowired
    private RetiradaService retiradaService;
    @Autowired
    private PesquisaService pesquisaService;
    @Autowired
    private AlertaService alertaService;
    @Autowired
    private PosicaoRepository posicaoRepository;
    @Autowired
    private MaquinaRepository maquinaRepository;
    @Autowired
    private FornecedorRepository fornecedorRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Usuario usuario() {
        return usuarioRepository.findByLogin("edicao_peca_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Edicao Peca JUnit", "edicao_peca_junit",
                        "x", Perfil.ADMIN)));
    }

    private Posicao posicao() {
        return posicaoRepository.findAll().stream().filter(p -> "YY".equals(p.getArmario())).findFirst()
                .orElseGet(() -> posicaoRepository.save(new Posicao("YY", "01", "A")));
    }

    private Maquina maquina() {
        return maquinaRepository.findAll().stream().filter(m -> "Maquina Edicao Peca JUnit".equals(m.getNome()))
                .findFirst().orElseGet(() -> maquinaRepository.save(new Maquina("Maquina Edicao Peca JUnit", null, null)));
    }

    private Peca novaPeca(String nome) {
        return pecaService.cadastrar(nome, null, null, null, null, null, false, null, null, null, null,
                usuario().getId());
    }

    private String nomeUnico(String base) {
        return base + " " + System.nanoTime();
    }

    private int logs(Long pecaId, String acao) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM peca_log WHERE peca_id = ? AND acao = ?",
                Integer.class, pecaId, acao);
    }

    @Test
    void editarTrocaOsDadosMasMantemCodigoInternoERegistraQuemMudou() {
        Peca original = novaPeca(nomeUnico("Peca Editar"));

        Peca editada = pecaService.atualizar(original.getId(), "  Nome Novo " + original.getId() + " ", "BARRAS-" + original.getId(),
                "PN-9", "M", null, true, new BigDecimal("4"), new BigDecimal("20"), null, null, usuario().getId());

        assertThat(editada.getCodigoInterno()).isEqualTo(original.getCodigoInterno());
        assertThat(editada.getNome()).isEqualTo("Nome Novo " + original.getId());
        assertThat(editada.getPartNumber()).isEqualTo("PN-9");
        assertThat(editada.getUnidade()).isEqualTo("M");
        assertThat(editada.isControlaValidade()).isTrue();
        assertThat(editada.getPontoPedido()).isEqualByComparingTo("4");
        assertThat(editada.getCriadoPor()).isEqualTo(original.getCriadoPor());

        String detalhe = jdbcTemplate.queryForObject(
                "SELECT detalhe FROM peca_log WHERE peca_id = ? AND acao = 'EDITADA'", String.class, original.getId());
        assertThat(detalhe).contains("Nome:").contains("Part number:").contains("Unidade:");
        String quem = jdbcTemplate.queryForObject(
                "SELECT usuario_nome FROM peca_log WHERE peca_id = ? AND acao = 'EDITADA'", String.class, original.getId());
        assertThat(quem).isEqualTo("Edicao Peca JUnit");
    }

    @Test
    void salvarSemMudarNadaNaoGeraRegistro() {
        Peca peca = novaPeca(nomeUnico("Peca Sem Mudanca"));

        pecaService.atualizar(peca.getId(), peca.getNome(), null, null, "UN", null, false, null, null, null, null,
                usuario().getId());

        assertThat(logs(peca.getId(), "EDITADA")).isZero();
    }

    @Test
    void editarSubstituiFornecedoresEMaquinas() {
        Peca peca = novaPeca(nomeUnico("Peca Ligacoes"));
        Fornecedor f1 = fornecedorRepository.save(new Fornecedor(nomeUnico("Forn A"), null));
        Fornecedor f2 = fornecedorRepository.save(new Fornecedor(nomeUnico("Forn B"), null));
        Maquina m = maquina();

        pecaService.atualizar(peca.getId(), peca.getNome(), null, null, "UN", null, false, null, null,
                List.of(f1.getId()), List.of(m.getId()), usuario().getId());
        pecaService.atualizar(peca.getId(), peca.getNome(), null, null, "UN", null, false, null, null,
                List.of(f2.getId()), List.of(), usuario().getId());

        assertThat(pecaService.idsLigados("peca_fornecedor", "fornecedor_id", peca.getId())).containsExactly(f2.getId());
        assertThat(pecaService.idsLigados("peca_maquina", "maquina_id", peca.getId())).isEmpty();
    }

    @Test
    void nomeEmBrancoNaoEhAceito() {
        Peca peca = novaPeca(nomeUnico("Peca Nome Vazio"));

        assertThatThrownBy(() -> pecaService.atualizar(peca.getId(), "   ", null, null, "UN", null, false, null, null,
                null, null, usuario().getId())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void codigoDeBarrasJaUsadoPorOutraPecaEhRecusado() {
        String barras = "DUP-" + System.nanoTime();
        pecaService.cadastrar(nomeUnico("Peca Dona do Codigo"), barras, null, null, null, null, false, null, null,
                null, null, usuario().getId());
        Peca outra = novaPeca(nomeUnico("Peca Quer o Codigo"));

        assertThatThrownBy(() -> pecaService.atualizar(outra.getId(), outra.getNome(), barras, null, "UN", null, false,
                null, null, null, null, usuario().getId())).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void unidadeNaoPodeMudarDepoisDaPrimeiraMovimentacao() {
        Peca peca = novaPeca(nomeUnico("Peca Unidade Travada"));
        entradaService.registrar(peca.getId(), posicao().getId(), "NOVA", new BigDecimal("3"), null, null, null,
                usuario().getId());

        assertThatThrownBy(() -> pecaService.atualizar(peca.getId(), peca.getNome(), null, null, "M", null, false, null,
                null, null, null, usuario().getId()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("unidade");
        // mantendo a mesma unidade, editar o resto continua permitido
        pecaService.atualizar(peca.getId(), peca.getNome() + " v2", null, null, "UN", null, false, null, null, null,
                null, usuario().getId());
    }

    @Test
    void pecaQueNuncaTeveMovimentacaoEhApagadaDeVerdadeEFicaOregistro() {
        Peca peca = novaPeca(nomeUnico("Peca Para Apagar"));

        PecaService.ResultadoExclusao resultado = pecaService.excluir(peca.getId(), usuario().getId());

        assertThat(resultado).isEqualTo(PecaService.ResultadoExclusao.EXCLUIDA);
        assertThat(pecaRepository.findById(peca.getId())).isEmpty();
        assertThat(logs(peca.getId(), "EXCLUIDA")).isEqualTo(1);
    }

    @Test
    void pecaComSaldoNaoPodeSerExcluida() {
        Peca peca = novaPeca(nomeUnico("Peca Com Saldo"));
        entradaService.registrar(peca.getId(), posicao().getId(), "NOVA", new BigDecimal("5"), null, null, null,
                usuario().getId());

        assertThatThrownBy(() -> pecaService.excluir(peca.getId(), usuario().getId()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("saldo");
        assertThat(pecaRepository.findById(peca.getId()).orElseThrow().isAtivo()).isTrue();
    }

    @Test
    void pecaComHistoricoEZeradaEhApenasDesativadaESomeDasTelas() {
        String nome = nomeUnico("Peca Desativar");
        Peca peca = novaPeca(nome);
        entradaService.registrar(peca.getId(), posicao().getId(), "NOVA", new BigDecimal("2"), null, null, null,
                usuario().getId());
        retiradaService.registrar(peca.getId(), "NOVA", new BigDecimal("2"), maquina().getId(), "CORRETIVA",
                usuario().getId(), null);
        // com ponto de pedido ela entraria em "Reposicao necessaria" (saldo 0 <= ponto)
        pecaService.atualizar(peca.getId(), nome, null, null, "UN", null, false, new BigDecimal("5"), null, null, null,
                usuario().getId());
        assertThat(alertaService.reposicao()).anyMatch(i -> i.pecaId().equals(peca.getId()));

        PecaService.ResultadoExclusao resultado = pecaService.excluir(peca.getId(), usuario().getId());

        assertThat(resultado).isEqualTo(PecaService.ResultadoExclusao.DESATIVADA);
        assertThat(pecaRepository.findById(peca.getId()).orElseThrow().isAtivo()).isFalse();
        assertThat(pesquisaService.buscar(nome, null, false, false)).isEmpty();
        assertThat(alertaService.reposicao()).noneMatch(i -> i.pecaId().equals(peca.getId()));
        assertThat(logs(peca.getId(), "DESATIVADA")).isEqualTo(1);
        // o historico continua la
        Integer movimentos = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM movimentacao WHERE peca_id = ?",
                Integer.class, peca.getId());
        assertThat(movimentos).isEqualTo(2);
    }

    @Test
    void reativarDevolveAPecaParaAsTelas() {
        String nome = nomeUnico("Peca Reativar");
        Peca peca = novaPeca(nome);
        entradaService.registrar(peca.getId(), posicao().getId(), "NOVA", new BigDecimal("1"), null, null, null,
                usuario().getId());
        retiradaService.registrar(peca.getId(), "NOVA", new BigDecimal("1"), maquina().getId(), "CORRETIVA",
                usuario().getId(), null);
        pecaService.excluir(peca.getId(), usuario().getId());

        pecaService.reativar(peca.getId(), usuario().getId());

        assertThat(pecaRepository.findById(peca.getId()).orElseThrow().isAtivo()).isTrue();
        assertThat(pesquisaService.buscar(nome, null, false, false)).hasSize(1);
        assertThat(logs(peca.getId(), "REATIVADA")).isEqualTo(1);
    }
}
