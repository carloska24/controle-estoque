package br.com.cadservice.estoque.foto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.cadservice.estoque.peca.Peca;
import br.com.cadservice.estoque.peca.PecaRepository;
import br.com.cadservice.estoque.peca.PecaService;
import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;

/** As fotos de teste vao para a pasta temporaria definida no application.yml de teste. */
@SpringBootTest
class FotoServiceTest {

    @Autowired
    private FotoService fotoService;
    @Autowired
    private PecaService pecaService;
    @Autowired
    private PecaRepository pecaRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;

    @Value("${estoque.fotos.pasta}")
    private String pastaFotos;

    private Peca novaPeca() {
        Usuario u = usuarioRepository.findByLogin("foto_teste_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Foto Teste JUnit", "foto_teste_junit", "x",
                        Perfil.ADMIN)));
        return pecaService.cadastrar("Peca Foto JUnit " + System.nanoTime(), null, null, null, null, null, false,
                null, null, null, null, u.getId());
    }

    static byte[] imagem(String formato) throws Exception {
        BufferedImage img = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        ImageIO.write(img, formato, saida);
        return saida.toByteArray();
    }

    private String fotoDoBanco(Peca peca) {
        return pecaRepository.findById(peca.getId()).orElseThrow().getFotoCaminho();
    }

    @Test
    void pecaSemFotoEhNormal() {
        Peca peca = novaPeca();

        assertThat(fotoDoBanco(peca)).isNull();
        assertThat(fotoService.buscar(peca.getId())).isEmpty();
        fotoService.remover(peca.getId()); // remover sem foto nao da erro
    }

    @Test
    void salvaPngELeDeVolta() throws Exception {
        Peca peca = novaPeca();
        byte[] png = imagem("png");

        fotoService.salvar(peca.getId(), new MockMultipartFile("foto", "qualquer.png", "image/png", png));

        var foto = fotoService.buscar(peca.getId()).orElseThrow();
        assertThat(foto.contentType()).isEqualTo("image/png");
        assertThat(foto.conteudo()).isEqualTo(png);
        assertThat(fotoDoBanco(peca)).startsWith("peca-" + peca.getId() + "-").endsWith(".png");
    }

    @Test
    void trocarAFotoApagaOArquivoAntigo() throws Exception {
        Peca peca = novaPeca();
        fotoService.salvar(peca.getId(), new MockMultipartFile("foto", "a.png", "image/png", imagem("png")));
        String antigo = fotoDoBanco(peca);

        fotoService.salvar(peca.getId(), new MockMultipartFile("foto", "b.jpg", "image/jpeg", imagem("jpg")));

        assertThat(fotoDoBanco(peca)).isNotEqualTo(antigo).endsWith(".jpg");
        assertThat(Files.exists(Path.of(pastaFotos).resolve(antigo))).isFalse();
    }

    @Test
    void removerVoltaASerSemFotoEApagaOArquivo() throws Exception {
        Peca peca = novaPeca();
        fotoService.salvar(peca.getId(), new MockMultipartFile("foto", "a.png", "image/png", imagem("png")));
        String nome = fotoDoBanco(peca);

        fotoService.remover(peca.getId());

        assertThat(fotoDoBanco(peca)).isNull();
        assertThat(fotoService.buscar(peca.getId())).isEmpty();
        assertThat(Files.exists(Path.of(pastaFotos).resolve(nome))).isFalse();
    }

    @Test
    void arquivoQueNaoEImagemEhRecusadoMesmoComExtensaoDeImagem() {
        Peca peca = novaPeca();
        byte[] texto = "<script>alert(1)</script>".getBytes();

        assertThatThrownBy(() -> fotoService.salvar(peca.getId(),
                new MockMultipartFile("foto", "foto.jpg", "image/jpeg", texto)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("JPG, PNG ou WebP");
        assertThat(fotoDoBanco(peca)).isNull();
    }

    @Test
    void fotoMaiorQue5MbEhRecusada() {
        Peca peca = novaPeca();
        byte[] grande = new byte[(int) FotoService.TAMANHO_MAXIMO + 1];

        assertThatThrownBy(() -> fotoService.salvar(peca.getId(),
                new MockMultipartFile("foto", "grande.png", "image/png", grande)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("5 MB");
    }

    @Test
    void arquivoVazioEhRecusado() {
        Peca peca = novaPeca();

        assertThatThrownBy(() -> fotoService.salvar(peca.getId(),
                new MockMultipartFile("foto", "vazio.png", "image/png", new byte[0])))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nomeMaliciosoEnviadoPeloUsuarioNaoEhUsado() throws Exception {
        Peca peca = novaPeca();

        fotoService.salvar(peca.getId(),
                new MockMultipartFile("foto", "../../../evil.png", "image/png", imagem("png")));

        // O nome gravado e gerado pelo sistema e o arquivo esta dentro da pasta de fotos.
        String nome = fotoDoBanco(peca);
        assertThat(nome).doesNotContain("..").doesNotContain("/").doesNotContain("evil");
        assertThat(Files.exists(Path.of(pastaFotos).resolve(nome))).isTrue();
    }

    @Test
    void reconheceOsTresFormatosPeloConteudo() throws Exception {
        assertThat(FotoService.extensaoPeloConteudo(imagem("png"))).isEqualTo("png");
        assertThat(FotoService.extensaoPeloConteudo(imagem("jpg"))).isEqualTo("jpg");
        byte[] webp = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '};
        assertThat(FotoService.extensaoPeloConteudo(webp)).isEqualTo("webp");
        assertThat(FotoService.extensaoPeloConteudo("GIF89a....".getBytes())).isNull();
    }
}
