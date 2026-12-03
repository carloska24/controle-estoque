package br.com.cadservice.estoque.alerta;

import static org.assertj.core.api.Assertions.assertThat;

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
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Testa os alertas com o banco de teste de verdade, porque a regra
 * (saldo <= ponto de pedido, faixas de validade) mora nas views.
 *
 * Como nas outras classes: movimentacao nao pode ser apagada, entao
 * cada teste cria uma peca nova (nome com System.nanoTime()) e olha
 * so para ela, sem depender do que outros testes deixaram no banco.
 */
@SpringBootTest
class AlertaServiceTest {

    private static final String ARMARIO_TESTE = "AL";

    @Autowired
    private AlertaService alertaService;

    @Autowired
    private PecaService pecaService;

    @Autowired
    private EntradaService entradaService;

    @Autowired
    private PosicaoRepository posicaoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    private Posicao posicao() {
        return posicaoRepository.findAll().stream()
                .filter(pos -> ARMARIO_TESTE.equals(pos.getArmario()))
                .findFirst()
                .orElseGet(() -> posicaoRepository.save(new Posicao(ARMARIO_TESTE, "01", "A")));
    }

    private Long usuarioId() {
        return usuarioRepository.findByLogin("alerta_teste_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Alerta Teste JUnit", "alerta_teste_junit",
                        "x", Perfil.ADMIN)))
                .getId();
    }

    private Peca novaPeca(String nome, boolean controlaValidade, String pontoPedido) {
        return pecaService.cadastrar(nome + " " + System.nanoTime(), null, null, null, null, null,
                controlaValidade, pontoPedido == null ? null : new BigDecimal(pontoPedido), new BigDecimal("20"),
                null, null, usuarioId());
    }

    private void entrada(Peca peca, String condicao, String quantidade, String lote, LocalDate validade) {
        entradaService.registrar(peca.getId(), posicao().getId(), condicao, new BigDecimal(quantidade), lote,
                validade, null, usuarioId());
    }

    private Optional<ItemReposicao> naReposicao(Peca peca) {
        return alertaService.reposicao().stream().filter(r -> r.pecaId().equals(peca.getId())).findFirst();
    }

    @Test
    void pecaNoPontoDePedidoEntraNaReposicaoESaiQuandoChegaMaterial() {
        Peca peca = novaPeca("Peca Reposicao JUnit", false, "5");

        entrada(peca, "NOVA", "3", null, null);
        assertThat(naReposicao(peca)).isPresent();
        assertThat(naReposicao(peca).get().saldoDisponivel()).isEqualByComparingTo("3");
        assertThat(naReposicao(peca).get().qtdSugerida()).isEqualByComparingTo("20");

        entrada(peca, "NOVA", "10", null, null);
        assertThat(naReposicao(peca)).isEmpty();
    }

    @Test
    void saldoIgualAoPontoDePedidoJaPedeReposicao() {
        Peca peca = novaPeca("Peca Ponto Exato JUnit", false, "5");
        entrada(peca, "USADA", "5", null, null);

        assertThat(naReposicao(peca)).isPresent();
    }

    @Test
    void pecaSemPontoDePedidoNuncaEntraNaReposicao() {
        Peca peca = novaPeca("Peca Sem Ponto JUnit", false, null);

        assertThat(naReposicao(peca)).isEmpty();
    }

    @Test
    void saldoRuimNaoContaComoDisponivel() {
        Peca peca = novaPeca("Peca So Ruim JUnit", false, "5");
        entrada(peca, "RUIM", "10", null, null);

        assertThat(naReposicao(peca)).isPresent();
        assertThat(naReposicao(peca).get().saldoDisponivel()).isEqualByComparingTo("0");
    }

    @Test
    void lotesCaemNaFaixaDeValidadeCerta() {
        Peca peca = novaPeca("Peca Validade JUnit", true, null);
        LocalDate hoje = LocalDate.now();
        entrada(peca, "NOVA", "1", "VENCIDO", hoje.minusDays(1));
        entrada(peca, "NOVA", "1", "SETE", hoje.plusDays(5));
        entrada(peca, "NOVA", "1", "QUINZE", hoje.plusDays(12));
        entrada(peca, "NOVA", "1", "TRINTA", hoje.plusDays(20));
        entrada(peca, "NOVA", "1", "LONGE", hoje.plusDays(60));

        Map<String, String> faixaPorLote = alertaService.vencimentos().stream()
                .filter(v -> v.pecaId().equals(peca.getId()))
                .collect(Collectors.toMap(ItemVencimento::numeroLote, ItemVencimento::faixa));

        assertThat(faixaPorLote).containsExactlyInAnyOrderEntriesOf(Map.of(
                "VENCIDO", "VENCIDO",
                "SETE", "ATE_7_DIAS",
                "QUINZE", "ATE_15_DIAS",
                "TRINTA", "ATE_30_DIAS"));
    }

    @Test
    void loteRuimNaoGeraAlertaDeValidade() {
        Peca peca = novaPeca("Peca Validade Ruim JUnit", true, null);
        entrada(peca, "RUIM", "2", "R", LocalDate.now().plusDays(3));

        assertThat(alertaService.vencimentos()).noneMatch(v -> v.pecaId().equals(peca.getId()));
    }

    @Test
    void pecaSemValidadeNaoApareceNosAlertasDeValidade() {
        Peca peca = novaPeca("Peca Sem Validade JUnit", false, null);
        entrada(peca, "NOVA", "4", null, null);

        assertThat(alertaService.vencimentos()).noneMatch(v -> v.pecaId().equals(peca.getId()));
    }

    @Test
    void totalDeAlertasSomaReposicaoEValidade() {
        int antes = alertaService.totalAlertas();

        novaPeca("Peca Total Reposicao JUnit", false, "1");               // +1 reposicao (saldo 0)
        Peca comValidade = novaPeca("Peca Total Validade JUnit", true, null);
        entrada(comValidade, "NOVA", "1", "T", LocalDate.now().plusDays(3)); // +1 validade

        assertThat(alertaService.totalAlertas()).isEqualTo(antes + 2);
    }

    @Test
    void ultimasMovimentacoesComecamPelaMaisRecente() {
        Peca peca = novaPeca("Peca Ultima Mov JUnit", false, null);
        entrada(peca, "NOVA", "7", null, null);

        UltimaMovimentacao primeira = alertaService.ultimasMovimentacoes(10).get(0);
        assertThat(primeira.pecaNome()).isEqualTo(peca.getNome());
        assertThat(primeira.tipoDescricao()).isEqualTo("Entrada");
        assertThat(primeira.usuarioNome()).isEqualTo("Alerta Teste JUnit");
        assertThat(alertaService.ultimasMovimentacoes(3)).hasSizeLessThanOrEqualTo(3);
    }
}
