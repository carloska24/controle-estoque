package br.com.cadservice.estoque.peca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import br.com.cadservice.estoque.movimentacao.EntradaService;
import br.com.cadservice.estoque.posicao.Posicao;
import br.com.cadservice.estoque.posicao.PosicaoRepository;
import br.com.cadservice.estoque.seguranca.UsuarioDetails;
import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/** As telas de editar / excluir / reativar peca: so ADMIN, com mensagens claras. */
@SpringBootTest
@AutoConfigureMockMvc
class PecaEdicaoControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PecaService pecaService;
    @Autowired
    private PecaRepository pecaRepository;
    @Autowired
    private EntradaService entradaService;
    @Autowired
    private PosicaoRepository posicaoRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;

    private Usuario admin() {
        return usuarioRepository.findByLogin("edicao_ctrl_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Edicao Ctrl JUnit", "edicao_ctrl_junit", "x",
                        Perfil.ADMIN)));
    }

    private Peca novaPeca() {
        return pecaService.cadastrar("Peca Edicao Ctrl " + System.nanoTime(), null, null, null, null, null, false, null,
                null, null, null, admin().getId());
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorNaoEditaNemExcluiPeca() throws Exception {
        mockMvc.perform(get("/pecas/1/editar")).andExpect(status().isForbidden());
        mockMvc.perform(post("/pecas/1/editar").with(csrf()).param("nome", "x")).andExpect(status().isForbidden());
        mockMvc.perform(post("/pecas/1/excluir").with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(post("/pecas/1/reativar").with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    void adminAbreATelaDeEdicaoComOsDadosDaPeca() throws Exception {
        Peca peca = novaPeca();

        mockMvc.perform(get("/pecas/" + peca.getId() + "/editar").with(user(new UsuarioDetails(admin()))))
                .andExpect(status().isOk())
                .andExpect(view().name("peca-editar"))
                .andExpect(model().attributeExists("peca", "fabricantes", "fornecedores", "maquinas", "temHistorico"));
    }

    @Test
    void editarPecaQueNaoExisteVoltaParaALista() throws Exception {
        mockMvc.perform(get("/pecas/999999999/editar").with(user(new UsuarioDetails(admin()))))
                .andExpect(redirectedUrl("/pecas"))
                .andExpect(flash().attribute("avisoErro", "Peça não encontrada."));
    }

    @Test
    void salvarEdicaoGravaEAvisa() throws Exception {
        Peca peca = novaPeca();

        mockMvc.perform(post("/pecas/" + peca.getId() + "/editar").with(user(new UsuarioDetails(admin()))).with(csrf())
                        .param("nome", "Nome Editado " + peca.getId()).param("partNumber", "PN-1").param("unidade", "UN"))
                .andExpect(redirectedUrl("/pecas"))
                .andExpect(flash().attributeExists("avisoOk"));

        assertThat(pecaRepository.findById(peca.getId()).orElseThrow().getNome()).isEqualTo("Nome Editado " + peca.getId());
    }

    @Test
    void codigoDeBarrasRepetidoMostraErroNaPropriaTelaDeEdicao() throws Exception {
        String barras = "CTRL-DUP-" + System.nanoTime();
        pecaService.cadastrar("Peca Dona " + barras, barras, null, null, null, null, false, null, null, null, null,
                admin().getId());
        Peca outra = novaPeca();

        mockMvc.perform(post("/pecas/" + outra.getId() + "/editar").with(user(new UsuarioDetails(admin()))).with(csrf())
                        .param("nome", outra.getNome()).param("codigoBarras", barras))
                .andExpect(status().isOk())
                .andExpect(view().name("peca-editar"))
                .andExpect(model().attributeExists("erro"));
    }

    @Test
    void excluirPecaSemHistoricoApagaEAvisa() throws Exception {
        Peca peca = novaPeca();

        mockMvc.perform(post("/pecas/" + peca.getId() + "/excluir").with(user(new UsuarioDetails(admin()))).with(csrf()))
                .andExpect(redirectedUrl("/pecas"))
                .andExpect(flash().attribute("avisoOk", "Peça excluída."));

        assertThat(pecaRepository.findById(peca.getId())).isEmpty();
    }

    @Test
    void excluirPecaComSaldoMostraAvisoEMantemAPeca() throws Exception {
        Peca peca = novaPeca();
        Posicao posicao = posicaoRepository.findAll().stream().filter(p -> "YY".equals(p.getArmario())).findFirst()
                .orElseGet(() -> posicaoRepository.save(new Posicao("YY", "01", "A")));
        entradaService.registrar(peca.getId(), posicao.getId(), "NOVA", new BigDecimal("2"), null, null, null,
                admin().getId());

        mockMvc.perform(post("/pecas/" + peca.getId() + "/excluir").with(user(new UsuarioDetails(admin()))).with(csrf()))
                .andExpect(redirectedUrl("/pecas"))
                .andExpect(flash().attributeExists("avisoErro"));

        assertThat(pecaRepository.findById(peca.getId()).orElseThrow().isAtivo()).isTrue();
    }

    @Test
    void listaDePecasTemEditarMasNaoTemMaisDescricao() throws Exception {
        novaPeca();

        String html = mockMvc.perform(get("/pecas").with(user(new UsuarioDetails(admin()))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("/editar").contains("Excluir");
        assertThat(html).doesNotContain("name=\"descricao\"");
    }
}
