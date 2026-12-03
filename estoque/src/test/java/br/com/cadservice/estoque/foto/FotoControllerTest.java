package br.com.cadservice.estoque.foto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.cadservice.estoque.peca.Peca;
import br.com.cadservice.estoque.peca.PecaRepository;
import br.com.cadservice.estoque.peca.PecaService;
import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class FotoControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PecaService pecaService;
    @Autowired
    private PecaRepository pecaRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long usuarioId() {
        return usuarioRepository.findByLogin("foto_ctrl_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Foto Ctrl JUnit", "foto_ctrl_junit", "x",
                        Perfil.ADMIN)))
                .getId();
    }

    private Peca novaPeca() {
        return pecaService.cadastrar("Peca Foto Ctrl JUnit " + System.nanoTime(), null, null, null, null, null,
                false, null, null, null, null, usuarioId());
    }

    private MockMultipartFile fotoPng() throws Exception {
        return new MockMultipartFile("foto", "f.png", "image/png", FotoServiceTest.imagem("png"));
    }

    // ---- cadastro: foto opcional ----------------------------------------

    /** O cadastro usa o usuario logado (UsuarioDetails), entao aqui o login e de verdade. */
    private MockHttpSession loginDeAdmin() throws Exception {
        usuarioRepository.findByLogin("foto_admin_junit").orElseGet(() -> usuarioRepository.save(
                new Usuario("Foto Admin JUnit", "foto_admin_junit", passwordEncoder.encode("SenhaForte@123"),
                        Perfil.ADMIN)));
        return (MockHttpSession) mockMvc.perform(formLogin().user("foto_admin_junit").password("SenhaForte@123"))
                .andReturn().getRequest().getSession();
    }

    private String ultimoCodigoCriado(String nome) {
        return pecaRepository.findAll().stream().filter(p -> nome.equals(p.getNome())).findFirst().orElseThrow()
                .getCodigoInterno();
    }

    @Test
    void pecaPodeSerCadastradaSemFoto() throws Exception {
        String nome = "Peca Sem Foto Cadastro JUnit " + System.nanoTime();

        mockMvc.perform(multipart("/pecas").param("nome", nome).session(loginDeAdmin()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeCount(0));

        Peca criada = pecaRepository.findAll().stream().filter(p -> nome.equals(p.getNome())).findFirst()
                .orElseThrow();
        assertThat(criada.getFotoCaminho()).isNull();
    }

    @Test
    void pecaComFotoValidaGuardaAFoto() throws Exception {
        String nome = "Peca Com Foto Cadastro JUnit " + System.nanoTime();

        mockMvc.perform(multipart("/pecas").file(fotoPng()).param("nome", nome).session(loginDeAdmin())
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        Peca criada = pecaRepository.findAll().stream().filter(p -> nome.equals(p.getNome())).findFirst()
                .orElseThrow();
        assertThat(criada.getFotoCaminho()).isNotNull();
    }

    @Test
    void fotoInvalidaNaoImpedeOCadastroDaPeca() throws Exception {
        String nome = "Peca Foto Ruim Cadastro JUnit " + System.nanoTime();
        var texto = new MockMultipartFile("foto", "foto.png", "image/png", "nao sou imagem".getBytes());

        mockMvc.perform(multipart("/pecas").file(texto).param("nome", nome).session(loginDeAdmin()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("fotoErro"));

        // A peca foi cadastrada mesmo assim, so que sem foto.
        assertThat(ultimoCodigoCriado(nome)).startsWith("P-");
        assertThat(pecaRepository.findAll().stream().filter(p -> nome.equals(p.getNome())).findFirst().orElseThrow()
                .getFotoCaminho()).isNull();
    }

    // ---- foto: enviar, ver, remover --------------------------------------

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminEnviaFotoEQualquerLogadoVe() throws Exception {
        Peca peca = novaPeca();

        mockMvc.perform(multipart("/pecas/" + peca.getId() + "/foto").file(fotoPng()).with(csrf()))
                .andExpect(redirectedUrl("/pecas"))
                .andExpect(flash().attribute("fotoOk", "Foto salva."));

        var resposta = mockMvc.perform(get("/fotos/" + peca.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andReturn().getResponse();
        assertThat(resposta.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(resposta.getContentAsByteArray()).isNotEmpty();
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorVeAFotoMasNaoConsegueEnviarNemRemover() throws Exception {
        Peca peca = novaPeca();

        mockMvc.perform(multipart("/pecas/" + peca.getId() + "/foto").file(fotoPng()).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/pecas/" + peca.getId() + "/foto/remover").with(csrf()))
                .andExpect(status().isForbidden());
        // Peca sem foto: 404 (e nao erro), a tela simplesmente nao mostra imagem.
        mockMvc.perform(get("/fotos/" + peca.getId())).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void arquivoInvalidoVoltaComAvisoENaoQuebra() throws Exception {
        Peca peca = novaPeca();
        var texto = new MockMultipartFile("foto", "foto.jpg", "image/jpeg", "nao sou imagem".getBytes());

        mockMvc.perform(multipart("/pecas/" + peca.getId() + "/foto").file(texto).with(csrf()))
                .andExpect(redirectedUrl("/pecas"))
                .andExpect(flash().attributeExists("fotoErro"));
        assertThat(pecaRepository.findById(peca.getId()).orElseThrow().getFotoCaminho()).isNull();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void removerFotoDeixaAPecaSemFoto() throws Exception {
        Peca peca = novaPeca();
        mockMvc.perform(multipart("/pecas/" + peca.getId() + "/foto").file(fotoPng()).with(csrf()));

        mockMvc.perform(post("/pecas/" + peca.getId() + "/foto/remover").with(csrf()))
                .andExpect(redirectedUrl("/pecas"));

        mockMvc.perform(get("/fotos/" + peca.getId())).andExpect(status().isNotFound());
    }

    @Test
    void fotoSemLoginRedirecionaParaLogin() throws Exception {
        mockMvc.perform(get("/fotos/1")).andExpect(redirectedUrl("/login"));
        mockMvc.perform(get("/qr/1.png")).andExpect(redirectedUrl("/login"));
    }

    // ---- QR e etiquetas ---------------------------------------------------

    @Test
    @WithMockUser(roles = "OPERADOR")
    void qrDaPecaLeDeVoltaOCodigoInterno() throws Exception {
        Peca peca = novaPeca();

        byte[] png = mockMvc.perform(get("/qr/" + peca.getId() + ".png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(QrServiceTest.decodificar(png)).isEqualTo(peca.getCodigoInterno());
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void qrDePecaInexistenteDa404() throws Exception {
        mockMvc.perform(get("/qr/999999999.png")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminVeFolhaDeEtiquetasComAsPecasEscolhidas() throws Exception {
        Peca a = novaPeca();
        Peca b = novaPeca();

        mockMvc.perform(get("/pecas/etiquetas").param("ids", a.getId().toString(), b.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("pecas", org.hamcrest.Matchers.hasSize(2)));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void etiquetasSemNenhumaPecaMostraAvisoSemErro() throws Exception {
        mockMvc.perform(get("/pecas/etiquetas"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("pecas", org.hamcrest.Matchers.empty()));
    }

    @Test
    @WithMockUser(roles = "OPERADOR")
    void operadorNaoImprimeEtiquetas() throws Exception {
        mockMvc.perform(get("/pecas/etiquetas")).andExpect(status().isForbidden());
    }
}
