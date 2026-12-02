package br.com.cadservice.estoque.movimentacao;

import static org.assertj.core.api.Assertions.assertThat;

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
 * A regra que mais importa aqui: duas entradas da MESMA peca com o
 * MESMO lote (numero + validade) tem que reaproveitar a linha de
 * "lote" que ja existe -- so entradas com lote diferente criam uma
 * linha nova.
 *
 * Importante: "movimentacao" nunca pode ser alterada ou apagada (regra
 * do proprio banco -- historico imutavel). Por isso este teste nao
 * tenta limpar o que cria depois: a peca, o lote e a movimentacao de
 * teste ficam para sempre no banco de teste, igual aconteceria numa
 * peca de verdade. Usuario e posicao sao reaproveitados (nao recriados)
 * para o teste poder rodar varias vezes sem violar unicidade.
 */
@SpringBootTest
class EntradaServiceTest {

    private static final String NOME_TESTE = "Peca Entrada Teste JUnit";
    private static final String ARMARIO_TESTE = "YY";

    @Autowired
    private EntradaService entradaService;

    @Autowired
    private PecaService pecaService;

    @Autowired
    private PosicaoRepository posicaoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    private Posicao posicaoDeTeste() {
        return posicaoRepository.findAll().stream()
                .filter(pos -> ARMARIO_TESTE.equals(pos.getArmario()))
                .findFirst()
                .orElseGet(() -> posicaoRepository.save(new Posicao(ARMARIO_TESTE, "01", "A")));
    }

    private Usuario usuarioDeTeste() {
        return usuarioRepository.findByLogin("entrada_teste_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Entrada Teste JUnit", "entrada_teste_junit",
                        "x", Perfil.ADMIN)));
    }

    @Test
    void entradasComMesmoLoteReaproveitamOLoteExistente() {
        Usuario usuario = usuarioDeTeste();
        Peca peca = pecaService.cadastrar(NOME_TESTE, null, null, null, null, null, false, null, null,
                null, null, usuario.getId());
        Posicao posicao = posicaoDeTeste();
        LocalDate validade = LocalDate.now().plusMonths(6);

        Movimentacao primeira = entradaService.registrar(peca.getId(), posicao.getId(), "NOVA",
                new BigDecimal("10"), "LOTE-1", validade, null, usuario.getId());
        Movimentacao segunda = entradaService.registrar(peca.getId(), posicao.getId(), "NOVA",
                new BigDecimal("5"), "LOTE-1", validade, null, usuario.getId());

        assertThat(segunda.getLoteId()).isEqualTo(primeira.getLoteId());
    }

    @Test
    void entradasComLoteDiferenteCriamLotesDiferentes() {
        Usuario usuario = usuarioDeTeste();
        Peca peca = pecaService.cadastrar(NOME_TESTE, null, null, null, null, null, false, null, null,
                null, null, usuario.getId());
        Posicao posicao = posicaoDeTeste();

        Movimentacao primeira = entradaService.registrar(peca.getId(), posicao.getId(), "NOVA",
                new BigDecimal("10"), "LOTE-1", LocalDate.now().plusMonths(6), null, usuario.getId());
        Movimentacao segunda = entradaService.registrar(peca.getId(), posicao.getId(), "NOVA",
                new BigDecimal("10"), "LOTE-2", LocalDate.now().plusMonths(3), null, usuario.getId());

        assertThat(segunda.getLoteId()).isNotEqualTo(primeira.getLoteId());
    }
}
