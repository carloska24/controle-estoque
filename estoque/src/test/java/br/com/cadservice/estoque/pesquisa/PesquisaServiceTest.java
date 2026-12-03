package br.com.cadservice.estoque.pesquisa;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.cadservice.estoque.fabricante.Fabricante;
import br.com.cadservice.estoque.fabricante.FabricanteRepository;
import br.com.cadservice.estoque.fornecedor.Fornecedor;
import br.com.cadservice.estoque.fornecedor.FornecedorRepository;
import br.com.cadservice.estoque.maquina.Maquina;
import br.com.cadservice.estoque.maquina.MaquinaRepository;
import br.com.cadservice.estoque.movimentacao.EntradaService;
import br.com.cadservice.estoque.peca.Peca;
import br.com.cadservice.estoque.peca.PecaService;
import br.com.cadservice.estoque.posicao.Posicao;
import br.com.cadservice.estoque.posicao.PosicaoRepository;
import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * A busca precisa achar a peca independente de qual campo bateu com
 * o termo digitado (nome, codigo de barras, part number, fabricante,
 * fornecedor, maquina ou posicao), e os filtros extras (abaixo do
 * ponto de pedido, validade proxima) precisam restringir a lista
 * certo.
 *
 * Mesma regra dos outros testes: peca/lote/posicao/maquina/usuario
 * ficam no banco de teste para sempre (movimentacao nao pode ser
 * apagada), por isso cada peca de teste tem um nome unico por caso
 * de uso, e os fixtures compartilhados (usuario/posicao/maquina/
 * fabricante/fornecedor) sao reaproveitados via find-or-create.
 */
@SpringBootTest
class PesquisaServiceTest {

    private static final String ARMARIO_TESTE = "PQ";
    private static final String NOME_MAQUINA = "Maquina Pesquisa Teste JUnit";
    private static final String NOME_FABRICANTE = "Fabricante Pesquisa Teste JUnit";
    private static final String NOME_FORNECEDOR = "Fornecedor Pesquisa Teste JUnit";

    @Autowired
    private PesquisaService pesquisaService;

    @Autowired
    private PecaService pecaService;

    @Autowired
    private EntradaService entradaService;

    @Autowired
    private PosicaoRepository posicaoRepository;

    @Autowired
    private MaquinaRepository maquinaRepository;

    @Autowired
    private FabricanteRepository fabricanteRepository;

    @Autowired
    private FornecedorRepository fornecedorRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    private Usuario usuarioDeTeste() {
        return usuarioRepository.findByLogin("pesquisa_teste_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Pesquisa Teste JUnit", "pesquisa_teste_junit",
                        "x", Perfil.ADMIN)));
    }

    private Posicao posicaoDeTeste() {
        return posicaoRepository.findAll().stream()
                .filter(pos -> ARMARIO_TESTE.equals(pos.getArmario()))
                .findFirst()
                .orElseGet(() -> posicaoRepository.save(new Posicao(ARMARIO_TESTE, "01", "A")));
    }

    private Maquina maquinaDeTeste() {
        return maquinaRepository.findAll().stream()
                .filter(m -> NOME_MAQUINA.equals(m.getNome()))
                .findFirst()
                .orElseGet(() -> maquinaRepository.save(new Maquina(NOME_MAQUINA, null, null)));
    }

    private Fabricante fabricanteDeTeste() {
        return fabricanteRepository.findAll().stream()
                .filter(f -> NOME_FABRICANTE.equals(f.getNome()))
                .findFirst()
                .orElseGet(() -> fabricanteRepository.save(new Fabricante(NOME_FABRICANTE)));
    }

    private Fornecedor fornecedorDeTeste() {
        return fornecedorRepository.findAll().stream()
                .filter(f -> NOME_FORNECEDOR.equals(f.getNome()))
                .findFirst()
                .orElseGet(() -> fornecedorRepository.save(new Fornecedor(NOME_FORNECEDOR, null)));
    }

    @Test
    void retiradaLocalizaPorCodigoDeBarrasExatoEPorCodigoInterno() {
        Usuario usuario = usuarioDeTeste();
        String codigoBarras = "RET-" + System.nanoTime();
        Peca peca = pecaService.cadastrar("Peca Leitor Retirada JUnit", codigoBarras, null, null, null, null, false,
                null, null, null, null, usuario.getId());

        assertThat(pesquisaService.localizarParaRetirada(codigoBarras))
                .extracting(PecaResultado::pecaId).containsExactly(peca.getId());
        assertThat(pesquisaService.localizarParaRetirada(peca.getCodigoInterno().toLowerCase()))
                .extracting(PecaResultado::pecaId).containsExactly(peca.getId());
    }

    @Test
    void retiradaNaoTrazParcialDeCodigoQuandoHaCorrespondenciaExata() {
        Usuario usuario = usuarioDeTeste();
        String base = "EX-" + System.nanoTime();
        Peca exata = pecaService.cadastrar("Peca Exata JUnit", base, null, null, null, null, false, null, null,
                null, null, usuario.getId());
        pecaService.cadastrar("Peca Parecida JUnit", base + "9", null, null, null, null, false, null, null, null,
                null, usuario.getId());

        assertThat(pesquisaService.localizarParaRetirada(base))
                .extracting(PecaResultado::pecaId).containsExactly(exata.getId());
    }

    @Test
    void retiradaCaiParaBuscaPorNomeELimitaEmDez() {
        Usuario usuario = usuarioDeTeste();
        String marca = "Zzlimite" + System.nanoTime();
        for (int i = 0; i < 12; i++) {
            pecaService.cadastrar("Peca " + marca + " " + i, null, null, null, null, null, false, null, null, null,
                    null, usuario.getId());
        }

        assertThat(pesquisaService.localizarParaRetirada(marca)).hasSize(10);
        assertThat(pesquisaService.localizarParaRetirada("inexistente-" + System.nanoTime())).isEmpty();
        assertThat(pesquisaService.localizarParaRetirada("  ")).isEmpty();
    }

    @Test
    void sugestaoPepsMostraPrimeiroOLoteQueVenceAntes() {
        Usuario usuario = usuarioDeTeste();
        Posicao posicao = posicaoDeTeste();
        Peca peca = pecaService.cadastrar("Peca Sugestao Peps JUnit", null, null, null, null, null, true, null,
                null, null, null, usuario.getId());
        LocalDate cedo = LocalDate.now().plusDays(10);
        entradaService.registrar(peca.getId(), posicao.getId(), "NOVA", new BigDecimal("4"), "TARDE",
                LocalDate.now().plusDays(90), null, usuario.getId());
        entradaService.registrar(peca.getId(), posicao.getId(), "NOVA", new BigDecimal("2"), "CEDO", cedo, null,
                usuario.getId());

        List<SugestaoPeps> sugestoes = pesquisaService.sugestoesPeps(peca.getId());

        assertThat(sugestoes).hasSize(2);
        assertThat(sugestoes.get(0).validade()).isEqualTo(cedo);
        assertThat(sugestoes.get(0).posicao()).isEqualTo(posicao.getCodigo());
    }

    @Test
    void loteVencidoSaiDaSugestaoPepsEApareceSeparado() {
        Usuario usuario = usuarioDeTeste();
        Posicao posicao = posicaoDeTeste();
        Peca peca = pecaService.cadastrar("Peca Peps Vencido JUnit", null, null, null, null, null, true, null,
                null, null, null, usuario.getId());
        LocalDate venceu = LocalDate.now().minusDays(3);
        LocalDate valida = LocalDate.now().plusDays(40);
        entradaService.registrar(peca.getId(), posicao.getId(), "NOVA", new BigDecimal("2"), "V", venceu, null,
                usuario.getId());
        entradaService.registrar(peca.getId(), posicao.getId(), "NOVA", new BigDecimal("3"), "OK", valida, null,
                usuario.getId());

        assertThat(pesquisaService.sugestoesPeps(peca.getId())).extracting(SugestaoPeps::validade)
                .containsExactly(valida);
        assertThat(pesquisaService.lotesVencidos(peca.getId())).extracting(SugestaoPeps::validade)
                .containsExactly(venceu);
    }

    @Test
    void buscaPorNomeEncontraAPeca() {
        Usuario usuario = usuarioDeTeste();
        String nome = "Resistor Pesquisa Nome JUnit";
        pecaService.cadastrar(nome, null, null, null, null, null, false, null, null, null, null, usuario.getId());

        List<PecaResultado> resultados = pesquisaService.buscar("Pesquisa Nome JUnit", null, false, false);

        assertThat(resultados).extracting(PecaResultado::nome).contains(nome);
    }

    @Test
    void buscaPorCodigoDeBarrasEncontraAPeca() {
        Usuario usuario = usuarioDeTeste();
        // codigo_barras e UNIQUE no banco: usa nanoTime para o teste poder
        // rodar varias vezes sem violar a restricao de unicidade.
        String codigoBarras = "CB-" + System.nanoTime();
        pecaService.cadastrar("Peca Codigo Barras JUnit", codigoBarras, null, null, null, null, false, null, null,
                null, null, usuario.getId());

        List<PecaResultado> resultados = pesquisaService.buscar(codigoBarras, null, false, false);

        assertThat(resultados).extracting(PecaResultado::nome).contains("Peca Codigo Barras JUnit");
    }

    @Test
    void buscaPorPartNumberEncontraAPeca() {
        Usuario usuario = usuarioDeTeste();
        // part_number nao e unique, mas usamos nanoTime mesmo assim para o
        // termo de busca nao bater por acidente com outra peca de teste.
        String partNumber = "PN-PESQUISA-JUNIT-" + System.nanoTime();
        pecaService.cadastrar("Peca Part Number JUnit", null, partNumber, null, null, null, false, null, null, null,
                null, usuario.getId());

        List<PecaResultado> resultados = pesquisaService.buscar(partNumber, null, false, false);

        assertThat(resultados).extracting(PecaResultado::nome).contains("Peca Part Number JUnit");
    }

    @Test
    void buscaPorFabricanteEncontraAPeca() {
        Usuario usuario = usuarioDeTeste();
        Fabricante fabricante = fabricanteDeTeste();
        pecaService.cadastrar("Peca Fabricante JUnit", null, null, null, null, fabricante.getId(), false, null,
                null, null, null, usuario.getId());

        List<PecaResultado> resultados = pesquisaService.buscar(NOME_FABRICANTE, null, false, false);

        assertThat(resultados).extracting(PecaResultado::nome).contains("Peca Fabricante JUnit");
    }

    @Test
    void buscaPorFornecedorEncontraAPeca() {
        Usuario usuario = usuarioDeTeste();
        Fornecedor fornecedor = fornecedorDeTeste();
        pecaService.cadastrar("Peca Fornecedor JUnit", null, null, null, null, null, false, null, null,
                List.of(fornecedor.getId()), null, usuario.getId());

        List<PecaResultado> resultados = pesquisaService.buscar(NOME_FORNECEDOR, null, false, false);

        assertThat(resultados).extracting(PecaResultado::nome).contains("Peca Fornecedor JUnit");
    }

    @Test
    void buscaPorMaquinaEncontraAPeca() {
        Usuario usuario = usuarioDeTeste();
        Maquina maquina = maquinaDeTeste();
        pecaService.cadastrar("Peca Maquina JUnit", null, null, null, null, null, false, null, null, null,
                List.of(maquina.getId()), usuario.getId());

        List<PecaResultado> resultados = pesquisaService.buscar(NOME_MAQUINA, null, false, false);

        assertThat(resultados).extracting(PecaResultado::nome).contains("Peca Maquina JUnit");
    }

    @Test
    void buscaPorPosicaoEncontraAPecaComSaldo() {
        Usuario usuario = usuarioDeTeste();
        Posicao posicao = posicaoDeTeste();
        Peca peca = pecaService.cadastrar("Peca Posicao JUnit", null, null, null, null, null, false, null, null,
                null, null, usuario.getId());
        entradaService.registrar(peca.getId(), posicao.getId(), "NOVA", new BigDecimal("5"), "LOTE-PESQUISA",
                null, null, usuario.getId());

        List<PecaResultado> resultados = pesquisaService.buscar(posicao.getCodigo(), null, false, false);

        assertThat(resultados).extracting(PecaResultado::nome).contains("Peca Posicao JUnit");
        PecaResultado encontrada = resultados.stream()
                .filter(r -> "Peca Posicao JUnit".equals(r.nome()))
                .findFirst().orElseThrow();
        assertThat(encontrada.posicoes()).anyMatch(p -> p.startsWith(posicao.getCodigo()));
    }

    @Test
    void filtroCondicaoSoTrazPecaComSaldoNaquelaCondicao() {
        Usuario usuario = usuarioDeTeste();
        Posicao posicao = posicaoDeTeste();
        Peca peca = pecaService.cadastrar("Peca Condicao Usada JUnit", null, null, null, null, null, false, null,
                null, null, null, usuario.getId());
        entradaService.registrar(peca.getId(), posicao.getId(), "USADA", new BigDecimal("2"), "LOTE-USADA-PESQ",
                null, null, usuario.getId());

        List<PecaResultado> comUsada = pesquisaService.buscar("Peca Condicao Usada JUnit", "USADA", false, false);
        List<PecaResultado> comNova = pesquisaService.buscar("Peca Condicao Usada JUnit", "NOVA", false, false);

        assertThat(comUsada).extracting(PecaResultado::nome).contains("Peca Condicao Usada JUnit");
        assertThat(comNova).extracting(PecaResultado::nome).doesNotContain("Peca Condicao Usada JUnit");
    }

    @Test
    void filtroAbaixoDoPontoDePedidoSoTrazQuemEstaBaixo() {
        Usuario usuario = usuarioDeTeste();
        Posicao posicao = posicaoDeTeste();
        Peca peca = pecaService.cadastrar("Peca Ponto Pedido JUnit", null, null, null, null, null, false,
                new BigDecimal("10"), null, null, null, usuario.getId());
        entradaService.registrar(peca.getId(), posicao.getId(), "NOVA", new BigDecimal("2"), "LOTE-BAIXO",
                null, null, usuario.getId());

        List<PecaResultado> abaixo = pesquisaService.buscar("Peca Ponto Pedido JUnit", null, true, false);

        assertThat(abaixo).extracting(PecaResultado::nome).contains("Peca Ponto Pedido JUnit");
    }

    @Test
    void filtroValidadeProximaSoTrazQuemTemLoteNaJanela() {
        Usuario usuario = usuarioDeTeste();
        Posicao posicao = posicaoDeTeste();
        Peca peca = pecaService.cadastrar("Peca Validade Proxima JUnit", null, null, null, null, null, true, null,
                null, null, null, usuario.getId());
        entradaService.registrar(peca.getId(), posicao.getId(), "NOVA", new BigDecimal("3"), "LOTE-VALIDADE",
                LocalDate.now().plusDays(5), null, usuario.getId());

        List<PecaResultado> proximas = pesquisaService.buscar("Peca Validade Proxima JUnit", null, false, true);

        assertThat(proximas).extracting(PecaResultado::nome).contains("Peca Validade Proxima JUnit");
    }
}
