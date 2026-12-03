package br.com.cadservice.estoque.foto;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Foto da peca e OPCIONAL: peca sem foto e normal (coluna foto_caminho
 * nula). O arquivo fica numa pasta fora do projeto e no banco guardamos
 * so o NOME do arquivo.
 *
 * Seguranca:
 * - o tipo e decidido pelo CONTEUDO do arquivo (primeiros bytes), nao pela
 *   extensao nem pelo Content-Type que o navegador informa (os dois podem
 *   ser falsificados);
 * - o nome gravado e gerado aqui (peca-ID-aleatorio.ext). O nome enviado
 *   pelo usuario nunca e usado, entao "../../x" nao leva a lugar nenhum.
 */
@Service
public class FotoService {

    public static final long TAMANHO_MAXIMO = 5L * 1024 * 1024;

    private final Path pasta;
    private final JdbcTemplate jdbcTemplate;

    public FotoService(@Value("${estoque.fotos.pasta}") String pasta, JdbcTemplate jdbcTemplate) {
        this.pasta = Path.of(pasta).toAbsolutePath().normalize();
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Foto ja lida do disco, pronta para ser enviada ao navegador. */
    public record FotoArmazenada(byte[] conteudo, String contentType) {
    }

    /**
     * Grava (ou troca) a foto da peca. Lanca IllegalArgumentException com
     * mensagem em portugues se o arquivo for invalido -- quem chama decide
     * como avisar o usuario (o cadastro da peca nunca deve falhar por isso).
     */
    public void salvar(Long pecaId, MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new IllegalArgumentException("Nenhuma foto foi enviada.");
        }
        if (arquivo.getSize() > TAMANHO_MAXIMO) {
            throw new IllegalArgumentException("A foto é grande demais (máximo de 5 MB).");
        }
        byte[] bytes;
        try {
            bytes = arquivo.getBytes();
        } catch (IOException e) {
            throw new IllegalArgumentException("Não foi possível ler a foto enviada.");
        }
        String extensao = extensaoPeloConteudo(bytes);
        if (extensao == null) {
            throw new IllegalArgumentException("Arquivo inválido: envie uma imagem JPG, PNG ou WebP.");
        }
        if (Boolean.FALSE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM peca WHERE id = ?)", Boolean.class, pecaId))) {
            throw new IllegalArgumentException("Peça não encontrada.");
        }

        String nomeArquivo = "peca-" + pecaId + "-" + UUID.randomUUID() + "." + extensao;
        try {
            Files.createDirectories(pasta);
            Files.write(pasta.resolve(nomeArquivo), bytes);
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível gravar a foto na pasta de fotos.", e);
        }

        String antigo = nomeAtual(pecaId);
        jdbcTemplate.update("UPDATE peca SET foto_caminho = ? WHERE id = ?", nomeArquivo, pecaId);
        apagarArquivo(antigo);
    }

    /** Tira a foto da peca (volta a ser "sem foto"). Nao da erro se ja nao tinha. */
    public void remover(Long pecaId) {
        String antigo = nomeAtual(pecaId);
        jdbcTemplate.update("UPDATE peca SET foto_caminho = NULL WHERE id = ?", pecaId);
        apagarArquivo(antigo);
    }

    /** Le a foto da peca; vazio se a peca nao tem foto (ou o arquivo sumiu). */
    public Optional<FotoArmazenada> buscar(Long pecaId) {
        String nome = nomeAtual(pecaId);
        if (nome == null) {
            return Optional.empty();
        }
        Path arquivo = pasta.resolve(nome).normalize();
        // Defesa extra: mesmo vindo do banco, o arquivo precisa estar DENTRO da pasta de fotos.
        if (!arquivo.startsWith(pasta) || !Files.isRegularFile(arquivo)) {
            return Optional.empty();
        }
        try {
            return Optional.of(new FotoArmazenada(Files.readAllBytes(arquivo), contentTypePelaExtensao(nome)));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private String nomeAtual(Long pecaId) {
        return jdbcTemplate.query("SELECT foto_caminho FROM peca WHERE id = ?",
                rs -> rs.next() ? rs.getString(1) : null, pecaId);
    }

    private void apagarArquivo(String nome) {
        if (nome == null) {
            return;
        }
        Path arquivo = pasta.resolve(nome).normalize();
        if (arquivo.startsWith(pasta)) {
            try {
                Files.deleteIfExists(arquivo);
            } catch (IOException e) {
                // Sobrou um arquivo sem uso: nao e grave, nao atrapalha o usuario.
            }
        }
    }

    /** Identifica a imagem pelos primeiros bytes ("assinatura" do formato). */
    static String extensaoPeloConteudo(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (b.length >= 8 && Arrays.equals(Arrays.copyOf(b, 8),
                new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A})) {
            return "png";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "webp";
        }
        return null;
    }

    private static String contentTypePelaExtensao(String nome) {
        if (nome.endsWith(".png")) {
            return "image/png";
        }
        if (nome.endsWith(".webp")) {
            return "image/webp";
        }
        return "image/jpeg";
    }
}
