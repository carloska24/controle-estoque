package br.com.cadservice.estoque.historico;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.cadservice.estoque.maquina.Maquina;
import br.com.cadservice.estoque.maquina.MaquinaRepository;
import br.com.cadservice.estoque.movimentacao.EntradaService;
import br.com.cadservice.estoque.movimentacao.RetiradaService;
import br.com.cadservice.estoque.peca.Peca;
import br.com.cadservice.estoque.peca.PecaService;
import br.com.cadservice.estoque.posicao.Posicao;
import br.com.cadservice.estoque.posicao.PosicaoRepository;
import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Movimentacao nao pode ser apagada: cada teste cria uma peca nova (nome
 * unico) e filtra por ela, sem depender do que ja existe no banco.
 */
@SpringBootTest
class HistoricoServiceTest {

    @Autowired
    private HistoricoService historicoService;
    @Autowired
    private PecaService pecaService;
    @Autowired
    private EntradaService entradaService;
    @Autowired
    private RetiradaService retiradaService;
    @Autowired
    private PosicaoRepository posicaoRepository;
    @Autowired
    private MaquinaRepository maquinaRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;

    private Usuario usuario() {
        return usuarioRepository.findByLogin("historico_teste_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Historico Teste JUnit",
                        "historico_teste_junit", "x", Perfil.ADMIN)));
    }

    private Posicao posicao() {
        return posicaoRepository.findAll().stream().filter(p -> "HI".equals(p.getArmario())).findFirst()
                .orElseGet(() -> posicaoRepository.save(new Posicao("HI", "01", "A")));
    }

    private Maquina maquina() {
        return maquinaRepository.findAll().stream().filter(m -> "Maquina Historico JUnit".equals(m.getNome()))
                .findFirst().orElseGet(() -> maquinaRepository.save(new Maquina("Maquina Historico JUnit", null,
                        null)));
    }

    /** Cria uma peca com 1 entrada (10) e 1 retirada (3). Devolve a marca unica usada no nome. */
    private String pecaComMovimentos() {
        String marca = "Zzhist" + System.nanoTime();
        Peca peca = pecaService.cadastrar("Peca " + marca, null, null, null, null, null, false, null, null, null,
                null, usuario().getId());
        entradaService.registrar(peca.getId(), posicao().getId(), "NOVA", new BigDecimal("10"), null, null, null,
                usuario().getId());
        retiradaService.registrar(peca.getId(), "NOVA", new BigDecimal("3"), maquina().getId(), "CORRETIVA",
                usuario().getId(), null);
        return marca;
    }

    @Test
    void filtraPorPecaETrazMaisRecentePrimeiro() {
        String marca = pecaComMovimentos();

        PaginaHistorico pagina = historicoService.buscar(null, null, marca, null, null, null, null, 0);

        assertThat(pagina.itens()).hasSize(2);
        assertThat(pagina.itens().get(0).tipo()).isEqualTo("SAIDA");
        assertThat(pagina.itens().get(0).maquinaNome()).isEqualTo("Maquina Historico JUnit");
        assertThat(pagina.itens().get(0).usuarioNome()).isEqualTo("Historico Teste JUnit");
        assertThat(pagina.itens().get(1).tipo()).isEqualTo("ENTRADA");
    }

    @Test
    void filtraPorTipoEUsuarioEMaquina() {
        String marca = pecaComMovimentos();

        assertThat(historicoService.buscar(null, null, marca, "ENTRADA", null, null, null, 0).itens()).hasSize(1);
        assertThat(historicoService.buscar(null, null, marca, null, "RUIM", null, null, 0).itens()).isEmpty();
        assertThat(historicoService.buscar(null, null, marca, null, null, usuario().getId(), maquina().getId(), 0)
                .itens()).hasSize(1); // so a retirada tem maquina
    }

    @Test
    void filtraPorPeriodoIncluindoODiaFinalInteiro() {
        String marca = pecaComMovimentos();
        LocalDate hoje = LocalDate.now();

        assertThat(historicoService.buscar(hoje, hoje, marca, null, null, null, null, 0).itens()).hasSize(2);
        assertThat(historicoService.buscar(hoje.plusDays(1), null, marca, null, null, null, null, 0).itens())
                .isEmpty();
        assertThat(historicoService.buscar(null, hoje.minusDays(1), marca, null, null, null, null, 0).itens())
                .isEmpty();
    }

    @Test
    void paginacaoDivideEmPaginasDe50() {
        PaginaHistorico primeira = historicoService.buscar(null, null, null, null, null, null, null, 0);
        if (primeira.temProxima()) {
            assertThat(primeira.itens()).hasSize(HistoricoService.TAMANHO_PAGINA);
            PaginaHistorico segunda = historicoService.buscar(null, null, null, null, null, null, null, 1);
            assertThat(segunda.temAnterior()).isTrue();
            assertThat(segunda.itens().get(0)).isNotEqualTo(primeira.itens().get(0));
        }
        assertThat(historicoService.buscar(null, null, null, null, null, null, null, -5).pagina()).isZero();
    }
}
