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
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Regras que mais importam na retirada: segue PEPS (tira do lote que
 * vence primeiro), bloqueia quando a soma de todos os lotes nao
 * cobre a quantidade pedida, e o banco bloqueia retirada de peca
 * USADA sem autorizacao de ADMIN (aqui simulamos autorizadoPor nulo,
 * como se a autorizacao nao tivesse acontecido).
 *
 * Assim como nos testes de entrada: "movimentacao" nao pode ser
 * apagada, entao peca/lote/posicao/maquina/usuario de teste ficam
 * para sempre no banco de teste. Usuario, posicao e maquina sao
 * reaproveitados (nao recriados) para o teste poder rodar varias
 * vezes sem violar unicidade.
 */
@SpringBootTest
class RetiradaServiceTest {

    private static final String NOME_PECA = "Peca Retirada Teste JUnit";
    private static final String ARMARIO_TESTE = "RT";
    private static final String NOME_MAQUINA = "Maquina Retirada Teste JUnit";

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
        return usuarioRepository.findByLogin("retirada_teste_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Retirada Teste JUnit", "retirada_teste_junit",
                        "x", Perfil.ADMIN)));
    }

    private Peca pecaDeTeste(Usuario usuario) {
        return pecaService.cadastrar(NOME_PECA, null, null, null, null, null, false, null, null,
                null, null, usuario.getId());
    }

    @Test
    void retiradaConsomeOLoteQueVencePrimeiro() {
        Usuario usuario = usuarioDeTeste();
        Peca peca = pecaDeTeste(usuario);
        Posicao posicao = posicaoDeTeste();
        Maquina maquina = maquinaDeTeste();

        Movimentacao entradaCedo = entradaService.registrar(peca.getId(), posicao.getId(), "NOVA",
                new BigDecimal("10"), "LOTE-CEDO", LocalDate.now().plusDays(5), null, usuario.getId());
        Movimentacao entradaTarde = entradaService.registrar(peca.getId(), posicao.getId(), "NOVA",
                new BigDecimal("10"), "LOTE-TARDE", LocalDate.now().plusDays(60), null, usuario.getId());

        var saida = retiradaService.registrar(peca.getId(), "NOVA", new BigDecimal("4"), maquina.getId(),
                "CORRETIVA", usuario.getId(), null);

        assertThat(saida).hasSize(1);
        assertThat(saida.get(0).getLoteId()).isEqualTo(entradaCedo.getLoteId());
        assertThat(saida.get(0).getLoteId()).isNotEqualTo(entradaTarde.getLoteId());
    }

    @Test
    void retiradaMaiorQueOSaldoTotalEhBloqueada() {
        Usuario usuario = usuarioDeTeste();
        Peca peca = pecaDeTeste(usuario);
        Posicao posicao = posicaoDeTeste();
        Maquina maquina = maquinaDeTeste();

        entradaService.registrar(peca.getId(), posicao.getId(), "NOVA", new BigDecimal("5"), "LOTE-POUCO",
                LocalDate.now().plusDays(10), null, usuario.getId());

        assertThatThrownBy(() -> retiradaService.registrar(peca.getId(), "NOVA", new BigDecimal("999"),
                maquina.getId(), "CORRETIVA", usuario.getId(), null))
                .isInstanceOf(SaldoInsuficienteException.class);
    }

    @Test
    void retiradaDePecaUsadaSemAutorizacaoEhBloqueadaPeloBanco() {
        Usuario usuario = usuarioDeTeste();
        Peca peca = pecaDeTeste(usuario);
        Posicao posicao = posicaoDeTeste();
        Maquina maquina = maquinaDeTeste();

        entradaService.registrar(peca.getId(), posicao.getId(), "USADA", new BigDecimal("3"), "LOTE-USADA",
                null, null, usuario.getId());

        assertThatThrownBy(() -> retiradaService.registrar(peca.getId(), "USADA", new BigDecimal("1"),
                maquina.getId(), "CORRETIVA", usuario.getId(), null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void retiradaComQuantidadeZeroEhRecusada() {
        Usuario usuario = usuarioDeTeste();
        Peca peca = pecaDeTeste(usuario);
        Maquina maquina = maquinaDeTeste();

        assertThatThrownBy(() -> retiradaService.registrar(peca.getId(), "NOVA", BigDecimal.ZERO,
                maquina.getId(), "CORRETIVA", usuario.getId(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maior que zero");
    }

    @Test
    void retiradaDePecaRuimEhRecusada() {
        Usuario usuario = usuarioDeTeste();
        Peca peca = pecaDeTeste(usuario);
        Posicao posicao = posicaoDeTeste();
        Maquina maquina = maquinaDeTeste();

        entradaService.registrar(peca.getId(), posicao.getId(), "RUIM", new BigDecimal("2"), "LOTE-RUIM",
                null, null, usuario.getId());

        assertThatThrownBy(() -> retiradaService.registrar(peca.getId(), "RUIM", new BigDecimal("1"),
                maquina.getId(), "OUTROS", usuario.getId(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("NOVA ou USADA");
    }

    // ---- Lote vencido: so sai com o motivo VENCIMENTO -------------------

    private Movimentacao entrada(Peca peca, String quantidade, String lote, LocalDate validade) {
        return entradaService.registrar(peca.getId(), posicaoDeTeste().getId(), "NOVA", new BigDecimal(quantidade),
                lote, validade, null, usuarioDeTeste().getId());
    }

    private java.util.List<Movimentacao> retirar(Peca peca, String quantidade, String motivo) {
        return retiradaService.registrar(peca.getId(), "NOVA", new BigDecimal(quantidade),
                maquinaDeTeste().getId(), motivo, usuarioDeTeste().getId(), null);
    }

    @Test
    void retiradaNormalPulaOLoteVencido() {
        Peca peca = pecaDeTeste(usuarioDeTeste());
        entrada(peca, "5", "VENCIDO", LocalDate.now().minusDays(2));
        Movimentacao boa = entrada(peca, "5", "BOM", LocalDate.now().plusDays(30));

        var saida = retirar(peca, "3", "CORRETIVA");

        assertThat(saida).extracting(Movimentacao::getLoteId).containsOnly(boa.getLoteId());
    }

    @Test
    void retiradaNormalComSoLoteVencidoEhBloqueadaEExplicaOMotivo() {
        Peca peca = pecaDeTeste(usuarioDeTeste());
        entrada(peca, "5", "VENCIDO", LocalDate.now().minusDays(1));

        assertThatThrownBy(() -> retirar(peca, "1", "PREVENTIVA"))
                .isInstanceOf(SaldoInsuficienteException.class)
                .hasMessageContaining("motivo VENCIMENTO");
    }

    @Test
    void motivoVencimentoSoPegaLoteVencido() {
        Peca peca = pecaDeTeste(usuarioDeTeste());
        Movimentacao vencida = entrada(peca, "5", "VENCIDO", LocalDate.now().minusDays(2));
        entrada(peca, "5", "BOM", LocalDate.now().plusDays(30));

        var saida = retirar(peca, "2", "VENCIMENTO");

        assertThat(saida).extracting(Movimentacao::getLoteId).containsOnly(vencida.getLoteId());
    }

    @Test
    void motivoVencimentoSemLoteVencidoEhBloqueado() {
        Peca peca = pecaDeTeste(usuarioDeTeste());
        entrada(peca, "5", "BOM", LocalDate.now().plusDays(30));

        assertThatThrownBy(() -> retirar(peca, "1", "VENCIMENTO"))
                .isInstanceOf(SaldoInsuficienteException.class)
                .hasMessageContaining("só saem lotes vencidos");
    }

    @Test
    void loteQueVenceHojeAindaPodeSerUsado() {
        Peca peca = pecaDeTeste(usuarioDeTeste());
        Movimentacao hoje = entrada(peca, "2", "HOJE", LocalDate.now());

        var saida = retirar(peca, "1", "CORRETIVA");

        assertThat(saida).extracting(Movimentacao::getLoteId).containsOnly(hoje.getLoteId());
    }

    @Test
    void retiradaDePecaUsadaComAutorizacaoFunciona() {
        Usuario usuario = usuarioDeTeste();
        Peca peca = pecaDeTeste(usuario);
        Posicao posicao = posicaoDeTeste();
        Maquina maquina = maquinaDeTeste();

        entradaService.registrar(peca.getId(), posicao.getId(), "USADA", new BigDecimal("3"), "LOTE-USADA-OK",
                null, null, usuario.getId());

        var saida = retiradaService.registrar(peca.getId(), "USADA", new BigDecimal("1"), maquina.getId(),
                "CORRETIVA", usuario.getId(), usuario.getId());

        assertThat(saida).hasSize(1);
        assertThat(saida.get(0).getAutorizadoPor()).isEqualTo(usuario.getId());
    }
}
