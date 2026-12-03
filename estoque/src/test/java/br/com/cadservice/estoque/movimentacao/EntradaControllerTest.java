package br.com.cadservice.estoque.movimentacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.cadservice.estoque.peca.Peca;
import br.com.cadservice.estoque.peca.PecaService;
import br.com.cadservice.estoque.pesquisa.PecaResultado;
import br.com.cadservice.estoque.posicao.Posicao;
import br.com.cadservice.estoque.posicao.PosicaoRepository;
import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;

/**
 * "Dar entrada" e usado tanto por ADMIN quanto por OPERADOR no dia a
 * dia do chao de fabrica, diferente dos cadastros de apoio.
 *
 * "movimentacao" nunca pode ser alterada ou apagada (regra do proprio
 * banco), e peca/usuario/posicao referenciados por ela tambem nao
 * podem mais ser removidos depois. Por isso o teste nao tenta limpar
 * o que cria: usuario e posicao sao reaproveitados (nao recriados) a
 * cada execucao, para nao violar unicidade.
 */
@SpringBootTest
@AutoConfigureMockMvc
class EntradaControllerTest {

    private static final String NOME_TESTE = "Peca Entrada Controller JUnit";
    private static final String ARMARIO_TESTE = "XX";
    private static final String SENHA_TESTE = "SenhaForte@123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PecaService pecaService;

    @Autowired
    private PosicaoRepository posicaoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Posicao posicaoDeTeste() {
        return posicaoRepository.findAll().stream()
                .filter(pos -> ARMARIO_TESTE.equals(pos.getArmario()))
                .findFirst()
                .orElseGet(() -> posicaoRepository.save(new Posicao(ARMARIO_TESTE, "01", "A")));
    }

    private Usuario usuarioDeTeste() {
        return usuarioRepository.findByLogin("entrada_ctrl_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Entrada Ctrl JUnit", "entrada_ctrl_junit",
                        passwordEncoder.encode(SENHA_TESTE), Perfil.OPERADOR)));
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorConsegueAcessarFormularioDeEntrada() throws Exception {
        mockMvc.perform(get("/entradas")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminConsegueAcessarFormularioDeEntrada() throws Exception {
        mockMvc.perform(get("/entradas")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void codigoLidoSelecionaAPecaNaEntrada() throws Exception {
        String codigoBarras = "ENT-" + System.nanoTime();
        Peca peca = pecaService.cadastrar("Peca Leitor Entrada JUnit", codigoBarras, null, null, null, null, false,
                null, null, null, null, usuarioDeTeste().getId());

        mockMvc.perform(get("/entradas").param("codigo", codigoBarras))
                .andExpect(status().isOk())
                .andExpect(result -> {
                    var selecionada = (PecaResultado) result.getModelAndView().getModel().get("selecionada");
                    assertThat(selecionada.pecaId()).isEqualTo(peca.getId());
                });
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void nomeComVariasPecasMostraListaParaEscolher() throws Exception {
        String marca = "Zzentrada" + System.nanoTime();
        for (int i = 0; i < 2; i++) {
            pecaService.cadastrar("Peca " + marca + " " + i, null, null, null, null, null, false, null, null,
                    null, null, usuarioDeTeste().getId());
        }

        mockMvc.perform(get("/entradas").param("codigo", marca))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("opcoes"))
                .andExpect(model().attribute("selecionada", is((Object) null)));
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void codigoInexistenteMostraMensagemNaEntrada() throws Exception {
        mockMvc.perform(get("/entradas").param("codigo", "nao-existe-" + System.nanoTime()))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("erro"));
    }

    @Test
    void operadorLogadoConsegueRegistrarEntrada() throws Exception {
        Usuario usuario = usuarioDeTeste();
        Peca peca = pecaService.cadastrar(NOME_TESTE, null, null, null, null, null, false, null, null,
                null, null, usuario.getId());
        Posicao posicao = posicaoDeTeste();

        MockHttpSession sessao = (MockHttpSession) mockMvc
                .perform(formLogin().user("entrada_ctrl_junit").password(SENHA_TESTE))
                .andReturn().getRequest().getSession();

        mockMvc.perform(post("/entradas")
                        .session(sessao)
                        .param("pecaId", String.valueOf(peca.getId()))
                        .param("posicaoId", String.valueOf(posicao.getId()))
                        .param("condicao", "NOVA")
                        .param("quantidade", new BigDecimal("3").toString())
                        .with(SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().is3xxRedirection());
    }
}
