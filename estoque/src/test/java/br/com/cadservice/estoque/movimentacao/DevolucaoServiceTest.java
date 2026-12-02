package br.com.cadservice.estoque.movimentacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.cadservice.estoque.maquina.Maquina;
import br.com.cadservice.estoque.maquina.MaquinaRepository;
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
import org.springframework.dao.DataAccessException;

/**
 * Devolucao nunca pode passar do que ainda esta pendente da retirada
 * original -- essa conta quem faz e o proprio banco (trigger).
 */
@SpringBootTest
class DevolucaoServiceTest {

    private static final String NOME_PECA = "Peca Devolucao Teste JUnit";
    private static final String ARMARIO_TESTE = "DV";
    private static final String NOME_MAQUINA = "Maquina Devolucao Teste JUnit";

    @Autowired
    private DevolucaoService devolucaoService;

    @Autowired
    private RetiradaService retiradaService;

    @Autowired
    private EntradaService entradaService;

    @Autowired
    private PecaService pecaService;

    @Autowired
    private PosicaoRepository posicaoRepository;

    @Autowired
    private MaquinaRepository maquinaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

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

    private Usuario usuarioDeTeste() {
        return usuarioRepository.findByLogin("devolucao_teste_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Devolucao Teste JUnit", "devolucao_teste_junit",
                        "x", Perfil.ADMIN)));
    }

    @Test
    void devolucaoDentroDoPendenteFunciona() {
        Usuario usuario = usuarioDeTeste();
        Peca peca = pecaService.cadastrar(NOME_PECA, null, null, null, null, null, false, null, null,
                null, null, usuario.getId());
        Posicao posicao = posicaoDeTeste();
        Maquina maquina = maquinaDeTeste();

        entradaService.registrar(peca.getId(), posicao.getId(), "NOVA", new BigDecimal("10"), "LOTE-DEV",
                LocalDate.now().plusDays(30), null, usuario.getId());
        var saida = retiradaService.registrar(peca.getId(), "NOVA", new BigDecimal("6"), maquina.getId(),
                "CORRETIVA", usuario.getId(), null);

        Movimentacao devolucao = devolucaoService.registrar(saida.get(0).getId(), new BigDecimal("4"),
                usuario.getId());

        assertThat(devolucao.getTipo()).isEqualTo("DEVOLUCAO");
        assertThat(devolucao.getSaidaOrigemId()).isEqualTo(saida.get(0).getId());
    }

    @Test
    void devolucaoMaiorQueOPendenteEhBloqueadaPeloBanco() {
        Usuario usuario = usuarioDeTeste();
        Peca peca = pecaService.cadastrar(NOME_PECA, null, null, null, null, null, false, null, null,
                null, null, usuario.getId());
        Posicao posicao = posicaoDeTeste();
        Maquina maquina = maquinaDeTeste();

        entradaService.registrar(peca.getId(), posicao.getId(), "NOVA", new BigDecimal("10"), "LOTE-DEV-2",
                LocalDate.now().plusDays(30), null, usuario.getId());
        var saida = retiradaService.registrar(peca.getId(), "NOVA", new BigDecimal("3"), maquina.getId(),
                "CORRETIVA", usuario.getId(), null);

        assertThatThrownBy(() -> devolucaoService.registrar(saida.get(0).getId(), new BigDecimal("4"),
                usuario.getId()))
                .isInstanceOf(DataAccessException.class);
    }
}
