package br.com.cadservice.estoque.foto;

import br.com.cadservice.estoque.peca.PecaRepository;
import java.util.concurrent.TimeUnit;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Entrega a foto e o QR da peca. Qualquer usuario logado pode ver (ADMIN
 * e OPERADOR): a foto aparece nas telas de retirada e entrada. Quem envia
 * ou troca a foto e so o ADMIN (rotas em /pecas/**).
 */
@Controller
public class MidiaController {

    private final FotoService fotoService;
    private final QrService qrService;
    private final PecaRepository pecaRepository;

    public MidiaController(FotoService fotoService, QrService qrService, PecaRepository pecaRepository) {
        this.fotoService = fotoService;
        this.qrService = qrService;
        this.pecaRepository = pecaRepository;
    }

    @GetMapping("/fotos/{pecaId}")
    public ResponseEntity<byte[]> foto(@PathVariable Long pecaId) {
        return fotoService.buscar(pecaId)
                .map(f -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(f.contentType()))
                        // A pagina usa ?v=<nome do arquivo>, entao trocar a foto muda a URL:
                        // por isso pode guardar em cache sem medo de mostrar a foto velha.
                        .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePrivate())
                        .header("X-Content-Type-Options", "nosniff")
                        .body(f.conteudo()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/qr/{pecaId}.png")
    public ResponseEntity<byte[]> qr(@PathVariable Long pecaId) {
        return pecaRepository.findById(pecaId)
                .map(p -> ResponseEntity.ok()
                        .contentType(MediaType.IMAGE_PNG)
                        .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS).cachePrivate())
                        .body(qrService.gerarPng(p.getCodigoInterno(), 400)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
